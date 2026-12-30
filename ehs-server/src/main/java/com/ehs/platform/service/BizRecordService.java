package com.ehs.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ehs.platform.common.BizException;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.controller.SystemController;
import com.ehs.platform.entity.*;
import com.ehs.platform.mapper.*;
import com.ehs.platform.meta.ModuleCatalog;
import com.ehs.platform.meta.ModuleDef;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BizRecordService {
    /** 仅这些角色拥有审批/驳回决策权；成员、管理层只读看板、外部审核均无审批权 */
    private static final Set<String> APPROVER_ROLES = Set.of("admin", "sub_admin", "ehs");
    /** 属于审批决策的目标状态（成员可提交整改/签署/领用，但不可做这些决策） */
    private static final Set<String> APPROVAL_DECISIONS = Set.of(
            "审核通过", "已通过", "已关闭", "已完成", "不通过", "无需整改", "已终止", "已取消", "已失效", "已拉黑");
    /** 仅管理员/审批角色可维护的组织与管理类模块 */
    private static final Set<String> MANAGER_ONLY_MODULES = Set.of(
            "org-admin", "org-invite", "org-group", "org-member", "points", "law-library");
    /** 只读角色：管理层看板只读、外部审核只读，均不可新增 */
    private static final Set<String> READONLY_ROLE_BLOCK_CREATE = Set.of("manager", "auditor");
    /** 普通成员可发起/维护的业务模块（白名单，其余管理类模块一律禁止写入） */
    private static final Set<String> WORKER_WRITABLE_MODULES = Set.of(
            "hazard", "permit", "supplies", "equipment", "equipment-record", "responsibility", "visitor",
            "check-plan", "training-online", "training-offline", "training-plan", "exam", "exam-plan");
    /** 普通员工不可直接写入的“已决策/已生效”状态 */
    private static final Set<String> PRIVILEGED_STATUSES = Set.of(
            "审核通过", "已通过", "已关闭", "已完成", "已归档", "生效中", "已发布", "正常运行");
    /** 审批通过 / 办结类终态：普通员工不可再回退或修改 */
    private static final Set<String> FINAL_STATUSES = Set.of(
            "审核通过", "已通过", "已关闭", "已完成", "不通过", "无需整改", "已终止", "已取消", "已失效", "已拉黑", "已归档");
    /** 仅管理员可触发的管理性流转目标（分派、下发作业、下发签署等） */
    private static final Set<String> MANAGER_ONLY_TARGETS = Set.of(
            "待分配", "待整改", "待作业", "待签署", "待签名", "待发布", "待关闭");

    private final BizRecordMapper recordMapper;
    private final RecordEventMapper eventMapper;
    private final SysAuditLogMapper auditMapper;
    private final SysTodoMapper todoMapper;
    private final SysMessageMapper messageMapper;
    private final SysExportJobMapper exportJobMapper;
    private final SysTenantMapper tenantMapper;
    private final SysUserMapper userMapper;
    private final ModuleCatalog catalog;
    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Map<String, String> CODE_PREFIX = Map.ofEntries(
            Map.entry("hazard", "YH"), Map.entry("permit", "ZY"), Map.entry("risk", "FX"),
            Map.entry("check-plan", "JH"), Map.entry("equipment", "SB"), Map.entry("certificate", "ZS"),
            Map.entry("training-online", "PX"), Map.entry("exam", "KS"), Map.entry("visitor", "FK"),
            Map.entry("contractor", "CBS"), Map.entry("supplies", "YP"), Map.entry("employee-file", "DA"),
            Map.entry("env-waste", "WF"), Map.entry("emg-accident", "SG")
    );

    public ModuleDef requireModule(String module) {
        ModuleDef def = catalog.get(module);
        if (def == null) throw new BizException(404, "业务模块不存在：" + module);
        return def;
    }

    private Map<String, Object> payload(BizRecord r) {
        if (r.getPayloadJson() == null || r.getPayloadJson().isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(r.getPayloadJson(), new TypeReference<>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    public Map<String, Object> toVO(BizRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("tenantId", r.getTenantId());
        m.put("module", r.getModule());
        m.put("code", r.getCode());
        m.put("title", r.getTitle());
        m.put("status", r.getStatus());
        m.put("level", r.getLevel());
        m.put("groupId", r.getGroupId());
        m.put("groupName", r.getGroupName());
        m.put("owner", r.getOwner());
        m.put("ownerId", r.getOwnerId());
        m.put("area", r.getArea());
        m.put("location", r.getLocation());
        m.put("source", r.getSource());
        m.put("tags", r.getTags());
        m.put("dueDate", r.getDueDate());
        m.put("completedAt", r.getCompletedAt());
        m.put("overdue", r.getOverdue() != null && r.getOverdue() == 1);
        m.put("createdBy", r.getCreatedBy());
        m.put("createdByName", r.getCreatedByName());
        m.put("createTime", r.getCreateTime() == null ? null : r.getCreateTime().format(DF));
        m.put("updateTime", r.getUpdateTime() == null ? null : r.getUpdateTime().format(DF));
        m.putAll(payload(r));
        return m;
    }

    private LambdaQueryWrapper<BizRecord> buildQuery(Map<String, String> params, String module) {
        TenantContext.Context ctx = TenantContext.get();
        LambdaQueryWrapper<BizRecord> q = new LambdaQueryWrapper<BizRecord>()
                .eq(BizRecord::getTenantId, ctx.getTenantId())
                .eq(module != null, BizRecord::getModule, module);
        String keyword = params.get("keyword");
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(BizRecord::getTitle, keyword).or().like(BizRecord::getCode, keyword)
                    .or().like(BizRecord::getOwner, keyword).or().like(BizRecord::getGroupName, keyword)
                    .or().like(BizRecord::getPayloadJson, keyword));
        }
        q.eq(params.get("status") != null && !params.get("status").isBlank(), BizRecord::getStatus, params.get("status"));
        q.eq(params.get("level") != null && !params.get("level").isBlank(), BizRecord::getLevel, params.get("level"));
        q.eq(params.get("groupId") != null && !params.get("groupId").isBlank(), BizRecord::getGroupId, params.get("groupId"));
        q.eq(params.get("source") != null && !params.get("source").isBlank(), BizRecord::getSource, params.get("source"));
        q.eq("1".equals(params.get("overdue")), BizRecord::getOverdue, 1);
        // 数据权限：成员仅能查看本人创建或被指派的记录；外部审核仅做只读证据
        if ("worker".equals(ctx.getRoleCode())) {
            String uid = String.valueOf(ctx.getUserId());
            String name = ctx.getDisplayName();
            String rectifierPattern = "%\"rectifier\":\"" + (name == null ? "" : name) + "\"%";
            q.and(w -> w.eq(BizRecord::getCreatedBy, uid).or().eq(BizRecord::getOwner, name)
                    .or().like(BizRecord::getPayloadJson, rectifierPattern));
            if ("1".equals(params.get("mine")) || "1".equals(params.get("todo"))) {
                q.and(w -> w.eq(BizRecord::getOwner, name));
            }
        }
        // 时间范围：range=3m 近三个月
        if ("3m".equals(params.get("range"))) {
            q.ge(BizRecord::getCreateTime, LocalDateTime.now().minusMonths(3));
        }
        if ("sub_admin".equals(ctx.getRoleCode()) || "dept_head".equals(ctx.getRoleCode())) {
            SysUser u = userMapper.selectById(ctx.getUserId());
            if (u != null && u.getGroupId() != null) q.eq(BizRecord::getGroupId, u.getGroupId());
        }
        return q;
    }

    private boolean isApprover(String role) {
        return APPROVER_ROLES.contains(role);
    }

    private void ensureModuleWritable(String module) {
        String role = TenantContext.get().getRoleCode();
        if (isApprover(role)) return;
        if (MANAGER_ONLY_MODULES.contains(module) || !WORKER_WRITABLE_MODULES.contains(module)) {
            throw new BizException(403, "无权限维护该管理模块：" + module);
        }
    }

    /** 成员 / 只读角色仅可访问本人创建或被指派的记录 */
    private void ensureVisible(BizRecord r) {
        TenantContext.Context ctx = TenantContext.get();
        if ("worker".equals(ctx.getRoleCode())) {
            String name = ctx.getDisplayName();
            boolean own = String.valueOf(ctx.getUserId()).equals(r.getCreatedBy())
                    || (name != null && (name.equals(r.getOwner()) || name.equals(str(payload(r).get("rectifier")))));
            if (!own) throw new BizException(403, "无权查看他人业务记录");
        }
    }

    private boolean isOwnCreated(BizRecord r) {
        return String.valueOf(TenantContext.get().getUserId()).equals(r.getCreatedBy());
    }

    public Map<String, Object> list(String module, Map<String, String> params) {
        requireModule(module);
        int page = parseInt(params.get("page"), 1);
        int size = Math.min(parseInt(params.get("size"), 10), 200);
        LambdaQueryWrapper<BizRecord> q = buildQuery(params, module);
        // 显式分页：兼容 H2 MySQL 兼容模式与 MySQL 8，避免依赖分页插件自动识别方言
        long total = recordMapper.selectCount(q);
        List<BizRecord> pageRows = recordMapper.selectList(q.orderByDesc(BizRecord::getCreateTime)
                .orderByDesc(BizRecord::getId).last("LIMIT " + size + " OFFSET " + (page - 1) * size));
        List<Map<String, Object>> rows = pageRows.stream().map(this::toVO).collect(Collectors.toList());
        // 状态 Tab 计数（忽略 status 条件）
        Map<String, String> countParams = new LinkedHashMap<>(params);
        countParams.remove("status");
        List<BizRecord> allForCount = recordMapper.selectList(buildQuery(countParams, module));
        Map<String, Long> counts = allForCount.stream().collect(Collectors.groupingBy(
                r -> r.getStatus() == null ? "未知" : r.getStatus(), Collectors.counting()));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("rows", rows);
        res.put("total", total);
        res.put("page", page);
        res.put("size", size);
        res.put("counts", counts);
        return res;
    }

    public Map<String, Object> detail(Long id) {
        BizRecord r = recordMapper.selectById(id);
        if (r == null || !Objects.equals(r.getTenantId(), TenantContext.tenantId())) {
            throw new BizException(404, "记录不存在");
        }
        ensureVisible(r);
        Map<String, Object> vo = toVO(r);
        List<RecordEvent> events = eventMapper.selectList(new LambdaQueryWrapper<RecordEvent>()
                .eq(RecordEvent::getRecordId, id).orderByAsc(RecordEvent::getCreateTime).orderByAsc(RecordEvent::getId));
        vo.put("timeline", events);
        return vo;
    }

    @Transactional
    public Map<String, Object> create(String module, Map<String, Object> body) {
        ModuleDef def = requireModule(module);
        TenantContext.Context ctx = TenantContext.get();
        if (!isApprover(ctx.getRoleCode()) && READONLY_ROLE_BLOCK_CREATE.contains(ctx.getRoleCode())) {
            throw new BizException(403, "当前角色为只读查看，无权限新增业务记录");
        }
        ensureModuleWritable(module);
        for (Map<String, Object> f : def.getFormFields()) {
            if (Boolean.TRUE.equals(f.get("required"))) {
                Object v = body.get(f.get("key"));
                if (v == null || String.valueOf(v).isBlank()) {
                    throw new BizException("「" + f.get("label") + "」为必填项");
                }
            }
        }
        String title = String.valueOf(body.getOrDefault("title", ""));
        if (title.isBlank()) throw new BizException("名称 / 描述不能为空");
        BizRecord r = new BizRecord();
        r.setTenantId(ctx.getTenantId());
        r.setModule(module);
        r.setCode(genCode(module));
        r.setTitle(title);
        String initStatus = String.valueOf(body.getOrDefault("status", def.getStatusTabs().get(0)));
        // 非审批角色不能通过创建接口直接写入“已通过/已完成”等决策状态
        if (!isApprover(ctx.getRoleCode()) && PRIVILEGED_STATUSES.contains(initStatus)) {
            initStatus = def.getStatusTabs().get(0);
        }
        r.setStatus(initStatus);
        // 隐患创建前提：待分配阶段必须已有整改前照片，便于后续分配整改与对照验收
        if ("hazard".equals(module) && "待分配".equals(initStatus) && !hasText(body.get("rectifyBefore"))) {
            throw new BizException("创建待分配隐患必须上传整改前照片");
        }
        r.setLevel(str(body.get("level")));
        r.setGroupName(str(body.get("groupName")));
        r.setOwner(str(body.get("owner")));
        r.setArea(str(body.get("area")));
        r.setLocation(str(body.get("location")));
        r.setSource(str(body.get("source")));
        r.setTags(str(body.get("tags")));
        r.setDueDate(str(body.get("dueDate")));
        r.setOverdue(0);
        r.setCreatedBy(String.valueOf(ctx.getUserId()));
        r.setCreatedByName(ctx.getDisplayName());
        r.setCreateTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());

        Set<String> standard = Set.of("id", "tenantId", "module", "code", "title", "status", "level", "groupId",
                "groupName", "owner", "ownerId", "area", "location", "source", "tags", "dueDate", "completedAt",
                "overdue", "createdBy", "createdByName", "createTime", "updateTime", "deleted");
        Map<String, Object> extra = new LinkedHashMap<>();
        body.forEach((k, v) -> { if (!standard.contains(k) && v != null) extra.put(k, v); });
        try { r.setPayloadJson(objectMapper.writeValueAsString(extra)); } catch (IOException ignored) {}
        recordMapper.insert(r);

        addEvent(r, "创建", null, r.getStatus(), ctx.getDisplayName(), "新建业务记录", null);
        audit(ctx, module, "新建", r.getCode(), null, title);
        if (isPendingAction(r.getStatus())) {
            createTodoForRecord(r);
            if (isApprovalPending(r.getStatus())) notifyApprovalPending(r, r.getStatus(), def);
        }
        return detail(r.getId());
    }

    @Transactional
    public Map<String, Object> update(Long id, Map<String, Object> body) {
        BizRecord r = owned(id);
        TenantContext.Context ctx = TenantContext.get();
        ensureModuleWritable(r.getModule());
        if (!isApprover(ctx.getRoleCode())) {
            throw new BizException(403, "无编辑权限：仅管理员 / EHS 管理员可编辑业务记录");
        }
        String before = r.getTitle() + " / " + r.getStatus();
        if (body.containsKey("title")) r.setTitle(String.valueOf(body.get("title")));
        // 状态变更必须走流转接口（审批角色受四眼原则约束），编辑接口不允许直接改状态
        if (body.containsKey("status") && isApprover(ctx.getRoleCode())) r.setStatus(String.valueOf(body.get("status")));
        if (body.containsKey("level")) r.setLevel(str(body.get("level")));
        if (body.containsKey("groupName")) r.setGroupName(str(body.get("groupName")));
        if (body.containsKey("owner")) r.setOwner(str(body.get("owner")));
        if (body.containsKey("area")) r.setArea(str(body.get("area")));
        if (body.containsKey("location")) r.setLocation(str(body.get("location")));
        if (body.containsKey("source")) r.setSource(str(body.get("source")));
        if (body.containsKey("tags")) r.setTags(str(body.get("tags")));
        if (body.containsKey("dueDate")) r.setDueDate(str(body.get("dueDate")));
        Set<String> standard = Set.of("id", "tenantId", "module", "code", "title", "status", "level", "groupId",
                "groupName", "owner", "ownerId", "area", "location", "source", "tags", "dueDate", "completedAt",
                "overdue", "createdBy", "createdByName", "createTime", "updateTime", "deleted");
        Map<String, Object> extra = payload(r);
        body.forEach((k, v) -> { if (!standard.contains(k)) extra.put(k, v); });
        try { r.setPayloadJson(objectMapper.writeValueAsString(extra)); } catch (IOException ignored) {}
        r.setUpdateTime(LocalDateTime.now());
        recordMapper.updateById(r);
        addEvent(r, "编辑", null, r.getStatus(), ctx.getDisplayName(), "更新业务信息", null);
        audit(ctx, r.getModule(), "编辑", r.getCode(), before, r.getTitle() + " / " + r.getStatus());
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        BizRecord r = owned(id);
        TenantContext.Context ctx = TenantContext.get();
        ensureModuleWritable(r.getModule());
        if (!isApprover(ctx.getRoleCode())) {
            throw new BizException(403, "无删除权限：仅管理员 / EHS 管理员可删除业务记录");
        }
        if ("已关闭".equals(r.getStatus()) || "审核通过".equals(r.getStatus()) || "已归档".equals(r.getStatus())) {
            throw new BizException("已归档 / 审核通过的记录不可删除，请走重开审批流程");
        }
        recordMapper.deleteById(id);
        audit(ctx, r.getModule(), "删除", r.getCode(), r.getTitle(), null);
    }

    @Transactional
    public Map<String, Object> batch(Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Number> ids = (List<Number>) body.getOrDefault("ids", List.of());
        String action = String.valueOf(body.getOrDefault("action", ""));
        if (ids.isEmpty()) throw new BizException("请先勾选需要操作的记录");
        TenantContext.Context ctx = TenantContext.get();
        if (!isApprover(ctx.getRoleCode())) {
            throw new BizException(403, "无权限执行批量操作（审批 / 指派 / 催办仅管理员可用）");
        }
        int ok = 0;
        for (Number n : ids) {
            BizRecord r = owned(n.longValue());
            switch (action) {
                case "delete" -> {
                    if ("审核通过".equals(r.getStatus()) || "已关闭".equals(r.getStatus())) continue;
                    recordMapper.deleteById(r.getId());
                    audit(ctx, r.getModule(), "批量删除", r.getCode(), r.getTitle(), null);
                }
                case "assign" -> {
                    String owner = str(body.get("owner"));
                    if (owner.isBlank()) throw new BizException("请填写指定整改人 / 负责人");
                    String before = r.getOwner();
                    r.setOwner(owner);
                    r.setUpdateTime(LocalDateTime.now());
                    recordMapper.updateById(r);
                    addEvent(r, "指派", r.getStatus(), r.getStatus(), ctx.getDisplayName(), "指派给 " + owner, null);
                    audit(ctx, r.getModule(), "批量指派", r.getCode(), before, owner);
                    sendMessage(r, "指派通知", "您被指派处理：" + r.getTitle());
                }
                case "audit" -> {
                    String to = str(body.get("status"));
                    if (to.isBlank()) to = "审核通过".equals(r.getStatus()) ? "待整改" : "审核通过";
                    transitionInternal(r, to, str(body.getOrDefault("comment", "批量审核")), true);
                }
                case "remind" -> {
                    sendMessage(r, "催办提醒", "请及时处理：" + r.getTitle());
                    addEvent(r, "催办", r.getStatus(), r.getStatus(), ctx.getDisplayName(), "一键提醒", null);
                }
                case "changeGroup" -> {
                    String group = str(body.get("groupName"));
                    if (group.isBlank()) throw new BizException("请选择目标分组");
                    r.setGroupName(group);
                    recordMapper.updateById(r);
                    addEvent(r, "变更分组", null, r.getStatus(), ctx.getDisplayName(), "变更至 " + group, null);
                }
                case "annualReview" -> {
                    String valid = str(body.get("dueDate"));
                    r.setDueDate(valid != null && !valid.isBlank() ? valid : LocalDate.now().plusYears(1).toString());
                    r.setStatus("生效中");
                    r.setUpdateTime(LocalDateTime.now());
                    recordMapper.updateById(r);
                    addEvent(r, "批量年审", null, "生效中", ctx.getDisplayName(), "年审通过", null);
                }
                default -> throw new BizException("不支持的批量操作：" + action);
            }
            ok++;
        }
        return Map.of("affected", ok, "action", action);
    }

    @Transactional
    public Map<String, Object> transition(Long id, Map<String, Object> body) {
        BizRecord r = owned(id);
        String to = String.valueOf(body.getOrDefault("toStatus", ""));
        String comment = String.valueOf(body.getOrDefault("comment", ""));
        return transitionInternal(r, to, comment, true, body);
    }

    /** 指定整改人提交整改：填写整改描述与整改后照片，提交后自动进入待审核 */
    @Transactional
    public Map<String, Object> rectify(Long id, Map<String, Object> body) {
        BizRecord r = owned(id);
        TenantContext.Context ctx = TenantContext.get();
        if (!"hazard".equals(r.getModule())) throw new BizException("仅隐患记录支持提交整改");
        if (!"待整改".equals(r.getStatus())) throw new BizException("当前状态不可提交整改（仅待整改状态可提交）");
        Map<String, Object> p = payload(r);
        String rectifier = firstNonBlank(p.get("rectifier"), r.getOwner());
        String name = ctx.getDisplayName();
        boolean isRectifier = name != null && !name.isBlank()
                && (name.equals(rectifier) || name.equals(r.getOwner()));
        if (!isApprover(ctx.getRoleCode()) && !isRectifier) {
            throw new BizException(403, "仅指定整改人可提交整改");
        }
        if (!hasText(body.get("rectifyDesc"))) throw new BizException("请填写整改描述");
        if (!hasText(body.get("rectifyAfter"))) throw new BizException("请上传整改后照片");
        Map<String, Object> merged = new LinkedHashMap<>(body);
        merged.put("toStatus", "待审核");
        merged.put("comment", hasText(body.get("comment")) ? String.valueOf(body.get("comment")) : "已完成整改并提交审核");
        if (hasText(body.get("rectifier"))) merged.put("rectifier", String.valueOf(body.get("rectifier")).trim());
        return transitionInternal(r, "待审核", String.valueOf(merged.get("comment")), true, merged);
    }

    private Map<String, Object> transitionInternal(BizRecord r, String to, String comment, boolean checkFourEyes) {
        return transitionInternal(r, to, comment, checkFourEyes, Map.of());
    }

    private Map<String, Object> transitionInternal(BizRecord r, String to, String comment, boolean checkFourEyes,
                                                   Map<String, Object> body) {
        ModuleDef def = requireModule(r.getModule());
        List<String> allowed = def.getTransitions().get(r.getStatus());
        if (allowed != null && !allowed.contains(to)) {
            // 允许在状态枚举内强制流转（例如驳回/终止），但留痕
            if (!def.getStatusTabs().contains(to)) throw new BizException("非法目标状态：" + to);
        } else if (allowed == null && !def.getStatusTabs().contains(to)) {
            throw new BizException("非法目标状态：" + to);
        }
        TenantContext.Context ctx = TenantContext.get();
        // 角色权限分离：审批决策仅允许管理员 / 子管理员 / EHS 管理员
        if (checkFourEyes && APPROVAL_DECISIONS.contains(to) && !APPROVER_ROLES.contains(ctx.getRoleCode())) {
            throw new BizException(403, "无审批权限：仅管理员 / EHS 管理员可执行审批，员工视角仅可上报与整改");
        }
        // 非审批角色：只读角色不可流转；已办结记录不可回退；不可执行分派等管理性流转
        if (checkFourEyes && !APPROVER_ROLES.contains(ctx.getRoleCode())) {
            if (READONLY_ROLE_BLOCK_CREATE.contains(ctx.getRoleCode())) {
                throw new BizException(403, "当前角色为只读查看，无权流转业务记录");
            }
            if (FINAL_STATUSES.contains(r.getStatus())) {
                throw new BizException(403, "该记录已审批通过或办结，普通员工不可再流转");
            }
            if (PRIVILEGED_STATUSES.contains(to) || MANAGER_ONLY_TARGETS.contains(to)) {
                throw new BizException(403, "无权限执行该流转操作：普通员工仅可提交整改 / 验收 / 签署");
            }
        }
        // 四眼原则：申请人 ≠ 审批人，整改人 ≠ 审核人
        if (checkFourEyes && ("审核通过".equals(to) || "已关闭".equals(to) || "已完成".equals(to))) {
            Map<String, Object> p = payload(r);
            String rectifier = str(p.get("rectifier"));
            if (rectifier != null && !rectifier.isBlank() && rectifier.equals(ctx.getDisplayName())
                    && r.getCreatedByName() != null && r.getCreatedByName().equals(ctx.getDisplayName())) {
                throw new BizException("违反四眼原则：申请人/整改人不可审核本人记录");
            }
        }
        // 流转时可携带补充材料（整改描述 / 整改后照片 / 整改人 / 处理人等），先合并再进行前提条件校验
        Map<String, Object> payload = payload(r);
        applyTransitionExtras(r, payload, body);
        validateTransitionPrerequisites(def, r, to, comment, payload);
        try { r.setPayloadJson(objectMapper.writeValueAsString(payload)); } catch (IOException ignored) { }
        if ("审核通过".equals(to) || "已关闭".equals(to) || "已完成".equals(to) || "无需整改".equals(to)) {
            r.setCompletedAt(LocalDateTime.now().format(DF));
        }
        String from = r.getStatus();
        r.setStatus(to);
        r.setUpdateTime(LocalDateTime.now());
        recordMapper.updateById(r);
        addEvent(r, "状态流转", from, to, ctx.getDisplayName(), comment.isBlank() ? from + " → " + to : comment, null);
        audit(ctx, r.getModule(), "状态流转", r.getCode(), from, to);
        // 完成该记录对应待办
        todoMapper.delete(new LambdaQueryWrapper<SysTodo>()
                .eq(SysTodo::getRecordId, r.getId()).eq(SysTodo::getStatus, "待处理"));
        if (isPendingAction(to)) {
            createTodoForRecord(r);
            if (isApprovalPending(to)) notifyApprovalPending(r, to, def);
        }
        return detail(r.getId());
    }

    private boolean isPendingAction(String status) {
        return List.of("待审批", "待整改", "待审核", "待签署", "待处置", "待签收", "待签名", "待核实").contains(status);
    }

    private void createTodoForRecord(BizRecord r) {
        SysTodo todo = new SysTodo();
        todo.setTenantId(r.getTenantId());
        todo.setTitle(r.getCode() + " · " + r.getTitle());
        todo.setModule(r.getModule());
        todo.setRecordId(r.getId());
        todo.setType(r.getStatus());
        todo.setAssigneeName(r.getOwner());
        todo.setStatus("待处理");
        todo.setPriority("重大".equals(r.getLevel()) ? "紧急" : "普通");
        todo.setDueDate(r.getDueDate());
        todo.setCreateTime(LocalDateTime.now());
        todoMapper.insert(todo);
    }

    private void addEvent(BizRecord r, String action, String from, String to, String operator, String comment, String extra) {
        RecordEvent e = new RecordEvent();
        e.setTenantId(r.getTenantId());
        e.setRecordId(r.getId());
        e.setModule(r.getModule());
        e.setAction(action);
        e.setFromStatus(from);
        e.setToStatus(to);
        e.setOperatorName(operator);
        e.setComment(comment);
        e.setExtraJson(extra);
        e.setCreateTime(LocalDateTime.now());
        eventMapper.insert(e);
    }

    private void sendMessage(BizRecord r, String title, String content) {
        sendMessage(r, title, content, null);
    }

    /** userId: null=全员广播；0=仅管理层/审批角色；其它=指定用户 */
    private void sendMessage(BizRecord r, String title, String content, Long userId) {
        SysMessage m = new SysMessage();
        m.setTenantId(r.getTenantId());
        m.setUserId(userId);
        m.setTitle(title);
        m.setContent(content);
        m.setType("站内消息");
        m.setChannel("站内");
        m.setLink("/" + r.getModule() + "/" + r.getId());
        m.setReadFlag(0);
        m.setCreateTime(LocalDateTime.now());
        messageMapper.insert(m);
    }

    /** 待审批/待审核等审批类消息仅推送给管理层与审批角色 */
    private void notifyApprovalPending(BizRecord r, String status, ModuleDef def) {
        sendMessage(r, status + "：" + def.getName(),
                r.getCode() + " " + r.getTitle() + " 待您审批", SystemController.MANAGER_TARGET);
    }

    private boolean isApprovalPending(String status) {
        return List.of("待审批", "待审核", "待处置", "待核实").contains(status);
    }

    private void audit(TenantContext.Context ctx, String module, String action, String target, String before, String after) {
        SysAuditLog log = new SysAuditLog();
        log.setTenantId(ctx.getTenantId());
        log.setOperatorId(ctx.getUserId());
        log.setOperatorName(ctx.getDisplayName());
        log.setModule(module);
        log.setAction(action);
        log.setTarget(target);
        log.setBeforeJson(before);
        log.setAfterJson(after);
        log.setEntry("企业后台");
        log.setIp("127.0.0.1");
        log.setCreateTime(LocalDateTime.now());
        auditMapper.insert(log);
    }

    public BizRecord owned(Long id) {
        BizRecord r = recordMapper.selectById(id);
        if (r == null || !Objects.equals(r.getTenantId(), TenantContext.tenantId())) {
            throw new BizException(404, "记录不存在或无权访问");
        }
        ensureVisible(r);
        return r;
    }

    private String genCode(String module) {
        String prefix = CODE_PREFIX.getOrDefault(module, "EH");
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long count = recordMapper.selectCount(new LambdaQueryWrapper<BizRecord>()
                .eq(BizRecord::getModule, module).likeRight(BizRecord::getCode, prefix + "-" + day));
        return prefix + "-" + day + "-" + String.format("%04d", count + 1);
    }

    private int parseInt(String s, int def) {
        try { return s == null ? def : Integer.parseInt(s); } catch (Exception e) { return def; }
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }

    private boolean hasText(Object o) { return o != null && !String.valueOf(o).trim().isEmpty(); }

    private String firstNonBlank(Object a, Object b) {
        if (hasText(a)) return String.valueOf(a).trim();
        if (hasText(b)) return String.valueOf(b).trim();
        return "";
    }

    /** 流转时可一并提交的补充材料字段 */
    private static final Set<String> TRANSITION_EXTRA_KEYS = Set.of(
            "rectifier", "rectifyDesc", "rectifyBefore", "rectifyAfter", "signature",
            "approver", "monitor", "gasCheck", "workerCert", "safetyMeasures",
            "signer", "signTime", "handler", "equipName", "recordType", "owner");

    private void applyTransitionExtras(BizRecord r, Map<String, Object> payload, Map<String, Object> body) {
        if (body == null) return;
        for (String key : TRANSITION_EXTRA_KEYS) {
            Object v = body.get(key);
            if (!hasText(v)) continue;
            payload.put(key, String.valueOf(v).trim());
            if ("owner".equals(key)) r.setOwner(String.valueOf(v).trim());
        }
    }

    /** 各模块状态流转前置条件校验：材料不全时阻止流转并给出明确提示 */
    private void validateTransitionPrerequisites(ModuleDef def, BizRecord r, String to, String comment, Map<String, Object> p) {
        String module = def.getCode();
        String from = r.getStatus();
        // 通用规则：驳回 / 终止 / 取消 / 拒绝类流转必须填写原因
        if (List.of("不通过", "已拒绝", "已终止", "已取消", "已作废", "已拉黑").contains(to)
                && (comment == null || comment.isBlank())) {
            throw new BizException("流转至「" + to + "」必须填写原因或意见");
        }
        switch (module) {
            case "hazard" -> {
                if ("待整改".equals(to) && "待分配".equals(from)
                        && firstNonBlank(p.get("rectifier"), r.getOwner()).isEmpty()) {
                    throw new BizException("流转至待整改前必须指定整改责任人");
                }
                if ("待审核".equals(to) && "待整改".equals(from)) {
                    if (firstNonBlank(p.get("rectifier"), r.getOwner()).isEmpty()) {
                        throw new BizException("提交审核前必须指定整改责任人");
                    }
                    if (!hasText(p.get("rectifyDesc"))) {
                        throw new BizException("提交审核前必须填写整改描述");
                    }
                    if (!hasText(p.get("rectifyAfter"))) {
                        throw new BizException("提交审核前必须上传整改后照片");
                    }
                }
                if ("待整改".equals(to) && !"待分配".equals(from) && (comment == null || comment.isBlank())) {
                    throw new BizException("驳回 / 退回整改必须填写意见");
                }
            }
            case "permit" -> {
                if ("待作业".equals(to) && "待审批".equals(from)) {
                    if (!hasText(p.get("approver"))) throw new BizException("审批通过前必须指定审批人");
                    if (!hasText(p.get("monitor"))) throw new BizException("进入待作业前必须指定监护人");
                    if (!"已校验".equals(str(p.get("workerCert")))) {
                        throw new BizException("作业人员证书未校验通过，不可进入待作业");
                    }
                    String type = str(p.get("permitType"));
                    String gas = str(p.get("gasCheck"));
                    if (List.of("动火作业", "受限空间", "盲板抽堵").contains(type)
                            && (!hasText(gas) || gas.contains("待检测"))) {
                        throw new BizException("涉气作业票须完成气体分析（30min 内）后方可进入待作业");
                    }
                    if (!hasText(p.get("safetyMeasures"))) {
                        throw new BizException("进入待作业前必须填写安全措施");
                    }
                }
            }
            case "equipment-record" -> {
                if ("派工中".equals(to) && !hasText(p.get("handler"))) {
                    throw new BizException("派工前必须指定处理人");
                }
                if ("已验收".equals(to) && (comment == null || comment.isBlank())) {
                    throw new BizException("设备工单验收前必须填写验收说明");
                }
            }
            case "responsibility" -> {
                if (List.of("签署中", "已完成").contains(to)) {
                    if (!hasText(p.get("signer"))) throw new BizException("签署前必须指定签署人");
                    if ("已完成".equals(to) && !hasText(p.get("signTime"))) {
                        p.put("signTime", LocalDate.now().toString());
                    }
                }
            }
            default -> { }
        }
    }

    /** 异步导出：生成任务记录 → 后台生成带水印的 CSV/Excel 兼容文件 → 站内通知 */
    public SysExportJob export(Map<String, Object> body) {
        String module = String.valueOf(body.getOrDefault("module", "hazard"));
        ModuleDef def = requireModule(module);
        TenantContext.Context ctx = TenantContext.get();
        if (!isApprover(ctx.getRoleCode())) throw new BizException(403, "仅管理员可导出业务台账");
        String format = String.valueOf(body.getOrDefault("format", "xlsx"));
        String fileName = def.getName() + "_台账_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "." + format;
        SysExportJob job = new SysExportJob();
        job.setTenantId(ctx.getTenantId());
        job.setModule(module);
        job.setFileName(fileName);
        job.setFormat(format);
        job.setStatus("生成中");
        job.setProgress(10);
        job.setParams(String.valueOf(body));
        job.setCreatedBy(ctx.getDisplayName());
        job.setCreateTime(LocalDateTime.now());
        job.setExpireTime(LocalDateTime.now().plusDays(7));
        exportJobMapper.insert(job);

        Map<String, String> filters = new LinkedHashMap<>();
        if (body.get("keyword") != null) filters.put("keyword", String.valueOf(body.get("keyword")));
        if (body.get("status") != null) filters.put("status", String.valueOf(body.get("status")));
        List<BizRecord> rows = recordMapper.selectList(buildQuery(filters, module));
        String content = buildCsv(def, rows, ctx.getDisplayName());
        Long jobId = job.getId();
        Long tenantId = ctx.getTenantId();

        CompletableFuture.runAsync(() -> {
            try {
                TimeUnit.MILLISECONDS.sleep(500);
                Path dir = Paths.get(System.getProperty("user.dir"), "data", "exports");
                Files.createDirectories(dir);
                Path file = dir.resolve(jobId + ".csv");
                Files.writeString(file, content, StandardCharsets.UTF_8);
                SysExportJob done = exportJobMapper.selectById(jobId);
                done.setStatus("已生成");
                done.setProgress(100);
                done.setRowCount(rows.size());
                done.setFileUrl("/api/export-jobs/" + jobId + "/download");
                done.setFinishTime(LocalDateTime.now());
                exportJobMapper.updateById(done);
                SysMessage msg = new SysMessage();
                msg.setTenantId(tenantId);
                msg.setTitle("导出完成");
                msg.setContent("「" + fileName + "」已生成，共 " + rows.size() + " 条，7 天后自动清理");
                msg.setLink("/order/export-history");
                msg.setReadFlag(0);
                msg.setCreateTime(LocalDateTime.now());
                messageMapper.insert(msg);
            } catch (Exception e) {
                log.error("Export failed: {}", jobId, e);
                SysExportJob failed = exportJobMapper.selectById(jobId);
                failed.setStatus("生成失败");
                exportJobMapper.updateById(failed);
            }
        });
        return exportJobMapper.selectById(jobId);
    }

    private String buildCsv(ModuleDef def, List<BizRecord> rows, String operator) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        SysTenant tenant = tenantMapper.selectById(TenantContext.tenantId());
        sb.append("水印：").append(tenant == null ? "EHS平台" : tenant.getName())
                .append(" / 操作人：").append(operator)
                .append(" / 导出时间：").append(LocalDateTime.now().format(DF))
                .append(" / 说明：仅供内部管理使用\n");
        List<String> headers = def.getColumns().stream().map(c -> String.valueOf(c.get("title"))).toList();
        sb.append(String.join(",", headers)).append("\n");
        for (BizRecord r : rows) {
            Map<String, Object> vo = toVO(r);
            List<String> cells = new ArrayList<>();
            for (Map<String, Object> c : def.getColumns()) {
                Object v = vo.get(c.get("key"));
                String s = v == null ? "" : String.valueOf(v).replace(",", "，").replace("\n", " ");
                cells.add("\"" + s.replace("\"", "\"\"") + "\"");
            }
            sb.append(String.join(",", cells)).append("\n");
        }
        return sb.toString();
    }
}
