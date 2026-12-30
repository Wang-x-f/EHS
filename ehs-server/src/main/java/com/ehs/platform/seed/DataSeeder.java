package com.ehs.platform.seed;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.controller.SystemController;
import com.ehs.platform.entity.*;
import com.ehs.platform.mapper.*;
import com.ehs.platform.meta.ModuleCatalog;
import com.ehs.platform.meta.ModuleDef;
import com.ehs.platform.security.AuthService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 首次启动自动灌入贴近线上业务场景的演示数据（多租户 / 全模块 / 时间轴 / 待办） */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {
    private final SysTenantMapper tenantMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserMapper userMapper;
    private final SysOrgGroupMapper groupMapper;
    private final SysDictMapper dictMapper;
    private final BizRecordMapper recordMapper;
    private final RecordEventMapper eventMapper;
    private final SysTodoMapper todoMapper;
    private final SysMessageMapper messageMapper;
    private final SysAuditLogMapper auditMapper;
    private final SysExportJobMapper exportJobMapper;
    private final SysScheduleMapper scheduleMapper;
    private final ModuleCatalog catalog;
    private final ObjectMapper objectMapper;
    private final AuthService authService;

    private static final Random RND = new Random(20261229);
    private static final String[] OWNERS = {"张安全", "李环安", "王建国", "陈晓明", "刘慧", "周志强", "吴敏", "郑凯", "孙丽", "马超"};
    private static final String[] AREAS = {"A区生产车间", "B区危化品仓库", "C区办公楼", "D区动力站", "E区罐区", "厂区公共区域"};
    private static final String[] LEVELS = {"重大", "较大", "一般", "低风险"};
    private static final String[] TAGS = {"重点督办", "高频", "新发现", "需复查", "外协"};

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (tenantMapper.selectCount(null) > 0) {
            normalizeMessageAudience();
            normalizeSeededHazards();
            log.info("EHS 演示数据已存在，跳过初始化");
            return;
        }
        log.info("开始初始化 EHS 演示数据 ...");
        seedRoles();
        seedTenants();
        seedGroups();
        seedUsers();
        seedDicts();
        seedRecords();
        seedMessagesAuditSchedules();
        normalizeMessageAudience();
        normalizeSeededHazards();
        log.info("EHS 演示数据初始化完成，业务记录数：{}", recordMapper.selectCount(null));
    }

    private void seedRoles() {
        String[][] roles = {
                {"admin", "企业主管理员", "ALL", "*", "全部菜单与数据权限，含套餐订购"},
                {"sub_admin", "子管理员", "GROUP", "record:*", "仅所辖分组数据与审批"},
                {"ehs", "EHS 管理员（安全）", "ALL", "hazard:*,permit:*,risk:*,check:*,archive:*", "隐患、作业票、风险、检查、档案"},
                {"worker", "成员", "SELF", "record:view,record:create", "现场上报、学习考试、个人档案"},
                {"manager", "管理层", "ALL", "dashboard:*,report:*", "全部看板与统计报表只读"},
                {"auditor", "外部审核（临时）", "ALL", "evidence:*", "限时证据包只读导出"}
        };
        for (String[] r : roles) {
            SysRole e = new SysRole();
            e.setCode(r[0]); e.setName(r[1]); e.setDataScope(r[2]); e.setPermissions(r[3]); e.setDescription(r[4]);
            roleMapper.insert(e);
        }
    }

    private void seedTenants() {
        String[][] tenants = {
                {"EHS-GROUP", "EHS平台（集团总部）", "EHS平台", "张安全", "13800138001", "2027-12-31"},
                {"EHS-PLANT1", "化工一厂", "化工一厂", "李环安", "13800138002", "2027-06-30"},
                {"EHS-PLANT2", "智造二厂", "智造二厂", "王建国", "13800138003", "2027-09-30"}
        };
        for (String[] t : tenants) {
            SysTenant e = new SysTenant();
            e.setCode(t[0]); e.setName(t[1]); e.setShortName(t[2]); e.setContact(t[3]);
            e.setPhone(t[4]); e.setExpireDate(t[5]); e.setStatus("正常");
            e.setQuotaUsers(500); e.setQuotaStorageMb(10240); e.setQuotaAiCredit(100000);
            tenantMapper.insert(e);
        }
    }

    private void seedGroups() {
        Object[][] groups = {
                {1L, 0L, "EHS平台", "#165DFF", 1, "张安全"},
                {1L, 1L, "安环部", "#00B42A", 2, "李环安"},
                {1L, 1L, "生产运营中心", "#FF7D00", 3, "王建国"},
                {1L, 3L, "第一生产车间", "#722ED1", 4, "陈晓明"},
                {1L, 4L, "甲班", "#F53F3F", 5, "刘慧"},
                {1L, 3L, "第二生产车间", "#14C9C9", 6, "周志强"},
                {1L, 1L, "设备动力部", "#EB0AA4", 7, "吴敏"},
                {1L, 1L, "仓储物流部", "#FFC72C", 8, "郑凯"},
                {1L, 1L, "行政人事部", "#86909C", 9, "孙丽"},
                {2L, 0L, "化工一厂", "#165DFF", 1, "李环安"},
                {2L, 10L, "合成车间", "#FF7D00", 2, "陈晓明"},
                {2L, 10L, "危化品库区", "#F53F3F", 3, "吴敏"},
                {3L, 0L, "智造二厂", "#00B42A", 1, "王建国"},
                {3L, 13L, "装配车间", "#722ED1", 2, "周志强"}
        };
        for (Object[] g : groups) {
            SysOrgGroup e = new SysOrgGroup();
            e.setTenantId((Long) g[0]); e.setParentId((Long) g[1]); e.setName((String) g[2]);
            e.setColor((String) g[3]); e.setSortNo((Integer) g[4]); e.setLeaderName((String) g[5]);
            groupMapper.insert(e);
        }
    }

    private void seedUsers() {
        String[][] users = {
                {"admin", "张安全", "13800138001", "admin", "1", "1", "1", "EHS平台", "平台主管理员"},
                {"ehs", "李环安", "13800138002", "ehs", "2", "1", "2", "安环部", "EHS 管理员"},
                {"subadmin", "王建国", "13800138003", "sub_admin", "3", "1", "3", "生产运营中心", "生产运营总监"},
                {"worker", "陈晓明", "13800138004", "worker", "4", "1", "4", "第一生产车间", "车间班组长"},
                {"manager", "赵明远", "13800138005", "manager", "9", "1", "9", "行政人事部", "总经理"},
                {"auditor", "孙审核", "13800138006", "auditor", "2", "1", "2", "安环部", "外部审核员"},
                {"plant1", "刘慧", "13800138007", "admin", "11", "2", "11", "合成车间", "一厂管理员"},
                {"plant2", "周志强", "13800138008", "admin", "14", "3", "14", "装配车间", "二厂管理员"}
        };
        String hash = AuthService.PASSWORD_ENCODER.encode("123456");
        for (String[] u : users) {
            SysUser e = new SysUser();
            e.setTenantId(Long.valueOf(u[5]));
            e.setUsername(u[0]); e.setPassword(hash); e.setRealName(u[1]); e.setPhone(u[2]);
            e.setIdCard("32010219900" + (10000000 + RND.nextInt(89999999)));
            e.setRoleCode(u[3]); e.setGroupId(Long.valueOf(u[6])); e.setGroupName(u[7]);
            e.setPosition(u[8]); e.setStatus("在职"); e.setActivated(1); e.setMustChangePwd(0);
            e.setMemberView(0); e.setFirstLoginAt(LocalDateTime.now().minusDays(30));
            userMapper.insert(e);
        }
    }

    private void seedDicts() {
        Map<String, List<String[]>> dicts = new LinkedHashMap<>();
        dicts.put("status", List.of(
                new String[]{"待分配", "#FF7D00"}, new String[]{"待整改", "#F53F3F"}, new String[]{"待审核", "#165DFF"},
                new String[]{"审核通过", "#00B42A"}, new String[]{"无需整改", "#86909C"}, new String[]{"生效中", "#00B42A"},
                new String[]{"有效期预警", "#FF7D00"}, new String[]{"年审预警", "#FFC72C"}, new String[]{"已失效", "#F53F3F"},
                new String[]{"进行中", "#165DFF"}, new String[]{"已完成", "#00B42A"}, new String[]{"已结束", "#86909C"},
                new String[]{"已过期", "#F53F3F"}, new String[]{"已关闭", "#86909C"}, new String[]{"已终止", "#86909C"},
                new String[]{"正常运行", "#00B42A"}, new String[]{"带病运行", "#F53F3F"}, new String[]{"停机待修", "#FF7D00"},
                new String[]{"停用", "#86909C"}, new String[]{"报废", "#86909C"}, new String[]{"待审批", "#FF7D00"},
                new String[]{"待作业", "#165DFF"}, new String[]{"作业中", "#722ED1"}, new String[]{"待验收", "#14C9C9"},
                new String[]{"在职", "#00B42A"}, new String[]{"离职", "#86909C"}, new String[]{"冻结", "#F53F3F"},
                new String[]{"待签署", "#FF7D00"}, new String[]{"已发布", "#00B42A"}, new String[]{"待处理", "#FF7D00"},
                new String[]{"达标", "#00B42A"}, new String[]{"超标", "#F53F3F"}, new String[]{"待签收", "#FF7D00"},
                new String[]{"未读", "#165DFF"}, new String[]{"已读", "#86909C"}, new String[]{"已生成", "#00B42A"}
        ));
        dicts.put("level", List.of(new String[]{"重大", "#F53F3F"}, new String[]{"较大", "#FF7D00"},
                new String[]{"一般", "#165DFF"}, new String[]{"低风险", "#00B42A"}));
        dicts.put("priority", List.of(new String[]{"紧急", "#F53F3F"}, new String[]{"高", "#FF7D00"},
                new String[]{"普通", "#165DFF"}, new String[]{"低", "#86909C"}));
        int sort = 0;
        for (var entry : dicts.entrySet()) {
            for (String[] d : entry.getValue()) {
                SysDict e = new SysDict();
                e.setDictType(entry.getKey()); e.setCode(d[0]); e.setLabel(d[0]); e.setColor(d[1]); e.setSortNo(sort++);
                dictMapper.insert(e);
            }
        }
    }

    private void seedRecords() throws Exception {
        List<ModuleDef> modules = catalog.all();
        int seq = 1;
        for (ModuleDef def : modules) {
            int count = baseCount(def.getCode());
            for (int i = 0; i < count; i++) {
                BizRecord r = new BizRecord();
                r.setTenantId(1L);
                r.setModule(def.getCode());
                r.setCode(codePrefix(def.getCode()) + "-2026" + String.format("%04d", seq++));
                r.setTitle(titleFor(def, i));
                String st = def.getStatusTabs().get(i % def.getStatusTabs().size());
                r.setStatus(st);
                r.setLevel(def.getCode().equals("hazard") || def.getCode().equals("risk") ? LEVELS[i % 4] : (i % 7 == 0 ? "较大" : "一般"));
                int groupIdx = RND.nextInt(9) + 1;
                r.setGroupId((long) groupIdx);
                r.setGroupName(groupName(groupIdx));
                r.setOwner(OWNERS[RND.nextInt(OWNERS.length)]);
                r.setArea(AREAS[RND.nextInt(AREAS.length)]);
                r.setLocation(r.getArea() + "-" + (RND.nextInt(9) + 1) + "号位");
                r.setSource(List.of("随手拍", "检查表", "检查计划", "视频分析").get(RND.nextInt(4)));
                r.setTags(TAGS[RND.nextInt(TAGS.length)]);
                LocalDate due = LocalDate.now().plusDays(RND.nextInt(45) - 12);
                r.setDueDate(due.toString());
                r.setOverdue(due.isBefore(LocalDate.now()) && !List.of("审核通过", "已完成", "已关闭", "无需整改", "已归档").contains(st) ? 1 : 0);
                r.setCreatedBy("1");
                r.setCreatedByName(OWNERS[RND.nextInt(OWNERS.length)]);
                LocalDateTime created = LocalDateTime.now().minusDays(RND.nextInt(45));
                r.setCreateTime(created);
                r.setUpdateTime(created.plusHours(RND.nextInt(24)));
                if (List.of("审核通过", "已完成", "已关闭", "无需整改", "已归档", "已签收", "已领取").contains(st)) {
                    r.setCompletedAt(r.getUpdateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
                }
                r.setPayloadJson(objectMapper.writeValueAsString(payloadFor(def, i, r)));
                recordMapper.insert(r);
                seedEventsFor(r, def);
            }
        }
        // 为子企业补充少量数据以验证多租户数据域切换
        for (long tid : List.of(2L, 3L)) {
            for (String mod : List.of("hazard", "permit", "equipment", "certificate", "training-online")) {
                ModuleDef def = catalog.get(mod);
                for (int i = 0; i < 4; i++) {
                    BizRecord r = new BizRecord();
                    r.setTenantId(tid); r.setModule(mod);
                    r.setCode(codePrefix(mod) + "-SUB" + tid + "-" + String.format("%03d", i + 1));
                    r.setTitle((tid == 2 ? "化工一厂 · " : "智造二厂 · ") + titleFor(def, i));
                    r.setStatus(def.getStatusTabs().get(i % def.getStatusTabs().size()));
                    r.setLevel(LEVELS[i % 4]);
                    r.setOwner(OWNERS[i]); r.setGroupName(tid == 2 ? "合成车间" : "装配车间");
                    r.setArea(AREAS[i]); r.setDueDate(LocalDate.now().plusDays(3 + i).toString());
                    r.setCreatedByName("李环安"); r.setCreateTime(LocalDateTime.now().minusDays(i + 1));
                    r.setUpdateTime(r.getCreateTime());
                    r.setPayloadJson("{}");
                    recordMapper.insert(r);
                }
            }
        }
    }

    private int baseCount(String code) {
        return switch (code) {
            case "hazard" -> 28;
            case "permit" -> 18;
            case "certificate" -> 16;
            case "equipment" -> 15;
            case "training-online", "training-offline", "exam", "visitor", "contractor", "risk",
                 "check-plan", "supplies", "employee-file", "org-member", "responsibility", "env-waste" -> 10;
            case "monitor-record", "law-library", "points", "archive", "knowledge", "ai-report",
                 "ai-hazard-analysis", "org-notice", "message" -> 6;
            default -> 3;
        };
    }

    private String codePrefix(String code) {
        return switch (code) {
            case "hazard" -> "YH"; case "permit" -> "ZY"; case "risk" -> "FX"; case "check-plan" -> "JH";
            case "equipment" -> "SB"; case "certificate" -> "ZS"; case "training-online" -> "PX";
            case "exam" -> "KS"; case "visitor" -> "FK"; case "contractor" -> "CBS";
            case "supplies" -> "YP"; case "employee-file" -> "DA"; case "env-waste" -> "WF";
            case "emg-accident" -> "SG"; default -> "EH";
        };
    }

    private String groupName(int idx) {
        return switch (idx) {
            case 1 -> "EHS平台"; case 2 -> "安环部"; case 3 -> "生产运营中心"; case 4 -> "第一生产车间";
            case 5 -> "甲班"; case 6 -> "第二生产车间"; case 7 -> "设备动力部"; case 8 -> "仓储物流部";
            default -> "行政人事部";
        };
    }

    private String titleFor(ModuleDef def, int i) {
        return switch (def.getCode()) {
            case "hazard" -> List.of(
                    "B区危化品仓库灭火器压力不足，需立即更换",
                    "A区生产车间2号配电箱未张贴警示标识",
                    "动火作业现场未配备接火盆与灭火器材",
                    "甲类罐区静电接地夹接触不良",
                    "叉车通道被物料占用，影响应急疏散",
                    "高处作业人员未系挂安全带",
                    "有限空间作业前气体检测记录缺失",
                    "车间安全出口指示灯损坏",
                    "临时用电线缆跨越通道未做防护",
                    "危废暂存间防渗漏托盘破损").get(i % 10) + (i >= 10 ? "（复检#" + (i / 10 + 1) + "）" : "");
            case "permit" -> List.of("A区反应釜检修动火作业", "3号储罐受限空间清理", "管廊高处管线焊接",
                    "配电室临时用电改造", "吊装2吨反应釜就位", "厂区主干道动土开挖", "盲板抽堵隔离作业", "界区管线断路施工").get(i % 8);
            case "certificate" -> List.of("低压电工特种作业操作证", "压力容器操作证", "焊工特种作业证",
                    "叉车司机特种设备作业人员证", "安全管理人员资格证", "危险化学品安全作业证",
                    "特种设备使用登记证", "职业健康体检合格证明").get(i % 8);
            case "equipment" -> List.of("2号离心机", "3号反应釜", "1号空压机", "DCS控制柜", "10吨桥式起重机",
                    "防爆叉车", "循环冷却水塔", "可燃气体报警器", "应急发电机", "液氨储罐").get(i % 10);
            case "training-online" -> List.of("2026年安全生产法专题培训", "新员工三级安全教育（公司级）",
                    "危化品装卸安全操作规范", "动火作业安全管理", "有限空间作业风险防控", "应急处置与疏散演练理论课").get(i % 6);
            case "training-offline" -> List.of("消防器材实操演练", "正压式空气呼吸器佩戴实训", "班组安全经验分享会").get(i % 3);
            case "exam" -> List.of("2026年度安全知识全员考试", "特种作业人员复审考试", "危化品安全规范专项测试").get(i % 3);
            case "visitor" -> List.of("生态环境局安全检查组来访", "设备供应商技术洽谈", "第三方安全评价机构现场审核", "客户参观学习").get(i % 4);
            case "contractor" -> List.of("中建安装工程有限公司", "华兴设备检修有限公司", "安达危化运输有限公司").get(i % 3);
            case "risk" -> List.of("甲类罐区泄漏风险", "反应釜超温超压风险", "变配电室触电风险", "高处坠落风险", "机械伤害风险").get(i % 5);
            case "check-plan" -> List.of("车间周度安全检查", "危化品库区每日巡检", "消防设施月度点检", "特种设备专项检查").get(i % 4);
            case "supplies" -> List.of("防静电工作服", "防毒面具滤毒盒", "安全帽", "防护手套", "防尘口罩").get(i % 5);
            case "employee-file" -> OWNERS[i % OWNERS.length];
            case "org-member" -> OWNERS[i % OWNERS.length];
            case "responsibility" -> List.of("2026年度安全生产责任书", "部门安全目标责任书", "班组岗位安全承诺书").get(i % 3);
            case "env-waste" -> List.of("废有机溶剂 HW06", "废矿物油 HW08", "含油抹布 HW49", "废活性炭 HW49").get(i % 4);
            case "law-library" -> List.of("《中华人民共和国安全生产法》第四十一条", "《危险化学品安全管理条例》第二十四条",
                    "《特种设备安全法》第三十二条", "《职业病防治法》第二十二条").get(i % 4);
            case "env-monitor" -> List.of("废气排口 VOCs 监测", "废水总排口 COD 监测", "厂界噪声监测").get(i % 3);
            case "emg-accident" -> List.of("(*) 设备异常停机事件复盘", "(*) 轻微泄漏未遂事件分析").get(i % 2);
            default -> def.getName() + " · 记录 " + (i + 1);
        };
    }

    private Map<String, Object> payloadFor(ModuleDef def, int i, BizRecord r) {
        Map<String, Object> p = new LinkedHashMap<>();
        switch (def.getCode()) {
            case "hazard" -> {
                p.put("hazardType", List.of("设备设施", "动火作业", "用电安全", "消防通道", "个体防护", "危化品存放").get(i % 6));
                p.put("source", r.getSource());
                p.put("rectifier", OWNERS[(i + 2) % OWNERS.length]);
                p.put("lawRef", "《安全生产法》第四十一条：生产经营单位应当建立健全并落实生产安全事故隐患排查治理制度");
                // 整改材料仅在实际提交整改（待审核）及之后的状态出现，避免「待分配却已整改拍照」的矛盾数据
                if (List.of("待审核", "审核通过").contains(r.getStatus())) {
                    p.put("rectifyDesc", "已落实整改措施并完成现场复核，隐患闭环");
                    p.put("rectifyBefore", "https://cdn.ehs.safema.cn/demo/before.jpg");
                    p.put("rectifyAfter", "https://cdn.ehs.safema.cn/demo/after.jpg");
                } else if ("待整改".equals(r.getStatus())) {
                    p.put("rectifyBefore", "https://cdn.ehs.safema.cn/demo/before.jpg");
                }
            }
            case "permit" -> {
                p.put("permitType", List.of("动火作业", "受限空间", "盲板抽堵", "高处作业", "吊装作业", "临时用电", "动土作业", "断路作业").get(i % 8));
                p.put("workLevel", List.of("一级", "二级", "三级").get(i % 3));
                p.put("gasCheck", i % 2 == 0 ? "合格 (≤30min)" : "待检测");
                p.put("approver", "李环安");
                p.put("monitor", OWNERS[(i + 3) % OWNERS.length]);
                p.put("workerCert", "已校验");
                p.put("safetyMeasures", "1. 作业前气体检测合格；2. 配备灭火器材；3. 专人监护；4. 完工后现场清理确认");
            }
            case "certificate" -> {
                p.put("certSubject", List.of("人员", "企业", "设备").get(i % 3));
                p.put("certHolder", OWNERS[i % OWNERS.length]);
                p.put("certName", titleFor(def, i));
                p.put("certNo", "T3201" + (20240000 + i * 137));
                p.put("issuer", "应急管理局 / 市场监管局");
                p.put("issueDate", LocalDate.now().minusYears(2).toString());
                p.put("validUntil", r.getDueDate());
                p.put("reviewCycle", "3");
            }
            case "equipment" -> {
                p.put("assetNo", "SB-" + (10000 + i * 17));
                p.put("model", "EX-" + (200 + i));
                p.put("manufacturer", "中石化机械 / 沈阳鼓风机");
                p.put("special", i % 3 == 0 ? "是" : "否");
                p.put("nextCheckDate", r.getDueDate());
            }
            case "training-online", "training-offline" -> {
                p.put("category", List.of("法规标准", "安全技能", "特种作业", "应急处置").get(i % 4));
                p.put("hours", 2 + (i % 4) * 2);
                p.put("totalUsers", 60 + i * 7);
                p.put("completed", 30 + i * 5);
                p.put("rate", (int) ((30.0 + i * 5) / (60.0 + i * 7) * 100) + "%");
                p.put("examRequired", i % 2 == 0 ? "是" : "否");
            }
            case "exam" -> { p.put("score", 100); p.put("passScore", 80); p.put("questionCount", 20 + i * 5); p.put("avgScore", 78 + i); }
            case "employee-file" -> {
                p.put("phone", "1380013" + (8000 + i));
                p.put("position", List.of("操作工", "班组长", "安全员", "设备工程师").get(i % 4));
                p.put("hours", 16 + i * 6); p.put("points", 80 + i * 25);
                p.put("certCount", 1 + i % 4); p.put("qualification", i % 3 == 0 ? "具备" : "待补齐");
            }
            case "visitor" -> {
                p.put("visitorName", OWNERS[i % OWNERS.length]);
                p.put("company", List.of("生态环境局", "中建安装", "华兴检修", "第三方评价机构").get(i % 4));
                p.put("purpose", List.of("商务洽谈", "园区作业", "政务视察", "学习参观").get(i % 4));
                p.put("receiver", "张安全"); p.put("examScore", 85 + i % 15);
            }
            case "risk" -> {
                p.put("riskValue", 20 + i * 18);
                p.put("measureType", List.of("工程技术", "管理控制", "培训教育", "个体防护", "应急处置").get(i % 5));
                p.put("controlLevel", List.of("公司级", "车间部门级", "班组级", "岗位级").get(i % 4));
                p.put("checkCycle", List.of("每天", "每周", "每月", "每季").get(i % 4));
            }
            case "check-plan" -> {
                p.put("cycle", List.of("单次", "每天", "每周", "每月").get(i % 4));
                p.put("executeMode", i % 2 == 0 ? "单人完成" : "全员完成");
                p.put("scanRequired", i % 3 == 0 ? "是" : "否");
                p.put("templateName", "综合安全检查表");
            }
            case "supplies" -> {
                p.put("supplyName", titleFor(def, i)); p.put("spec", "L / 均码");
                p.put("stock", 20 + i * 9); p.put("threshold", 15); p.put("needSignature", "是");
            }
            case "responsibility" -> { p.put("signer", OWNERS[i % OWNERS.length]); p.put("version", "V2026.1"); p.put("signTime", "2026-01-" + (10 + i)); }
            case "contractor" -> { p.put("leader", OWNERS[i % OWNERS.length]); p.put("peopleCount", 20 + i * 8); p.put("rating", List.of("A", "B", "C", "D").get(i % 4)); p.put("qualification", "齐全"); }
            case "points" -> { p.put("pointValue", 5 + i * 2); p.put("pointType", "隐患整改"); p.put("operator", "李环安"); }
            case "env-waste" -> { p.put("wasteCode", "HW0" + (6 + i % 4)); p.put("quantity", 0.2 + i * 0.15); }
            case "env-monitor" -> { p.put("value", 12 + i * 3.5); p.put("standard", 20); }
            case "ai-hazard-analysis" -> { p.put("aiResult", "AI 识别该隐患与近 90 天同区域重复出现 3 次，建议增加专项排查；结果仅供参考"); }
            case "law-library" -> { p.put("lawScope", i % 2 == 0 ? "通用" : "企业专属"); p.put("article", "生产经营单位必须遵守本法和其他有关安全生产的法律、法规，加强安全生产管理"); }
            default -> {}
        }
        return p;
    }

    private void seedEventsFor(BizRecord r, ModuleDef def) {
        if ("hazard".equals(def.getCode())) {
            rebuildHazardTimeline(r, r.getStatus());
            return;
        }
        TenantContext.Context ctx = new TenantContext.Context();
        ctx.setTenantId(1L); ctx.setUserId(1L); ctx.setUserName("admin"); ctx.setDisplayName("张安全");
        addEvent(r, "创建", null, def.getStatusTabs().get(0), r.getCreatedByName(), "通过 Web / 小程序创建记录");
        int idx = def.getStatusTabs().indexOf(r.getStatus());
        if (idx > 0) {
            addEvent(r, "状态流转", def.getStatusTabs().get(0), r.getStatus(), "李环安", "现场核查完成，流转至「" + r.getStatus() + "」");
        }
        if (r.getOverdue() != null && r.getOverdue() == 1) {
            addEvent(r, "超期升级", r.getStatus(), r.getStatus(), "系统定时任务", "超过整改期限，已升级提醒上级与 EHS 管理员");
        }
    }

    /**
     * 演示隐患数据一致性修正（幂等，每次启动执行）：
     * 1. 已存在整改描述 / 整改后照片的「待分配 / 待整改」记录，统一流转为「待审核」，进入审批；
     *    保留少量待分配 / 待整改样例并清理其不应存在的整改材料；
     * 2. 按目标状态重建完整时间轴（创建 → 指派整改 → 提交整改 → 审核通过）。
     */
    private void normalizeSeededHazards() {
        List<BizRecord> list = recordMapper.selectList(new LambdaQueryWrapper<BizRecord>()
                .eq(BizRecord::getTenantId, 1L).eq(BizRecord::getModule, "hazard").orderByAsc(BizRecord::getId));
        int keptAssign = 0, keptRectify = 0, promoted = 0, rebuilt = 0;
        for (BizRecord r : list) {
            if (r.getCode() == null || !r.getCode().matches("YH-2026\\d{4}")) continue;
            Map<String, Object> p = parsePayload(r);
            boolean hasEvidence = hasText(p.get("rectifyAfter")) || hasText(p.get("rectifyDesc"));
            String status = r.getStatus();
            String target = status;
            if (("待分配".equals(status) || "待整改".equals(status)) && hasEvidence) {
                if ("待分配".equals(status) && keptAssign < 3) {
                    keptAssign++;
                    p.remove("rectifyDesc"); p.remove("rectifyAfter"); p.remove("rectifyBefore");
                } else if ("待整改".equals(status) && keptRectify < 3) {
                    keptRectify++;
                    p.remove("rectifyDesc"); p.remove("rectifyAfter");
                } else {
                    target = "待审核";
                    promoted++;
                }
            } else if ("待分配".equals(status)) {
                p.remove("rectifyDesc"); p.remove("rectifyAfter"); p.remove("rectifyBefore");
            } else if ("待整改".equals(status)) {
                p.remove("rectifyDesc"); p.remove("rectifyAfter");
            } else if ("无需整改".equals(status)) {
                p.remove("rectifyDesc"); p.remove("rectifyAfter");
            }
            boolean statusChanged = !target.equals(status);
            if (statusChanged) {
                r.setStatus(target);
                r.setUpdateTime(LocalDateTime.now());
            }
            String newJson = r.getPayloadJson();
            try { newJson = objectMapper.writeValueAsString(p); } catch (Exception ignored) { }
            boolean payloadDirty = !Objects.equals(r.getPayloadJson(), newJson);
            r.setPayloadJson(newJson);
            if (statusChanged || payloadDirty) recordMapper.updateById(r);
            if (rebuildHazardTimeline(r, target)) rebuilt++;
        }
        if (promoted > 0 || rebuilt > 0) {
            log.info("演示隐患数据一致性修正：{} 条已整改拍照记录流转为待审核，{} 条时间轴已补齐", promoted, rebuilt);
        }
    }

    private boolean rebuildHazardTimeline(BizRecord r, String status) {
        List<String[]> steps = new ArrayList<>();
        steps.add(new String[]{"创建", null, "待分配", r.getCreatedByName(), "通过 Web / 小程序创建记录"});
        if (List.of("待整改", "待审核", "审核通过", "无需整改").contains(status)) {
            steps.add(new String[]{"指派整改", "待分配", "待整改", "李环安", "已指派整改责任人并明确整改期限"});
        }
        if (List.of("待审核", "审核通过").contains(status)) {
            steps.add(new String[]{"提交整改", "待整改", "待审核", r.getOwner(), "已完成整改并上传整改后照片"});
        }
        if ("审核通过".equals(status)) {
            steps.add(new String[]{"审核通过", "待审核", "审核通过", "李环安", "整改到位，审核通过"});
        }
        if ("无需整改".equals(status)) {
            steps.add(new String[]{"无需整改", "待整改", "无需整改", "李环安", "经现场核实无需整改"});
        }
        if (r.getOverdue() != null && r.getOverdue() == 1) {
            steps.add(new String[]{"超期升级", status, status, "系统定时任务", "超过整改期限，已升级提醒上级与 EHS 管理员"});
        }
        List<RecordEvent> existing = eventMapper.selectList(new LambdaQueryWrapper<RecordEvent>()
                .eq(RecordEvent::getRecordId, r.getId()).orderByAsc(RecordEvent::getId));
        boolean match = existing.size() == steps.size();
        if (match) {
            for (int i = 0; i < steps.size(); i++) {
                RecordEvent e = existing.get(i);
                if (!Objects.equals(e.getAction(), steps.get(i)[0]) || !Objects.equals(e.getToStatus(), steps.get(i)[2])) {
                    match = false;
                    break;
                }
            }
        }
        if (!match) {
            eventMapper.delete(new LambdaQueryWrapper<RecordEvent>().eq(RecordEvent::getRecordId, r.getId()));
            LocalDateTime base = r.getCreateTime() == null ? LocalDateTime.now() : r.getCreateTime();
            for (int i = 0; i < steps.size(); i++) {
                String[] s = steps.get(i);
                insertEvent(r, s[0], s[1], s[2], s[3], s[4], base.plusHours(i + 1L));
            }
        }
        ensurePendingTodo(r, status);
        return !match;
    }

    private void ensurePendingTodo(BizRecord r, String status) {
        if (!List.of("待审批", "待整改", "待审核", "待签署", "待签收", "待处置", "待签名").contains(status)) return;
        long exists = todoMapper.selectCount(new LambdaQueryWrapper<SysTodo>()
                .eq(SysTodo::getRecordId, r.getId()).eq(SysTodo::getStatus, "待处理"));
        if (exists > 0) return;
        SysTodo todo = new SysTodo();
        todo.setTenantId(r.getTenantId());
        todo.setTitle(r.getCode() + " · " + r.getTitle());
        todo.setModule(r.getModule());
        todo.setRecordId(r.getId());
        todo.setType(status);
        todo.setAssigneeName(r.getOwner());
        todo.setStatus("待处理");
        todo.setPriority("重大".equals(r.getLevel()) ? "紧急" : "普通");
        todo.setDueDate(r.getDueDate());
        todo.setCreateTime(r.getCreateTime());
        todoMapper.insert(todo);
    }

    private void insertEvent(BizRecord r, String action, String from, String to, String operator, String comment, LocalDateTime time) {
        RecordEvent e = new RecordEvent();
        e.setTenantId(r.getTenantId());
        e.setRecordId(r.getId());
        e.setModule(r.getModule());
        e.setAction(action);
        e.setFromStatus(from);
        e.setToStatus(to);
        e.setOperatorName(operator);
        e.setComment(comment);
        e.setCreateTime(time);
        eventMapper.insert(e);
    }

    private Map<String, Object> parsePayload(BizRecord r) {
        if (r.getPayloadJson() == null || r.getPayloadJson().isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(r.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private boolean hasText(Object v) {
        return v != null && !String.valueOf(v).isBlank();
    }

    private void addEvent(BizRecord r, String action, String from, String to, String operator, String comment) {
        RecordEvent e = new RecordEvent();
        e.setTenantId(r.getTenantId()); e.setRecordId(r.getId()); e.setModule(r.getModule());
        e.setAction(action); e.setFromStatus(from); e.setToStatus(to);
        e.setOperatorName(operator); e.setComment(comment); e.setCreateTime(r.getCreateTime().plusHours(1));
        eventMapper.insert(e);
        if (List.of("待审批", "待整改", "待审核", "待签署", "待签收", "待处置", "待签名").contains(r.getStatus())
                && "创建".equals(action)) {
            SysTodo todo = new SysTodo();
            todo.setTenantId(r.getTenantId()); todo.setTitle(r.getCode() + " · " + r.getTitle());
            todo.setModule(r.getModule()); todo.setRecordId(r.getId()); todo.setType(r.getStatus());
            todo.setAssigneeName(r.getOwner()); todo.setStatus("待处理");
            todo.setPriority("重大".equals(r.getLevel()) ? "紧急" : "普通");
            todo.setDueDate(r.getDueDate()); todo.setCreateTime(r.getCreateTime());
            todoMapper.insert(todo);
        }
    }

    /** 存量消息归属修正：审批 / 督办类消息标记为管理层专属（user_id=0），避免推送给员工 */
    private void normalizeMessageAudience() {
        List<SysMessage> legacy = messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .isNull(SysMessage::getUserId));
        int fixed = 0;
        for (SysMessage m : legacy) {
            if (isManagementNotice(m)) {
                m.setUserId(SystemController.MANAGER_TARGET);
                messageMapper.updateById(m);
                fixed++;
            }
        }
        if (fixed > 0) log.info("已将 {} 条审批/督办类消息调整为仅管理层可见", fixed);
        // 若存量企业没有任何全员消息，补 3 条员工可见的指派/催办/培训通知，避免员工消息中心为空
        long broadcast = messageMapper.selectCount(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getTenantId, 1L).isNull(SysMessage::getUserId));
        if (broadcast == 0) {
            String[][] extra = {
                    {"指派通知", "您被指派处理：B区反应釜区域临时用电隐患整改"},
                    {"催办提醒", "请及时处理：YH-20261228-0001 消防通道堆放杂物"},
                    {"培训通知", "《动火作业安全规范》课程已发布，请在本周内完成学习"}
            };
            for (int i = 0; i < extra.length; i++) {
                SysMessage m = new SysMessage();
                m.setTenantId(1L);
                m.setTitle(extra[i][0]);
                m.setContent(extra[i][1]);
                m.setType("待办通知");
                m.setChannel("站内");
                m.setReadFlag(i == 2 ? 1 : 0);
                m.setCreateTime(LocalDateTime.now().minusHours(i + 1));
                messageMapper.insert(m);
            }
            log.info("已补充 3 条员工可见的全员消息");
        }
    }

    private boolean isManagementNotice(SysMessage m) {
        String title = m.getTitle() == null ? "" : m.getTitle();
        String content = m.getContent() == null ? "" : m.getContent();
        return title.startsWith("待审批") || title.startsWith("待审核") || title.startsWith("待处置")
                || title.startsWith("待核实") || title.startsWith("导出完成")
                || content.contains("待您审批") || content.contains("请立即督办") || content.contains("请审核")
                || content.contains("请安排复审") || content.contains("请接待人审批");
    }

    private void seedMessagesAuditSchedules() {
        // 前 6 条为管理层 / 审批角色专属（userId=0），后 3 条为全员（含员工）可见的指派、催办与培训通知
        String[][] msgs = {
                {"隐患超期提醒", "YH-20261201-0001 已超过整改期限 2 天，请立即督办"},
                {"待审批：动火作业票", "ZY-20261228-0003 待您审批，作业地点：A区反应釜检修"},
                {"证书到期预警", "3 张特种作业操作证将在 15 天内到期，请安排复审"},
                {"导出完成", "隐患中心_台账_20261229.csv 已生成，7 天后自动清理"},
                {"新成员入企申请", "陈晓明 申请加入第一生产车间，请审核"},
                {"访客申请", "生态环境局检查组 2 人预约今日来访，请接待人审批"},
                {"指派通知", "您被指派处理：B区反应釜区域临时用电隐患整改"},
                {"催办提醒", "请及时处理：YH-20261228-0001 消防通道堆放杂物"},
                {"培训通知", "《动火作业安全规范》课程已发布，请在本周内完成学习"}
        };
        for (int i = 0; i < msgs.length; i++) {
            SysMessage m = new SysMessage();
            m.setTenantId(1L); m.setUserId(i < 6 ? SystemController.MANAGER_TARGET : null);
            m.setTitle(msgs[i][0]); m.setContent(msgs[i][1]);
            m.setType(i % 2 == 0 ? "预警提醒" : "待办通知"); m.setChannel("站内");
            m.setReadFlag(i >= 6 && i % 2 == 0 ? 1 : 0); m.setCreateTime(LocalDateTime.now().minusHours(i * 3));
            messageMapper.insert(m);
        }
        String[][] schedules = {
                {"月度安全生产例会", "会议", "09:00", "10:30", "张安全", "未完成", "C区办公楼 301 会议室"},
                {"危化品库区专项检查", "检查", "14:00", "16:00", "李环安", "未完成", "B区危化品仓库"},
                {"新员工安全培训", "培训", "2026-12-30 10:00", "2026-12-30 12:00", "王建国", "未完成", "培训室"},
                {"特种作业证复审考试", "考试", "2026-12-31 09:00", "2026-12-31 11:00", "周志强", "未完成", "线上考试"},
                {"应急疏散演练", "其他", "2027-01-05 15:00", "2027-01-05 16:30", "刘慧", "未完成", "厂区广场"}
        };
        for (String[] s : schedules) {
            SysSchedule e = new SysSchedule();
            e.setTenantId(1L); e.setTitle(s[0]); e.setCategory(s[1]); e.setStartAt(s[2]); e.setEndAt(s[3]);
            e.setOwner(s[4]); e.setStatus(s[5]); e.setRemark(s[6]);
            scheduleMapper.insert(e);
        }
        String[][] audits = {
                {"admin", "张安全", "hazard", "批量审核", "YH-20261228-0002", "待审核", "审核通过"},
                {"ehs", "李环安", "permit", "审批通过", "ZY-20261228-0003", "待审批", "待作业"},
                {"admin", "张安全", "org-member", "批量变更分组", "王建国", "未分组成员", "生产运营中心"},
                {"ehs", "李环安", "certificate", "批量年审", "ZS-20261201-0005", "年审预警", "生效中"}
        };
        for (String[] a : audits) {
            SysAuditLog l = new SysAuditLog();
            l.setTenantId(1L); l.setOperatorName(a[1]); l.setModule(a[2]); l.setAction(a[3]);
            l.setTarget(a[4]); l.setBeforeJson(a[5]); l.setAfterJson(a[6]); l.setEntry("企业后台");
            l.setCreateTime(LocalDateTime.now().minusHours(RND.nextInt(72)));
            auditMapper.insert(l);
        }
        String[][] jobs = {
                {"隐患中心_台账_20261229.xlsx", "xlsx", "已生成", "100", "28"},
                {"证书管理_到期清单_20261228.xlsx", "xlsx", "已生成", "100", "16"},
                {"作业票_台账_20261227.pdf", "pdf", "已生成", "100", "18"},
                {"培训统计_明细_20261229.xlsx", "xlsx", "生成中", "45", "20"}
        };
        for (String[] j : jobs) {
            SysExportJob e = new SysExportJob();
            e.setTenantId(1L); e.setModule("hazard"); e.setFileName(j[0]); e.setFormat(j[1]);
            e.setStatus(j[2]); e.setProgress(Integer.parseInt(j[3])); e.setRowCount(Integer.parseInt(j[4]));
            e.setCreatedBy("张安全"); e.setCreateTime(LocalDateTime.now().minusHours(RND.nextInt(48)));
            e.setExpireTime(LocalDateTime.now().plusDays(7));
            if ("已生成".equals(j[2])) e.setFinishTime(e.getCreateTime().plusMinutes(1));
            exportJobMapper.insert(e);
        }
    }
}
