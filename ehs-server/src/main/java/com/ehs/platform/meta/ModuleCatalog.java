package com.ehs.platform.meta;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Consumer;

/**
 * 业务模块元数据目录（Web / 小程序共用）。
 * 所有业务对象以元数据描述列表列、筛选、表单字段、状态流转与操作按钮，实现「配置即页面」。
 */
@Component
public class ModuleCatalog {
    private final List<ModuleDef> modules = new ArrayList<>();
    private final Map<String, ModuleDef> byCode = new LinkedHashMap<>();

    public ModuleCatalog() {
        build();
    }

    private static Map<String, Object> col(String key, String title, int width, String type) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key); m.put("title", title); m.put("width", width); m.put("type", type == null ? "text" : type);
        return m;
    }
    private static Map<String, Object> col(String key, String title, int width) { return col(key, title, width, "text"); }

    private static Map<String, Object> field(String key, String label, String type, boolean required, List<String> options) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key); m.put("label", label); m.put("type", type);
        m.put("required", required);
        if (options != null) m.put("options", options);
        return m;
    }
    private static Map<String, Object> field(String key, String label, String type, boolean required) {
        return field(key, label, type, required, null);
    }

    private void reg(String code, String name, String menu, String domain, String route,
                     List<String> statuses, List<Map<String, Object>> extraCols,
                     List<Map<String, Object>> extraFields, Consumer<ModuleDef> customizer) {
        ModuleDef d = new ModuleDef(code, name, menu, domain, route);
        d.setStatusTabs(statuses == null ? List.of("启用", "停用") : statuses);
        List<Map<String, Object>> cols = new ArrayList<>(List.of(
                col("code", "编号", 160),
                col("title", "名称 / 描述", 280),
                col("status", "状态", 120, "status"),
                col("level", "等级", 100, "level"),
                col("groupName", "所属分组", 140),
                col("owner", "负责人", 110),
                col("area", "区域", 120),
                col("dueDate", "截止日期", 130, "date"),
                col("createTime", "创建时间", 160, "datetime")
        ));
        if (extraCols != null) cols.addAll(extraCols);
        d.setColumns(cols);
        List<Map<String, Object>> fields = new ArrayList<>(List.of(
                field("title", "名称 / 描述", "input", true),
                field("status", "状态", "select", true, statuses),
                field("level", "等级", "select", false, List.of("重大", "较大", "一般", "低风险")),
                field("groupId", "所属分组", "tree", false),
                field("owner", "负责人", "input", false),
                field("area", "区域", "select", false, List.of("A区生产车间", "B区危化品仓库", "C区办公楼", "D区动力站", "E区罐区", "厂区公共区域")),
                field("location", "具体位置", "input", false),
                field("dueDate", "截止日期", "date", false),
                field("tags", "标签", "input", false),
                field("remark", "备注说明", "textarea", false)
        ));
        if (extraFields != null) fields.addAll(extraFields);
        d.setFormFields(fields);
        d.setFilters(List.of(
                Map.of("key", "keyword", "label", "关键字", "type", "input"),
                Map.of("key", "status", "label", "状态", "type", "select", "options", statuses),
                Map.of("key", "level", "label", "等级", "type", "select", "options", List.of("重大", "较大", "一般", "低风险")),
                Map.of("key", "groupId", "label", "所属分组", "type", "tree")
        ));
        Map<String, List<String>> tr = new LinkedHashMap<>();
        if (statuses != null) {
            for (int i = 0; i < statuses.size(); i++) {
                List<String> next = new ArrayList<>();
                if (i + 1 < statuses.size()) next.add(statuses.get(i + 1));
                if (i > 0) next.add(statuses.get(i - 1));
                tr.put(statuses.get(i), next);
            }
        }
        d.setTransitions(tr);
        if (customizer != null) customizer.accept(d);
        modules.add(d);
        byCode.put(code, d);
    }

    private void build() {
        // ========== 企业设置 ==========
        reg("org-group", "分组设置", "企业设置", "企业设置", "/org/group",
                List.of("启用", "停用"), null, List.of(field("parentName", "上级分组", "tree", false), field("color", "分组颜色", "color", false)), null);
        reg("org-member", "成员设置", "企业设置", "企业设置", "/org/member",
                List.of("在职", "待审核", "离职", "冻结"),
                List.of(col("phone", "手机号", 130), col("position", "岗位", 120), col("activated", "激活状态", 100)),
                List.of(field("phone", "手机号", "input", true), field("position", "岗位", "input", false),
                        field("roleCode", "角色", "select", false, List.of("admin", "sub_admin", "ehs", "worker", "manager"))), null);
        reg("org-admin", "管理员设置", "企业设置", "企业设置", "/org/admin",
                List.of("正常", "冻结"), List.of(col("phone", "手机号", 130), col("roleCode", "管理员类型", 120)), null, null);
        reg("org-deleted", "已删除分组", "企业设置", "企业设置", "/org/deleted", List.of("已删除"), null, null, null);
        reg("org-map", "平面图管理", "企业设置", "企业设置", "/org/map",
                List.of("生效中", "已归档"), List.of(col("area", "对应区域", 140)), List.of(field("floor", "楼层/区域", "input", false)), null);
        reg("org-area", "区域设置", "企业设置", "企业设置", "/org/area",
                List.of("启用", "停用"), List.of(col("riskLevel", "风险等级", 110, "level")), List.of(field("riskLevel", "风险等级", "select", false, List.of("重大", "较大", "一般", "低风险"))), null);
        reg("org-invite", "邀请成员", "企业设置", "企业设置", "/org/invite",
                List.of("待加入", "已加入", "已过期"), List.of(col("inviteCode", "邀请码", 140)), null, null);
        reg("org-subcompany", "子公司管理", "企业设置", "企业设置", "/org/subcompany",
                List.of("正常", "已过期"), List.of(col("contact", "联系人", 110)), null, null);
        reg("org-notice", "通知公告", "企业设置", "企业设置", "/org/notice",
                List.of("草稿", "已发布", "已撤回"), List.of(col("publishScope", "发布范围", 140)), List.of(field("content", "公告正文", "textarea", false)), null);

        // ========== 人的管理 ==========
        reg("training-online", "在线培训", "培训", "人的管理", "/training/online",
                List.of("未开始", "进行中", "已结束", "已过期"),
                List.of(col("category", "课程分类", 120), col("hours", "学时", 80), col("completed", "完成人数", 100), col("totalUsers", "分组人数", 100), col("rate", "完成率", 100)),
                List.of(field("category", "课程分类", "select", false, List.of("法规标准", "安全技能", "特种作业", "应急处置", "职业健康", "消防知识")),
                        field("hours", "学时", "number", true), field("examRequired", "需要考试", "switch", false),
                        field("signIn", "在线签到", "switch", false), field("courseCover", "封面图", "image", false)), null);
        reg("training-offline", "线下培训", "培训", "人的管理", "/training/offline",
                List.of("未开始", "进行中", "已结束", "已过期"),
                List.of(col("hours", "学时", 80), col("signInCount", "签到人数", 100), col("makeupSwitch", "补签审批", 100)),
                List.of(field("hours", "学时", "number", true), field("signIn", "扫码签到", "switch", false), field("makeupSwitch", "补签审批", "switch", false)), null);
        reg("exam", "考试管理", "培训", "人的管理", "/training/exam",
                List.of("未开始", "进行中", "已结束", "已归档"),
                List.of(col("score", "总分", 80), col("passScore", "及格分", 90), col("questionCount", "题量", 80), col("avgScore", "平均分", 90)),
                List.of(field("score", "总分", "number", true), field("passScore", "及格分", "number", true),
                        field("questionMode", "组卷方式", "select", false, List.of("固定试卷", "随机抽题")),
                        field("duration", "考试时长(分钟)", "number", false)), null);
        reg("employee-file", "一人一档", "培训", "人的管理", "/training/employee-file",
                List.of("在职", "冻结", "离职"),
                List.of(col("phone", "手机号", 130), col("position", "岗位", 120), col("hours", "累计学时", 100), col("points", "累计积分", 90), col("certCount", "证书数", 90), col("qualification", "作业资格", 110)),
                List.of(field("phone", "手机号", "input", false), field("position", "岗位", "input", false), field("idCard", "身份证", "idcard", false)), null);
        reg("permit", "作业票", "培训", "人的管理", "/training/permit",
                List.of("草稿", "待审批", "待作业", "作业中", "待验收", "已关闭", "已终止"),
                List.of(col("permitType", "票种", 120), col("gasCheck", "气体分析", 100), col("approver", "审批人", 100), col("monitor", "监护人", 100)),
                List.of(field("permitType", "作业票种", "select", true, List.of("动火作业", "受限空间", "盲板抽堵", "高处作业", "吊装作业", "临时用电", "动土作业", "断路作业")),
                        field("workLevel", "作业级别", "select", false, List.of("一级", "二级", "三级", "特殊")),
                        field("gasCheck", "气体分析(30min内)", "switch", false), field("approver", "审批人", "input", false),
                        field("monitor", "监护人", "input", false), field("safetyMeasures", "安全措施", "textarea", false)),
                d -> d.getFormFields().add(field("workerCert", "作业人员证书校验", "select", false, List.of("已校验", "待校验", "无证拦截"))));
        reg("responsibility", "责任书签署", "培训", "人的管理", "/training/responsibility",
                List.of("待签署", "签署中", "已完成", "已失效"),
                List.of(col("signer", "签署人", 110), col("signTime", "签署时间", 160), col("version", "模板版本", 100)),
                List.of(field("signer", "签署人", "input", false), field("version", "模板版本", "input", false)), null);
        reg("contractor", "承包商管理", "培训", "人的管理", "/training/contractor",
                List.of("准入中", "生效中", "年审预警", "已拉黑"),
                List.of(col("leader", "负责人", 100), col("peopleCount", "人数", 80), col("rating", "季度评级", 100)),
                List.of(field("leader", "负责人", "input", false), field("peopleCount", "人数", "number", false),
                        field("rating", "季度评级", "select", false, List.of("A", "B", "C", "D")),
                        field("qualification", "资质齐全", "switch", false), field("insurance", "保险齐全", "switch", false)), null);
        reg("contractor-blacklist", "承包商黑名单", "培训", "人的管理", "/training/contractor-blacklist",
                List.of("黑名单", "已移出"), List.of(col("reason", "拉黑原因", 220)), List.of(field("reason", "拉黑原因", "textarea", true)), null);
        reg("visitor", "访客管理", "培训", "人的管理", "/training/visitor",
                List.of("待审批", "已通过", "不通过", "已取消", "已失效"),
                List.of(col("visitorName", "访客姓名", 110), col("company", "来访单位", 160), col("purpose", "来访目的", 120), col("receiver", "接待人", 100), col("examScore", "考试成绩", 90)),
                List.of(field("visitorName", "访客姓名", "input", true), field("company", "来访单位", "input", true),
                        field("purpose", "来访目的", "select", false, List.of("商务洽谈", "园区作业", "政务视察", "学习参观", "快递送货", "应聘", "媒体采访", "其他")),
                        field("receiver", "接待人", "input", false), field("plateNo", "车牌号", "input", false)), null);
        reg("points", "积分管理", "培训", "人的管理", "/training/points",
                List.of("待审核", "已通过", "不通过", "已冲正"),
                List.of(col("pointValue", "积分值", 90), col("pointType", "积分类目", 120), col("operator", "审核人", 100)),
                List.of(field("pointValue", "积分值", "number", true), field("pointType", "积分类目", "select", false, List.of("线上培训", "线下培训", "考试任务", "隐患整改", "自主积分"))), null);

        // ========== 环的管理 ==========
        reg("hazard", "隐患中心", "隐患", "环的管理", "/hazard/center",
                List.of("待分配", "待整改", "待审核", "审核通过", "无需整改"),
                List.of(col("hazardType", "隐患类型", 120), col("source", "隐患来源", 120, "tag"),
                        col("rectifier", "实际整改人", 110), col("overdueDays", "逾期天数", 100, "overdue"),
                        col("duration", "持续天数", 90), col("lawRef", "参考法规", 200)),
                List.of(field("hazardType", "隐患类型", "select", false, List.of("设备设施", "动火作业", "用电安全", "消防通道", "个体防护", "危化品存放", "高处作业", "现场管理")),
                        field("source", "隐患来源", "select", false, List.of("随手拍", "检查表", "检查计划", "视频分析", "批量导入")),
                        field("rectifier", "指定整改人", "input", true), field("lawRef", "参考法规条款", "input", false),
                        field("rectifyDesc", "整改描述", "textarea", false), field("rectifyBefore", "整改前照片", "image", false),
                        field("rectifyAfter", "整改后照片", "image", false), field("signature", "手写签名", "signature", false)),
                d -> {
                    d.setDescription("隐患台账五态闭环：上报→分配→整改→审核→归档，支持超期升级、延期审批与法规引用");
                    d.setActions(List.of("create", "edit", "delete", "export", "batch", "audit", "assign", "remind", "delay"));
                    d.setTransitions(Map.of(
                            "待分配", List.of("待整改"),
                            "待整改", List.of("待审核", "无需整改"),
                            "待审核", List.of("审核通过", "待整改"),
                            "审核通过", List.of("待整改"),
                            "无需整改", List.of("待整改")
                    ));
                });
        reg("hazard-import", "批量导入", "隐患", "环的管理", "/hazard/import", List.of("导入成功", "部分失败", "导入失败"), null, null, null);
        reg("risk", "风险管控", "隐患", "环的管理", "/hazard/risk",
                List.of("待评估", "管控中", "降级审批", "已降级"),
                List.of(col("riskValue", "风险值(LEC)", 120), col("measureType", "管控措施", 140), col("controlLevel", "管控层级", 120), col("checkCycle", "排查周期", 110)),
                List.of(field("riskValue", "风险值", "number", false), field("measureType", "管控措施", "select", false, List.of("工程技术", "管理控制", "培训教育", "个体防护", "应急处置")),
                        field("controlLevel", "管控层级", "select", false, List.of("公司级", "车间部门级", "班组级", "岗位级")),
                        field("checkCycle", "排查周期", "select", false, List.of("每天", "每三天", "每周", "每月", "每季", "每年"))), null);
        reg("check-plan", "检查计划", "隐患", "环的管理", "/hazard/check-plan",
                List.of("未开始", "进行中", "已完成", "已超期"),
                List.of(col("cycle", "执行周期", 120), col("executeMode", "完成模式", 110), col("scanRequired", "扫码到点", 100), col("completedCount", "已执行", 90)),
                List.of(field("cycle", "循环周期", "select", false, List.of("单次", "每天", "每周", "每月", "每季", "每年")),
                        field("executeMode", "完成模式", "select", false, List.of("单人完成", "全员完成")),
                        field("scanRequired", "扫码到点", "switch", false), field("templateName", "检查表模板", "input", false)), null);

        // ========== 机的管理 ==========
        reg("equipment", "设备台账", "设备", "机的管理", "/equipment/ledger",
                List.of("正常运行", "带病运行", "停机待修", "报废", "停用"),
                List.of(col("assetNo", "资产编号", 140), col("model", "规格型号", 140), col("manufacturer", "生产厂家", 140), col("special", "特种设备", 100), col("nextCheckDate", "检验有效期", 130)),
                List.of(field("assetNo", "资产编号", "input", true), field("model", "规格型号", "input", false),
                        field("manufacturer", "生产厂家", "input", false), field("special", "是否特种设备", "switch", false),
                        field("nextCheckDate", "检验有效期", "date", false)), null);
        reg("equipment-record", "设备记录详情", "设备", "机的管理", "/equipment/record",
                List.of("待处理", "派工中", "维修中", "已验收"),
                List.of(col("recordType", "记录类型", 120), col("equipName", "关联设备", 160), col("handler", "处理人", 100)),
                List.of(field("recordType", "记录类型", "select", false, List.of("巡检", "点检", "维修", "保养", "工单")), field("equipName", "关联设备", "input", false)), null);

        // ========== 物的管理 ==========
        reg("supplies", "用品管理", "物品", "物的管理", "/supplies/manage",
                List.of("待签名", "待核销", "已领取", "已拒绝", "已取消", "已作废"),
                List.of(col("supplyName", "用品名称", 150), col("spec", "规格型号", 130), col("stock", "库存", 80), col("threshold", "预警阈值", 100)),
                List.of(field("supplyName", "用品名称", "input", true), field("spec", "规格型号", "input", false),
                        field("stock", "库存数量", "number", false), field("threshold", "低库存预警", "number", false),
                        field("needSignature", "需要签名", "switch", false)), null);
        reg("certificate", "证书管理", "物品", "物的管理", "/supplies/certificate",
                List.of("生效中", "年审预警", "有效期预警", "已失效", "永久"),
                List.of(col("certHolder", "持有者", 120), col("certName", "证书名称", 160), col("certNo", "证书编号", 160), col("issuer", "发证单位", 140), col("validUntil", "有效期至", 120), col("reviewCycle", "年审周期", 100)),
                List.of(field("certSubject", "证书主体", "select", true, List.of("人员", "企业", "设备")),
                        field("certHolder", "持有者", "input", true), field("certName", "证书名称", "input", true),
                        field("certNo", "证书编号", "input", true), field("issuer", "发证单位", "input", false),
                        field("issueDate", "发证日期", "date", false), field("validUntil", "有效期至", "date", false),
                        field("reviewCycle", "年审周期(年)", "number", false), field("certAttachment", "证书扫描件", "image", false)), null);

        // ========== 法的管理 ==========
        reg("archive", "档案管理", "档案", "法的管理", "/archive/box", List.of("生效中", "已归档"), List.of(col("year", "年份", 90)), List.of(field("year", "年份", "input", false)), null);
        reg("cloud-disk", "企业云盘", "档案", "法的管理", "/archive/disk", List.of("生效中", "已失效"), List.of(col("version", "版本号", 90), col("fileSize", "大小", 90)), List.of(field("version", "版本号", "input", false)), null);
        reg("knowledge", "知识库", "档案", "法的管理", "/archive/knowledge", List.of("解析中", "已解析", "解析失败"), List.of(col("tags", "智能标签", 160)), List.of(field("tags", "智能标签", "input", false)), null);
        reg("library", "资料库", "档案", "法的管理", "/archive/library", List.of("生效中", "已失效"), null, null, null);
        reg("safety-ledger", "安全生产台账", "档案", "法的管理", "/archive/ledger", List.of("已归档", "待补充"), null, null, null);
        reg("law-library", "法律法规库", "档案", "法的管理", "/archive/law", List.of("现行有效", "已废止"), List.of(col("lawScope", "库类型", 110), col("article", "条文内容", 260)),
                List.of(field("lawScope", "库类型", "select", false, List.of("通用", "企业专属")), field("article", "条文内容", "textarea", false)), null);

        // ========== AI 工具 ==========
        reg("ai-assistant", "智能 AI 助手", "AI 工具", "平台工具", "/ai/assistant", List.of("可用", "未配置"), List.of(col("model", "模型", 120)), null, null);
        reg("ai-chem", "危化品查询", "AI 工具", "平台工具", "/ai/chem", List.of("已收录", "待核对"), List.of(col("casNo", "CAS号", 130)), List.of(field("casNo", "CAS号", "input", false)), null);
        reg("ai-extract", "AI 数据提取", "AI 工具", "平台工具", "/ai/extract", List.of("待提取", "已提取", "失败"), null, null, null);
        reg("ai-exam-gen", "AI 出题", "AI 工具", "平台工具", "/ai/exam-gen", List.of("生成中", "已生成", "失败"), null, null, null);
        reg("ai-check-gen", "AI 生成检查表", "AI 工具", "平台工具", "/ai/check-gen", List.of("生成中", "已生成", "失败"), null, null, null);
        reg("ai-hazard-analysis", "隐患智能分析", "AI 工具", "平台工具", "/ai/hazard-analysis", List.of("待分析", "分析中", "已完成", "失败"), List.of(col("aiResult", "分析结论", 260)), null,
                d -> d.setDescription("AI 分析结果仅供参考，需人工核对事实"));
        reg("ai-exam-diagnosis", "考试诊断", "AI 工具", "平台工具", "/ai/exam-diagnosis", List.of("待分析", "已完成"), null, null, null);
        reg("ai-training-insight", "培训洞察", "AI 工具", "平台工具", "/ai/training-insight", List.of("待分析", "已完成"), null, null, null);
        reg("ai-report", "企业数据分析报告", "AI 工具", "平台工具", "/ai/report", List.of("生成中", "已生成", "失败"), null, null, null);

        // ========== 监控中心 ==========
        reg("monitor-point", "监控点分析", "监控中心", "平台工具", "/monitor/point", List.of("在线", "离线", "告警"), List.of(col("cameraNo", "设备编号", 140), col("algorithm", "分析算法", 130)), null, null);
        reg("monitor-record", "分析记录", "监控中心", "平台工具", "/monitor/record", List.of("正常", "告警", "误报", "已处理"), List.of(col("alertType", "告警类型", 130)), null, null);
        reg("monitor-detail", "记录详情", "监控中心", "平台工具", "/monitor/detail", List.of("待复核", "已确认", "已忽略"), null, null, null);
        reg("monitor-sentinel", "工地哨兵看板", "监控中心", "平台工具", "/monitor/sentinel", List.of("运行中", "已停用"), null, null, null);
        reg("data-screen", "数据大屏", "监控中心", "平台工具", "/monitor/screen", List.of("轮播中", "已暂停"), null, null, null);

        // ========== 消息中心 & 订购 ==========
        reg("message", "站内消息", "消息中心", "平台工具", "/message/inbox", List.of("未读", "已读"), List.of(col("content", "消息内容", 280)), null, null);
        reg("notice-center", "通知公告", "消息中心", "平台工具", "/message/notice", List.of("已发布", "草稿"), null, null, null);
        reg("package", "模块套餐", "账户/订购", "平台工具", "/order/package", List.of("已开通", "未开通"), null, null, null);
        reg("order", "购买/续费", "账户/订购", "平台工具", "/order/buy", List.of("待支付", "已完成", "已取消"), List.of(col("amount", "金额(元)", 100)), null, null);
        reg("order-center", "订购中心", "账户/订购", "平台工具", "/order/center", List.of("生效中", "即将到期", "已过期"), null, null, null);
        reg("account-center", "账户中心", "账户/订购", "平台工具", "/order/account", List.of("正常", "冻结"), null, null, null);
        reg("coupon", "优惠券", "账户/订购", "平台工具", "/order/coupon", List.of("可用", "已使用", "已过期"), List.of(col("amount", "面额(元)", 90)), null, null);
        reg("export-history", "导出历史", "账户/订购", "平台工具", "/order/export-history", List.of("生成中", "已生成", "生成失败"), List.of(col("format", "格式", 80), col("rowCount", "条数", 80)), null, null);

        // ========== H / E / 应急（⚠️待确认，默认显示于扩展分组） ==========
        reg("oh-factor", "危害因素", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/factor",
                List.of("生效中", "已停用"), List.of(col("factorType", "因素类别", 120), col("limitValue", "限值", 100)),
                List.of(field("factorType", "因素类别", "select", false, List.of("化学因素", "物理因素", "生物因素")), field("limitValue", "接触限值", "input", false)), null);
        reg("oh-report", "检测报告", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/report", List.of("待审核", "已归档", "超标"), null, null, null);
        reg("oh-exam-plan", "体检计划", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/exam-plan", List.of("未开始", "进行中", "已完成"), List.of(col("examType", "体检类型", 120)), null, null);
        reg("oh-disposal", "结果处置", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/disposal", List.of("待处置", "已调岗", "已复查", "已闭环"), null, null, null);
        reg("oh-notice", "告知签收", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/notice", List.of("待签收", "已签收"), null, null, null);
        reg("oh-health-file", "卫生档案", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/file", List.of("生效中", "已归档"), null, null, null);
        reg("oh-stats", "健康统计", "⚠️职业健康(H)", "扩展域(H/E/应急)", "/health/stats", List.of("已生成", "待更新"), null, null, null);
        reg("env-permit", "排污许可", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/permit", List.of("生效中", "临期", "已过期"), List.of(col("permitNo", "许可证号", 160)), null, null);
        reg("env-outlet", "排口台账", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/outlet", List.of("正常", "异常"), null, null, null);
        reg("env-monitor", "监测数据", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/monitor", List.of("达标", "超标"), List.of(col("value", "监测值", 100), col("standard", "标准值", 100)), null, null);
        reg("env-waste", "危废全链", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/waste", List.of("待入库", "贮存中", "待转移", "已转移", "已处置"), List.of(col("wasteCode", "危废代码", 120), col("quantity", "数量(吨)", 100)), null, null);
        reg("env-monthly", "环保月报", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/monthly", List.of("草稿", "已提交"), null, null, null);
        reg("env-carbon", "碳排放", "⚠️环境保护(E)", "扩展域(H/E/应急)", "/env/carbon", List.of("已核算", "待核算"), null, null, null);
        reg("emg-plan", "预案库", "⚠️应急事故", "扩展域(H/E/应急)", "/emergency/plan", List.of("现行有效", "待修订"), null, null, null);
        reg("emg-drill", "演练", "⚠️应急事故", "扩展域(H/E/应急)", "/emergency/drill", List.of("未开始", "已完成", "已评估"), null, null, null);
        reg("emg-material", "应急物资", "⚠️应急事故", "扩展域(H/E/应急)", "/emergency/material", List.of("充足", "预警", "缺货"), List.of(col("stock", "库存", 80)), null, null);
        reg("emg-accident", "事故上报", "⚠️应急事故", "扩展域(H/E/应急)", "/emergency/accident", List.of("已上报", "调查中", "整改中", "已闭环"), null, null, null);
        reg("emg-event", "事件上报", "⚠️应急事故", "扩展域(H/E/应急)", "/emergency/event", List.of("待核实", "已核实", "已闭环"), null, null, null);
    }

    public List<ModuleDef> all() { return Collections.unmodifiableList(modules); }
    public ModuleDef get(String code) { return byCode.get(code); }

    /** 左侧导航树：一级菜单含管理域、图标与二级入口 */
    public List<Map<String, Object>> menuTree(Set<String> hiddenMenus) {
        Map<String, Map<String, Object>> byMenu = new LinkedHashMap<>();
        for (ModuleDef d : modules) {
            if (hiddenMenus != null && hiddenMenus.contains(d.getCode())) continue;
            Map<String, Object> group = byMenu.computeIfAbsent(d.getMenu(), k -> {
                Map<String, Object> g = new LinkedHashMap<>();
                g.put("name", k);
                g.put("domain", d.getDomain());
                g.put("icon", d.getMenu().contains("隐患") ? "IconExclamationCircleFill"
                        : d.getMenu().contains("设备") ? "IconDesktop"
                        : d.getMenu().contains("物品") ? "IconStorage"
                        : d.getMenu().contains("档案") ? "IconFolder"
                        : d.getMenu().contains("培训") ? "IconBook"
                        : d.getMenu().contains("AI") ? "IconBulb"
                        : d.getMenu().contains("监控") ? "IconVideoCamera"
                        : d.getMenu().contains("企业") ? "IconSettings"
                        : d.getMenu().contains("消息") ? "IconMessage"
                        : d.getMenu().contains("账户") ? "IconCreditCard"
                        : "IconMenu");
                g.put("children", new ArrayList<Map<String, Object>>());
                return g;
            });
            List<Map<String, Object>> children = (List<Map<String, Object>>) group.get("children");
            children.add(Map.of("code", d.getCode(), "name", d.getName(), "route", d.getRoute(), "domain", d.getDomain()));
        }
        return new ArrayList<>(byMenu.values());
    }
}
