package com.ehs.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 端到端接口集成测试：使用 H2 内存库，每个用例结束后自动回滚，不污染开发数据库 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;

    private String login(String username, String password) throws Exception {
        String req = objectMapper.writeValueAsString(
                java.util.Map.of("username", username, "password", password, "loginType", "密码登录"));
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        JsonNode json = objectMapper.readTree(body);
        assertEquals(0, json.path("code").asInt(), body);
        return json.path("data").path("token").asText();
    }

    private String postJson(String url, String token, String tenant, String json) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (tenant != null) req.header("X-Tenant-Id", tenant);
        return mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void healthAndAuthGuard() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("UP"));
        mvc.perform(get("/api/auth/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
        mvc.perform(get("/api/records").param("module", "hazard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void loginSuccessAndRejectsWrongPassword() throws Exception {
        String token = login("admin", "123456");
        assertFalse(token.isBlank());
        mvc.perform(get("/api/auth/info").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("admin"));

        String req = objectMapper.writeValueAsString(
                java.util.Map.of("username", "admin", "password", "wrong", "loginType", "密码登录"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("密码错误")));
    }

    @Test
    void recordsPaginationAndTenantIsolation() throws Exception {
        String token = login("admin", "123456");
        var req = get("/api/records").param("module", "hazard").param("page", "1").param("size", "5")
                .header("Authorization", "Bearer " + token);
        JsonNode res = objectMapper.readTree(mvc.perform(req).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(0, res.path("code").asInt());
        assertTrue(res.path("data").path("total").asLong() > 0);
        assertEquals(5, res.path("data").path("rows").size());

        var other = get("/api/records").param("module", "hazard").param("page", "1").param("size", "20")
                .header("Authorization", "Bearer " + token).header("X-Tenant-Id", "2");
        JsonNode res2 = objectMapper.readTree(mvc.perform(other).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(0, res2.path("code").asInt());
        for (JsonNode row : res2.path("data").path("rows")) {
            assertEquals(2, row.path("tenantId").asLong(), "跨租户数据不应出现");
        }
    }

    @Test
    void createDetailTransitionAndFourEyes() throws Exception {
        String token = login("admin", "123456");
        String created = postJson("/api/records?module=hazard", token, null,
                "{\"title\":\"单测隐患-四眼校验\",\"status\":\"待分配\",\"level\":\"一般\",\"rectifier\":\"张安全\",\"rectifyBefore\":\"https://cdn.ehs.safema.cn/demo/before.jpg\"}");
        JsonNode c = objectMapper.readTree(created);
        assertEquals(0, c.path("code").asInt(), created);
        long id = c.path("data").path("id").asLong();
        assertTrue(id > 0);

        mvc.perform(get("/api/records/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("单测隐患-四眼校验"))
                .andExpect(jsonPath("$.data.timeline").isArray());

        String denied = postJson("/api/records/" + id + "/transition", token, null,
                "{\"toStatus\":\"审核通过\",\"comment\":\"自审\"}");
        assertTrue(objectMapper.readTree(denied).path("message").asText().contains("四眼原则"), denied);

        String ok = postJson("/api/records?module=hazard", token, null,
                "{\"title\":\"单测隐患-正常流转\",\"status\":\"待分配\",\"level\":\"一般\",\"rectifier\":\"李环安\",\"rectifyBefore\":\"https://cdn.ehs.safema.cn/demo/before.jpg\"}");
        long okId = objectMapper.readTree(ok).path("data").path("id").asLong();
        for (String target : new String[]{"待整改", "待审核", "审核通过"}) {
            String extra = "待审核".equals(target)
                    ? ",\"rectifyDesc\":\"单测整改完成\",\"rectifyAfter\":\"https://cdn.ehs.safema.cn/demo/after.jpg\""
                    : "";
            String r = postJson("/api/records/" + okId + "/transition", token, null,
                    "{\"toStatus\":\"" + target + "\",\"comment\":\"单测流转\"" + extra + "}");
            assertEquals(0, objectMapper.readTree(r).path("code").asInt(), r);
        }
        mvc.perform(get("/api/records/" + okId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("审核通过"));
    }

    @Test
    void workerHasNoApprovalRightButCanSubmitRectification() throws Exception {
        String worker = login("worker", "123456");
        String ehs = login("ehs", "123456");
        String created = postJson("/api/records?module=hazard", ehs, null,
                "{\"title\":\"单测权限分离\",\"status\":\"待整改\",\"level\":\"一般\",\"rectifier\":\"陈晓明\"}");
        long id = objectMapper.readTree(created).path("data").path("id").asLong();
        assertTrue(id > 0);

        // 员工越权审批 -> 403
        String denied = postJson("/api/records/" + id + "/transition", worker, null,
                "{\"toStatus\":\"审核通过\",\"comment\":\"越权审批\"}");
        JsonNode dj = objectMapper.readTree(denied);
        assertEquals(403, dj.path("code").asInt(), denied);
        assertTrue(dj.path("message").asText().contains("无审批权限"), denied);

        // 员工提交整改（含整改描述与整改后照片）-> 允许
        String submitted = postJson("/api/records/" + id + "/transition", worker, null,
                "{\"toStatus\":\"待审核\",\"comment\":\"已完成整改\","
                        + "\"rectifyDesc\":\"已更换灭火器\",\"rectifyAfter\":\"https://cdn.ehs.safema.cn/demo/after.jpg\"}");
        assertEquals(0, objectMapper.readTree(submitted).path("code").asInt(), submitted);

        // EHS 管理员审核通过 -> 允许
        String approved = postJson("/api/records/" + id + "/transition", ehs, null,
                "{\"toStatus\":\"审核通过\",\"comment\":\"审核通过\"}");
        assertEquals(0, objectMapper.readTree(approved).path("code").asInt(), approved);
    }

    @Test
    void employeeViewHasNoEditDeleteApproveOrReverse() throws Exception {
        String admin = login("admin", "123456");
        String worker = login("worker", "123456");
        String ehs = login("ehs", "123456");

        // 管理员读取一条积分管理记录（员工视角不能维护该模块）
        String listBody = mvc.perform(get("/api/records").param("module", "points").param("page", "1").param("size", "5")
                .header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        JsonNode listJson = objectMapper.readTree(listBody);
        assertEquals(0, listJson.path("code").asInt(), listBody);
        assertTrue(listJson.path("data").path("rows").size() > 0, listBody);
        long pid = listJson.path("data").path("rows").get(0).path("id").asLong();
        assertTrue(pid > 0);

        // 普通员工：编辑积分记录 -> 403
        String updBody = mvc.perform(put("/api/records/" + pid).header("Authorization", "Bearer " + worker)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"越权修改\"}"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(403, objectMapper.readTree(updBody).path("code").asInt(), updBody);

        // 普通员工：删除积分记录 -> 403
        String delBody = mvc.perform(delete("/api/records/" + pid).header("Authorization", "Bearer " + worker))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(403, objectMapper.readTree(delBody).path("code").asInt(), delBody);

        // 普通员工：新增积分记录 -> 403
        String createByWorker = postJson("/api/records?module=points", worker, null,
                "{\"title\":\"员工越权新增积分\",\"status\":\"待审核\",\"points\":5}");
        assertEquals(403, objectMapper.readTree(createByWorker).path("code").asInt(), createByWorker);

        // Web 成员视角（X-View-Mode: member）后端降权：编辑 / 删除同样 403
        String memberUpd = mvc.perform(put("/api/records/" + pid).header("Authorization", "Bearer " + admin)
                .header("X-View-Mode", "member").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"成员视角修改\"}"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(403, objectMapper.readTree(memberUpd).path("code").asInt(), memberUpd);
        String memberDel = mvc.perform(delete("/api/records/" + pid).header("Authorization", "Bearer " + admin)
                .header("X-View-Mode", "member"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(403, objectMapper.readTree(memberDel).path("code").asInt(), memberDel);

        // 隐患流转：审核通过后员工不能再回退到待审核
        String hz = postJson("/api/records?module=hazard", ehs, null,
                "{\"title\":\"单测回退防护\",\"status\":\"待整改\",\"level\":\"一般\",\"rectifier\":\"陈晓明\"}");
        long hid = objectMapper.readTree(hz).path("data").path("id").asLong();
        assertTrue(hid > 0);
        String submit = postJson("/api/records/" + hid + "/transition", worker, null,
                "{\"toStatus\":\"待审核\",\"comment\":\"已完成整改\","
                        + "\"rectifyDesc\":\"已更换灭火器\",\"rectifyAfter\":\"https://cdn.ehs.safema.cn/demo/after.jpg\"}");
        assertEquals(0, objectMapper.readTree(submit).path("code").asInt(), submit);
        String approved = postJson("/api/records/" + hid + "/transition", ehs, null,
                "{\"toStatus\":\"审核通过\",\"comment\":\"审核通过\"}");
        assertEquals(0, objectMapper.readTree(approved).path("code").asInt(), approved);
        String reverse = postJson("/api/records/" + hid + "/transition", worker, null,
                "{\"toStatus\":\"待审核\",\"comment\":\"越权回退\"}");
        JsonNode rj = objectMapper.readTree(reverse);
        assertEquals(403, rj.path("code").asInt(), reverse);
        assertTrue(rj.path("message").asText().contains("不可再流转"), reverse);
    }

    @Test
    void hazardTransitionPrerequisites() throws Exception {
        String ehs = login("ehs", "123456");
        String worker = login("worker", "123456");

        // 1. 创建待分配隐患：缺少整改前照片 -> 400
        String noPhoto = postJson("/api/records?module=hazard", ehs, null,
                "{\"title\":\"单测-缺整改前照片\",\"status\":\"待分配\",\"level\":\"一般\",\"rectifier\":\"陈晓明\"}");
        JsonNode np = objectMapper.readTree(noPhoto);
        assertEquals(400, np.path("code").asInt(), noPhoto);
        assertTrue(np.path("message").asText().contains("整改前照片"), noPhoto);

        // 2. 带整改前照片创建成功
        String created = postJson("/api/records?module=hazard", ehs, null,
                "{\"title\":\"单测-流转前提\",\"status\":\"待分配\",\"level\":\"一般\",\"rectifier\":\"陈晓明\","
                        + "\"rectifyBefore\":\"https://cdn.ehs.safema.cn/demo/before.jpg\"}");
        JsonNode cj = objectMapper.readTree(created);
        assertEquals(0, cj.path("code").asInt(), created);
        long id = cj.path("data").path("id").asLong();
        assertTrue(id > 0);

        // 3. 待分配 -> 待整改（正常指派，允许）
        String assign = postJson("/api/records/" + id + "/transition", ehs, null,
                "{\"toStatus\":\"待整改\",\"comment\":\"指派整改\"}");
        assertEquals(0, objectMapper.readTree(assign).path("code").asInt(), assign);

        // 4. 待整改 -> 待审核：缺少整改描述 / 整改后照片 -> 400
        String noDesc = postJson("/api/records/" + id + "/transition", worker, null,
                "{\"toStatus\":\"待审核\",\"comment\":\"已整改\"}");
        JsonNode nd = objectMapper.readTree(noDesc);
        assertEquals(400, nd.path("code").asInt(), noDesc);
        assertTrue(nd.path("message").asText().contains("整改描述"), noDesc);

        // 5. 仅补描述仍缺整改后照片 -> 400
        String noAfter = postJson("/api/records/" + id + "/transition", worker, null,
                "{\"toStatus\":\"待审核\",\"comment\":\"已整改\",\"rectifyDesc\":\"已更换灭火器\"}");
        JsonNode na = objectMapper.readTree(noAfter);
        assertEquals(400, na.path("code").asInt(), noAfter);
        assertTrue(na.path("message").asText().contains("整改后照片"), noAfter);

        // 6. 整改人 + 描述 + 整改后照片齐全 -> 0（走整改人专用提交接口，自动进入待审核）
        String full = postJson("/api/records/" + id + "/rectify", worker, null,
                "{\"rectifyDesc\":\"已更换灭火器\",\"rectifyAfter\":\"https://cdn.ehs.safema.cn/demo/after.jpg\"}");
        JsonNode fj = objectMapper.readTree(full);
        assertEquals(0, fj.path("code").asInt(), full);
        assertEquals("待审核", fj.path("data").path("status").asText(), full);

        // 7. 整改人提交接口缺少整改照片 -> 400
        String created2 = postJson("/api/records?module=hazard", ehs, null,
                "{\"title\":\"单测-整改提交校验\",\"status\":\"待整改\",\"level\":\"一般\",\"rectifier\":\"陈晓明\","
                        + "\"rectifyBefore\":\"https://cdn.ehs.safema.cn/demo/before.jpg\"}");
        long id2 = objectMapper.readTree(created2).path("data").path("id").asLong();
        String missingPhoto = postJson("/api/records/" + id2 + "/rectify", worker, null,
                "{\"rectifyDesc\":\"缺照片\"}");
        assertEquals(400, objectMapper.readTree(missingPhoto).path("code").asInt(), missingPhoto);
    }
}
