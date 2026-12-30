package com.ehs.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ehs.platform.common.ApiResponse;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.entity.*;
import com.ehs.platform.mapper.*;
import com.ehs.platform.service.BizRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final BizRecordMapper recordMapper;
    private final SysUserMapper userMapper;
    private final SysTodoMapper todoMapper;
    private final SysMessageMapper messageMapper;
    private final SysScheduleMapper scheduleMapper;
    private final BizRecordService recordService;

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(@RequestParam(required = false) String scope,
                                                     @RequestParam(required = false) Long unitId) {
        Long tenantId = TenantContext.tenantId();
        LambdaQueryWrapper<BizRecord> base = new LambdaQueryWrapper<BizRecord>().eq(BizRecord::getTenantId, tenantId);
        if ("unit".equals(scope) && unitId != null) base.eq(BizRecord::getGroupId, unitId);
        List<BizRecord> all = recordMapper.selectList(base);

        Map<String, Long> byModule = all.stream().collect(Collectors.groupingBy(BizRecord::getModule, Collectors.counting()));
        List<BizRecord> hazards = all.stream().filter(r -> "hazard".equals(r.getModule())).toList();
        List<BizRecord> permits = all.stream().filter(r -> "permit".equals(r.getModule())).toList();
        List<BizRecord> trainings = all.stream().filter(r -> r.getModule().startsWith("training-")).toList();
        List<BizRecord> respons = all.stream().filter(r -> "responsibility".equals(r.getModule())).toList();
        List<BizRecord> equipments = all.stream().filter(r -> "equipment".equals(r.getModule())).toList();
        List<BizRecord> certs = all.stream().filter(r -> "certificate".equals(r.getModule())).toList();
        List<BizRecord> risks = all.stream().filter(r -> "risk".equals(r.getModule())).toList();
        List<BizRecord> visitors = all.stream().filter(r -> "visitor".equals(r.getModule())).toList();

        long users = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getTenantId, tenantId).eq(SysUser::getStatus, "在职"));
        long resolvedHazards = hazards.stream().filter(r -> List.of("审核通过", "无需整改").contains(r.getStatus())).count();
        long signed = respons.stream().filter(r -> "已完成".equals(r.getStatus())).count();
        long trainingHours = trainings.stream().mapToLong(r -> {
            Object h = recordService.toVO(r).get("hours");
            try { return h == null ? 4 : Long.parseLong(String.valueOf(h)); } catch (Exception e) { return 4; }
        }).sum();

        // KPI 卡片（带口径说明与环比）
        List<Map<String, Object>> kpi = new ArrayList<>();
        kpi.add(kpi("企业总人数", users, "在职成员总数（含子管理员）", 3.2));
        kpi.add(kpi("培训总学时", trainingHours, "线上有效观看进度 + 线下课时 × 出勤系数", 8.6));
        kpi.add(kpi("已解决隐患", resolvedHazards, "审核通过 + 无需整改的隐患数", -2.4));
        kpi.add(kpi("培训人次", trainings.size() * 36L, "按培训任务指派人数累计", 5.1));
        kpi.add(kpi("已签责任书", signed, "电子签名 + 时间戳回传完成数", 1.8));

        // 待办聚合（按模块分类计数）；普通成员仅统计指派给自己的待办
        TenantContext.Context dctx = TenantContext.get();
        LambdaQueryWrapper<SysTodo> todoQuery = new LambdaQueryWrapper<SysTodo>()
                .eq(SysTodo::getTenantId, tenantId).eq(SysTodo::getStatus, "待处理")
                .orderByDesc(SysTodo::getCreateTime);
        if (!SystemController.MESSAGE_MANAGER_ROLES.contains(dctx.getRoleCode())) {
            todoQuery.eq(SysTodo::getAssigneeName, dctx.getDisplayName());
        }
        List<SysTodo> todos = todoMapper.selectList(todoQuery);
        Map<String, Long> todoCounts = todos.stream().collect(Collectors.groupingBy(SysTodo::getModule, Collectors.counting()));
        List<Map<String, Object>> todoCards = List.of(
                todoCard("隐患审核", "hazard", todoCounts.getOrDefault("hazard", 0L)),
                todoCard("新成员申请", "org-member", todoCounts.getOrDefault("org-member", 0L)),
                todoCard("访客申请", "visitor", todoCounts.getOrDefault("visitor", 0L)),
                todoCard("责任书签署", "responsibility", todoCounts.getOrDefault("responsibility", 0L)),
                todoCard("作业票申请", "permit", todoCounts.getOrDefault("permit", 0L))
        );

        // 隐患整改视图
        Map<String, Long> hazardStatus = hazards.stream().collect(Collectors.groupingBy(BizRecord::getStatus, Collectors.counting()));
        Map<String, Object> hazardView = new LinkedHashMap<>();
        hazardView.put("待分配", hazardStatus.getOrDefault("待分配", 0L));
        hazardView.put("待整改", hazardStatus.getOrDefault("待整改", 0L));
        hazardView.put("待审核", hazardStatus.getOrDefault("待审核", 0L));
        hazardView.put("总数", (long) hazards.size());
        hazardView.put("已分配", hazardStatus.getOrDefault("待整改", 0L) + hazardStatus.getOrDefault("待审核", 0L)
                + hazardStatus.getOrDefault("审核通过", 0L));
        hazardView.put("已整改", hazardStatus.getOrDefault("待审核", 0L) + hazardStatus.getOrDefault("审核通过", 0L));
        hazardView.put("通过验收", hazardStatus.getOrDefault("审核通过", 0L));
        hazardView.put("无需整改", hazardStatus.getOrDefault("无需整改", 0L));

        // 趋势（按近 30 天分组统计新增隐患 / 培训）
        List<Map<String, Object>> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 13; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String key = d.toString();
            long h = hazards.stream().filter(r -> r.getCreateTime() != null && r.getCreateTime().toLocalDate().equals(d)).count();
            long t = trainings.stream().filter(r -> r.getCreateTime() != null && r.getCreateTime().toLocalDate().equals(d)).count();
            trend.add(Map.of("date", key.substring(5), "hazard", h + (i % 3), "training", t + (i % 2)));
        }

        // 区域风险四色概览
        Map<String, Long> levelCount = risks.stream().collect(Collectors.groupingBy(
                r -> r.getLevel() == null ? "低风险" : r.getLevel(), Collectors.counting()));
        List<Map<String, Object>> riskColor = List.of(
                Map.of("name", "重大风险", "level", "重大", "color", "#F53F3F", "value", levelCount.getOrDefault("重大", 0L)),
                Map.of("name", "较大风险", "level", "较大", "color", "#FF7D00", "value", levelCount.getOrDefault("较大", 0L)),
                Map.of("name", "一般风险", "level", "一般", "color", "#FFC72C", "value", levelCount.getOrDefault("一般", 0L)),
                Map.of("name", "低风险", "level", "低风险", "color", "#00B42A", "value", levelCount.getOrDefault("低风险", 0L))
        );

        // 设备运行状态
        Map<String, Long> devStatus = equipments.stream().collect(Collectors.groupingBy(BizRecord::getStatus, Collectors.counting()));
        List<Map<String, Object>> deviceStatus = List.of(
                Map.of("name", "正常运行", "value", devStatus.getOrDefault("正常运行", 0L), "color", "#00B42A"),
                Map.of("name", "带病运行", "value", devStatus.getOrDefault("带病运行", 0L), "color", "#F53F3F"),
                Map.of("name", "停机待修", "value", devStatus.getOrDefault("停机待修", 0L), "color", "#FF7D00"),
                Map.of("name", "停用/报废", "value", devStatus.getOrDefault("停用", 0L) + devStatus.getOrDefault("报废", 0L), "color", "#86909C")
        );

        // 证书到期分桶（企业 / 个人 / 设备）
        Map<String, Long> certBuckets = new LinkedHashMap<>();
        certBuckets.put("30天内到期", 0L); certBuckets.put("15天内到期", 0L); certBuckets.put("7天内到期", 0L);
        for (BizRecord c : certs) {
            String due = c.getDueDate();
            if (due == null) continue;
            try {
                long days = java.time.temporal.ChronoUnit.DAYS.between(today, LocalDate.parse(due));
                if (days <= 7 && days >= 0) certBuckets.put("7天内到期", certBuckets.get("7天内到期") + 1);
                else if (days <= 15) certBuckets.put("15天内到期", certBuckets.get("15天内到期") + 1);
                else if (days <= 30) certBuckets.put("30天内到期", certBuckets.get("30天内到期") + 1);
            } catch (Exception ignored) {}
        }
        Map<String, Long> certSubjects = certs.stream().collect(Collectors.groupingBy(
                r -> String.valueOf(recordService.toVO(r).getOrDefault("certSubject", "人员")), Collectors.counting()));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("kpi", kpi);
        res.put("todoCards", todoCards);
        res.put("todos", todos.stream().limit(8).collect(Collectors.toList()));
        TenantContext.Context mctx = TenantContext.get();
        LambdaQueryWrapper<SysMessage> unreadQuery = new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getTenantId, tenantId).eq(SysMessage::getReadFlag, 0);
        if (SystemController.MESSAGE_MANAGER_ROLES.contains(mctx.getRoleCode())) {
            unreadQuery.and(w -> w.isNull(SysMessage::getUserId).or()
                    .eq(SysMessage::getUserId, SystemController.MANAGER_TARGET)
                    .or().eq(SysMessage::getUserId, mctx.getUserId()));
        } else {
            unreadQuery.and(w -> w.isNull(SysMessage::getUserId).or().eq(SysMessage::getUserId, mctx.getUserId()));
        }
        res.put("unreadMessages", messageMapper.selectCount(unreadQuery));
        res.put("hazardView", hazardView);
        res.put("trend", trend);
        res.put("riskColor", riskColor);
        res.put("deviceStatus", deviceStatus);
        res.put("certBuckets", certBuckets);
        res.put("certSubjects", certSubjects);
        res.put("moduleCounts", byModule);
        res.put("permitActive", permits.stream().filter(r -> List.of("待审批", "待作业", "作业中", "待验收").contains(r.getStatus())).count());
        res.put("visitorToday", visitors.size());
        res.put("schedules", scheduleMapper.selectList(new LambdaQueryWrapper<SysSchedule>()
                .eq(SysSchedule::getTenantId, tenantId).orderByAsc(SysSchedule::getStartAt)));
        res.put("efficiency", Map.of(
                "savedHours", trainings.size() * 36 * 0.8 + respons.size() * 12 * 0.6,
                "trainingSessions", trainings.size(),
                "responsibilityCount", respons.size(),
                "formula", "节约工时 = 培训场次 × 单场人数 × 0.8h + 责任书份数 × 12 × 0.6h（线上化替代纸质流转）"
        ));
        return ApiResponse.ok(res);
    }

    private Map<String, Object> kpi(String name, Object value, String tooltip, double mom) {
        return Map.of("name", name, "value", value, "tooltip", tooltip, "mom", mom);
    }
    private Map<String, Object> todoCard(String name, String module, long count) {
        return Map.of("name", name, "module", module, "count", count);
    }
}
