# EHS 一体化管理平台（自建实现）

对标线上 `https://backend.ehs.safema.cn`（Vue 3 + Arco Design）的功能与页面，依据《Web 端需求文档（完善版）》W-V1.0、《移动端小程序需求文档（完善版）》M-V1.0、《技术架构与技术栈选型》T-V1.0 构建的可运行全栈 EHS SaaS 平台。

## 目录结构

```
D:\JAVAXM\EHS
├── pom.xml                 # Maven 父工程
├── ehs-server/             # Java 17 + Spring Boot 3.3.5 + MyBatis-Plus 3.5.7 后端（H2 / MySQL 8）
├── ehs-web/                # Vue 3 + TypeScript + Arco Design 2.55 + ECharts Web 管理端
└── ehs-miniprogram/        # 微信小程序（原生 + TypeScript）现场操作端
```

## 快速启动

### 1. 后端（默认 8080）

```bash
cd D:\JAVAXM\EHS
mvn spring-boot:run -f pom.xml -pl ehs-server
```

首次启动自动建表并灌入演示数据（3 个租户、8 个用户、9 个组织分组、73 个业务模块与数百条台账、时间轴、待办、消息、审计、导出任务）。数据库文件位于 `ehs-server/data/ehs.mv.db`，删除该文件可重新初始化。

切换 MySQL 8：在 `ehs-server/src/main/resources/application.yml` 中替换 `spring.datasource` 为 MySQL 连接并创建同名库即可（schema.sql 兼容 MySQL 8）。

**本地敏感配置（必做一次）**：数据库密码、JWT 签名密钥不在 `application.yml` 中，由被 `.gitignore` 忽略的 `application-local.yml` 提供。

```bash
cd ehs-server/src/main/resources
cp application-local.yml.example application-local.yml   # Windows: copy application-local.yml.example application-local.yml
```

然后填入本机真实的数据库密码与 JWT 密钥（至少 32 字符）。该文件缺失时后端会因找不到 `ehs.jwt-secret` 启动失败，属预期行为，不要把它提交进仓库。

### 2. Web 管理端（默认 5173）

```bash
cd D:\JAVAXM\EHS\ehs-web
npm install
npm run dev
```

浏览器打开 `http://localhost:5173`，开发服务器已将 `/api` 代理到 `http://localhost:8080`。生产构建：`npm run build`。

### 3. 微信小程序

用微信开发者工具导入 `D:\JAVAXM\EHS\ehs-miniprogram`，AppID 选「测试号」，在 `app.ts` 中将 `baseUrl` 改为后端局域网地址（如 `http://192.168.1.10:8080/api`）。

### 演示账号（密码统一 `123456`）

| 账号 | 角色 | 数据范围 |
| --- | --- | --- |
| `admin` | 企业主管理员 | 全部菜单与数据、多企业切换、套餐订购 |
| `ehs` | EHS 管理员（安全） | 隐患/作业票/风险/检查/档案 |
| `subadmin` | 子管理员 | 仅所辖分组 |
| `worker` | 成员 | 本人上报、学习考试、一人一档 |
| `manager` | 管理层 | 全部看板与统计只读 |
| `auditor` | 外部审核（临时） | 限时证据包只读导出 |
| `plant1` / `plant2` | 子企业管理员 | 化工一厂 / 智造二厂独立数据域 |

登录页亦支持「微信扫码登录」模拟与一键切换演示角色。

## 核心能力与设计落点

