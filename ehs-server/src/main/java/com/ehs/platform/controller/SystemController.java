package com.ehs.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ehs.platform.common.ApiResponse;
import com.ehs.platform.common.BizException;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.entity.*;
import com.ehs.platform.mapper.*;
import com.ehs.platform.security.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SystemController {
    private final SysOrgGroupMapper groupMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysTodoMapper todoMapper;
    private final SysMessageMapper messageMapper;
    private final SysAuditLogMapper auditMapper;
    private final SysExportJobMapper exportJobMapper;
    private final SysScheduleMapper scheduleMapper;
    private final AuthService authService;

    @GetMapping("/org/tree")
    public ApiResponse<List<Map<String, Object>>> orgTree() {
        List<SysOrgGroup> all = groupMapper.selectList(new LambdaQueryWrapper<SysOrgGroup>()
                .eq(SysOrgGroup::getTenantId, TenantContext.tenantId())
                .orderByAsc(SysOrgGroup::getSortNo));
        Map<Long, List<SysOrgGroup>> byParent = all.stream()
                .collect(Collectors.groupingBy(g -> g.getParentId() == null ? 0L : g.getParentId()));
        List<Map<String, Object>> tree = buildTree(0L, byParent);
        return ApiResponse.ok(tree);
    }

    private List<Map<String, Object>> buildTree(Long parent, Map<Long, List<SysOrgGroup>> byParent) {
        List<Map<String, Object>> res = new ArrayList<>();
        for (SysOrgGroup g : byParent.getOrDefault(parent, List.of())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", g.getId());
            m.put("key", String.valueOf(g.getId()));
            m.put("title", g.getName());
            m.put("name", g.getName());
            m.put("color", g.getColor());
            m.put("leaderName", g.getLeaderName());
            List<Map<String, Object>> children = buildTree(g.getId(), byParent);
            if (!children.isEmpty()) m.put("children", children);
            res.add(m);
        }
        return res;
    }

    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> users() {
        requireManagerRole();
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getTenantId, TenantContext.tenantId()));
        return ApiResponse.ok(users.stream().map(authService::safeUser).collect(Collectors.toList()));
    }

    @GetMapping("/roles")
    public ApiResponse<List<SysRole>> roles() {
        requireManagerRole();
        return ApiResponse.ok(roleMapper.selectList(null));
    }

    @GetMapping("/todos")
    public ApiResponse<List<SysTodo>> todos(@RequestParam(required = false) String status) {
        TenantContext.Context ctx = TenantContext.get();
        LambdaQueryWrapper<SysTodo> q = new LambdaQueryWrapper<SysTodo>()
                .eq(SysTodo::getTenantId, TenantContext.tenantId())
                .eq(status != null && !status.isBlank(), SysTodo::getStatus, status)
                .orderByDesc(SysTodo::getCreateTime);
        // 普通成员仅能看到指派给自己的待办，审批/管理层待办不可见
        if (!MESSAGE_MANAGER_ROLES.contains(ctx.getRoleCode())) {
            q.eq(SysTodo::getAssigneeName, ctx.getDisplayName());
        }
        return ApiResponse.ok(todoMapper.selectList(q));
    }

    @PostMapping("/todos/{id}/handle")
    public ApiResponse<Void> handleTodo(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        SysTodo t = todoMapper.selectById(id);
        if (t == null) throw new BizException(404, "待办不存在");
        TenantContext.Context tctx = TenantContext.get();
        if (!MESSAGE_MANAGER_ROLES.contains(tctx.getRoleCode())
                && !Objects.equals(t.getAssigneeName(), tctx.getDisplayName())) {
            throw new BizException(403, "无权限处理他人待办");
        }
        t.setStatus("已处理");
        todoMapper.updateById(t);
        SysMessage m = new SysMessage();
        m.setTenantId(t.getTenantId());
        m.setTitle("待办处理完成");
        m.setContent(t.getTitle());
        m.setReadFlag(0);
        m.setCreateTime(LocalDateTime.now());
        messageMapper.insert(m);
        return ApiResponse.ok();
    }

    private void requireManagerRole() {
        if (!MESSAGE_MANAGER_ROLES.contains(TenantContext.get().getRoleCode())) {
            throw new BizException(403, "无权限访问管理数据");
        }
    }

    /** 可按角色接收审批类消息的管理层角色 */
    public static final Set<String> MESSAGE_MANAGER_ROLES = Set.of("admin", "sub_admin", "ehs", "manager");
    /** 管理层专属消息的收件标记（写入 sys_message.user_id） */
    public static final Long MANAGER_TARGET = 0L;

    /** 消息可见范围：本人定向消息 + 全租户广播；审批/管理层消息（user_id=0）仅管理层可见 */
    public static LambdaQueryWrapper<SysMessage> visibleMessageQuery() {
        TenantContext.Context ctx = TenantContext.get();
        LambdaQueryWrapper<SysMessage> q = new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getTenantId, ctx.getTenantId());
        if (MESSAGE_MANAGER_ROLES.contains(ctx.getRoleCode())) {
            q.and(w -> w.isNull(SysMessage::getUserId).or().eq(SysMessage::getUserId, MANAGER_TARGET)
                    .or().eq(SysMessage::getUserId, ctx.getUserId()));
        } else {
            q.and(w -> w.isNull(SysMessage::getUserId).or().eq(SysMessage::getUserId, ctx.getUserId()));
        }
        return q;
    }

    @GetMapping("/messages")
    public ApiResponse<List<SysMessage>> messages() {
        return ApiResponse.ok(messageMapper.selectList(visibleMessageQuery()
                .orderByDesc(SysMessage::getCreateTime)));
    }

    @PostMapping("/messages/read")
    public ApiResponse<Void> readMessages(@RequestBody(required = false) List<Long> ids) {
        LambdaQueryWrapper<SysMessage> q = visibleMessageQuery();
        if (ids != null && !ids.isEmpty()) q.in(SysMessage::getId, ids);
        List<SysMessage> msgs = messageMapper.selectList(q);
        for (SysMessage m : msgs) { m.setReadFlag(1); messageMapper.updateById(m); }
        return ApiResponse.ok();
    }

    @GetMapping("/audit")
    public ApiResponse<List<SysAuditLog>> audit(@RequestParam(required = false) String module) {
        requireManagerRole();
        return ApiResponse.ok(auditMapper.selectList(new LambdaQueryWrapper<SysAuditLog>()
                .eq(SysAuditLog::getTenantId, TenantContext.tenantId())
                .eq(module != null && !module.isBlank(), SysAuditLog::getModule, module)
                .orderByDesc(SysAuditLog::getCreateTime).last("LIMIT 200")));
    }

    @GetMapping("/schedules")
    public ApiResponse<List<SysSchedule>> schedules() {
        return ApiResponse.ok(scheduleMapper.selectList(new LambdaQueryWrapper<SysSchedule>()
                .eq(SysSchedule::getTenantId, TenantContext.tenantId())
                .orderByAsc(SysSchedule::getStartAt)));
    }

    @PostMapping("/schedules")
    public ApiResponse<SysSchedule> addSchedule(@RequestBody SysSchedule s) {
        s.setId(null);
        s.setTenantId(TenantContext.tenantId());
        if (s.getStatus() == null) s.setStatus("未完成");
        scheduleMapper.insert(s);
        return ApiResponse.ok(scheduleMapper.selectById(s.getId()));
    }

    @PutMapping("/schedules/{id}")
    public ApiResponse<SysSchedule> updateSchedule(@PathVariable Long id, @RequestBody SysSchedule s) {
        s.setId(id);
        scheduleMapper.updateById(s);
        return ApiResponse.ok(scheduleMapper.selectById(id));
    }

    @DeleteMapping("/schedules/{id}")
    public ApiResponse<Void> deleteSchedule(@PathVariable Long id) {
        scheduleMapper.deleteById(id);
        return ApiResponse.ok();
    }

    @GetMapping("/export-jobs")
    public ApiResponse<List<SysExportJob>> exportJobs() {
        return ApiResponse.ok(exportJobMapper.selectList(new LambdaQueryWrapper<SysExportJob>()
                .eq(SysExportJob::getTenantId, TenantContext.tenantId())
                .orderByDesc(SysExportJob::getCreateTime)));
    }

    @GetMapping("/export-jobs/{id}/download")
    public ResponseEntity<Resource> downloadExport(@PathVariable Long id) {
        SysExportJob job = exportJobMapper.selectById(id);
        if (job == null || !Objects.equals(job.getTenantId(), TenantContext.tenantId())) {
            throw new BizException(404, "导出任务不存在");
        }
        if (job.getExpireTime() != null && job.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException(410, "导出文件已过期（7 天自动清理），请重新导出");
        }
        Path path = Paths.get(System.getProperty("user.dir"), "data", "exports", id + ".csv");
        if (!Files.exists(path)) throw new BizException(404, "导出文件尚未生成或已被清理");
        String name = job.getFileName().replaceFirst("\\.[^.]+$", ".csv");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" +
                        java.net.URLEncoder.encode(name, StandardCharsets.UTF_8))
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(new FileSystemResource(path));
    }
}