| 需求能力 | 实现位置 |
| --- | --- |
| 多租户强隔离、企业过期只读、一人多企业切换 | `ehs-server/.../config/AuthInterceptor.java`、`SystemController`、Web 顶栏企业切换 |
| 功能权限到按钮 + 数据范围到组织/分组/本人、多角色取并集 | `TenantContext`、`BizRecordService.buildQuery`、`SysRole` |
| 元数据驱动台账（73 个模块统一列表/筛选/表单/流转/导出） | `meta/ModuleCatalog.java`、`ehs-web/src/components/ModulePage.vue` |
| 线上同款导航（一级管理域 + 320px 二级抽屉 + 多页签 + 全局搜索） | `ehs-web/src/App.vue`、`stores/app.ts` |
| 角色化工作台（8 类卡片、KPI 口径与环比、隐患视图、四色风险、证书分桶、日程、提效统计） | `DashboardController.java`、`views/DashboardView.vue` |
| 审批流与四眼原则、待办中心、消息触达降级 | `BizRecordService.transitionInternal`、`TodoCenterView.vue`、`MessageCenterView.vue` |
| 异步导出中心（水印、7 天过期、生成中/已生成/失败、站内通知） | `BizRecordService.export`、`api/export-jobs/{id}/download` |
| 审计日志（操作人/对象/前后值/时间/入口） | `SysAuditLogMapper`、`views/AuditLogView.vue` |
| H 职业健康 / E 环境保护 / 应急事故（⚠️待确认） | 作为「扩展域(H/E/应急)」完整纳入菜单与台账，可通过后端隐藏开关关闭 |
| 小程序双视角首页、随手拍 ≤60s、离线草稿、扫码、整改审批、学习考试、一人一档 | `ehs-miniprogram/pages/` |
| 色弱模式、状态不以颜色单独区分、无障碍 | `ehs-web/src/styles/main.css` 顶栏「色弱」开关 |

## 主要接口

| 路径 | 说明 |
| --- | --- |
| `POST /api/auth/login` | 账号密码 / 验证码 / 微信扫码登录，返回 JWT |
| `GET /api/auth/info` | 当前用户、可访问租户、角色权限 |
| `POST /api/auth/switch-tenant` | 一人多企业切换（不重登） |
| `GET /api/meta/modules` / `/api/meta/menus` / `/api/meta/dicts` | 下发模块元数据、菜单树、状态色字典 |
| `GET /api/dashboard/overview` | 工作台角色化聚合数据 |
| `GET/POST/PUT/DELETE /api/records` | 统一业务台账 CRUD（按 `module` 区分） |
| `POST /api/records/batch` / `/api/records/{id}/transition` | 批量操作、状态流转与四眼校验 |
| `POST /api/records/export` / `GET /api/export-jobs/{id}/download` | 异步导出与带水印文件下载 |
| `GET /api/org/tree` / `/api/users` / `/api/todos` / `/api/messages` / `/api/audit` | 组织、成员、待办、消息、审计 |
| `POST /api/miniprogram/login` | 小程序登录（共用同一用户与租户模型） |

## 与需求文档的对应关系

- **W-V1.0**：§2 信息架构（一级菜单 + 抽屉 + 扩展域）、§3 全局能力（工作台、页签、导出、权限、审批、表单）、§4.1–4.8 全部模块、§6 角色矩阵、§7 非功能（色弱模式、水印、审计）均已落地。
- **M-V1.0**：§2 双视角首页、§3 通用能力（三方式登录、扫码、拍照、离线草稿、敏感字段脱敏）、§4 隐患/作业/检查/设备/培训/证书/一人一档/用品/责任书/访客等已落地核心页面与接口。
- **T-V1.0**：先模块化单体（Java 17 + Spring Boot 3 + MyBatis-Plus），租户与数据范围拦截在通用层，元数据驱动动态表单/列表，便于按包边界平滑拆分微服务。

## 待确认事项（沿用需求文档）

1. H/E/应急是否正式纳入 Web 一级菜单（当前以扩展域呈现，后端 `GET /api/meta/menus?hidden=oh-factor,...` 可隐藏）。
2. 重大隐患是否强制引用法规条款（当前 Web 与小程序表单在等级为「重大」时要求填写法规/判定依据）。
3. 审批流会签/或签混合与 CA 电子签：当前实现节点流转 + 四眼原则 + 图片签名+时间戳，接入 Flowable / 第三方 CA 可平滑扩展。
4. AI/OCR/视频分析：当前提供规则化知识库问答与「仅供参考」结果标注，生产环境按技术选型接入阿里云 OCR、Spring AI、萤石云与第三方算法平台。
