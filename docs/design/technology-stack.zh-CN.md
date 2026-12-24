# TripSync｜技术选型

[English](technology-stack.md) · **简体中文**

**第二阶段 · 设计与规划 · 2026-12-22**

小组确认了四项核心工程亮点和一项进阶目标，委托 Codex 决定配套技术。本设计面向首版，应用、外部服务集成及部署均待实现和验证。

[需求规格](../requirements/SRS.zh-CN.md) · [业务规则](../requirements/business-rules.zh-CN.md) · [工程亮点](engineering-highlights.zh-CN.md) · [AI4SE 决策](../../AI4SE/log.zh-CN.md)

## 1. 一次行程修改如何生效

成员打开 Vue 客户端，要求把第二天安排得轻松一些。Nginx 把请求转给 Jakarta EE 应用。Java 从 MySQL 读取该成员有权查看的旅行数据，通过规划 Agent 生成候选方案。客户端展示差异。成员确认后，Java 重新检查最新排期并保存变更。发布仍由组织者另行操作。

| 层次 | 职责 | 边界 |
| --- | --- | --- |
| 浏览器 | Vue 展示日历、地图、投票、预览和审核界面。 | 不直接访问数据库，不持有服务端凭据。 |
| 服务端 | Nginx 提供静态文件，将 /api 转发给一个 Open Liberty 应用。 | Java 负责身份校验、业务规则及所有共享数据写入。 |
| 存储 | MySQL 保存业务数据和历史，私有数据卷保存上传图片。 | 私有资源只能通过应用授权操作获取。 |

## 2. 选型与取舍

### TS-01 · Java 平台

使用持续获得补丁的 JDK 17 和 Maven Wrapper 3.9.x，构建单个 WAR。在 Open Liberty 上使用 [Jakarta EE 10](https://openliberty.io/docs/latest/reference/feature/jakartaee-10.0.html)，按需启用 [MicroProfile 6.1](https://openliberty.io/docs/latest/reference/feature/microProfile-6.1.html) 的配置、REST 客户端及 OpenAPI 功能。使用 Jakarta REST、CDI、Validation、Persistence、Transactions、Security、Servlet 和 Mail。

作业明确指定 Jakarta EE 平台，这一组合便于直接展示课程要求。评估过工具生态成熟的 Spring Boot。再引入一套应用框架会重复配置，也会增加解释事务归属的难度。

### TS-02 · 模块化单体

前后端独立构建，Java 后端整体部署。按账户、旅行与成员、日期协商、提案与投票、行程与发布、辅助规划、通知、管理划分模块。各模块通过应用服务协作。REST 接口只处理请求和响应，日期排名与冲突检测等规则放入可独立测试的 Java 类。

移除成员时，可在一次事务中撤销访问权、清除选票并更新参与率。微服务会把这次操作拆到多个服务。首版暂缓分布式消息、Redis 和 WebSocket 基础设施。

### TS-03 · Web 客户端

用 Node.js 24 和 npm 构建，前端采用 Vue 3、TypeScript、Vite、Vue Router、Pinia 和 Axios。Element Plus 负责表单及对话框，FullCalendar 标准视图展示排期，Apache ECharts 展示投票对比及后台统计。同一个电脑端应用分别提供用户和管理员布局，日历配套列表视图。未保存输入与最新服务端数据分开保留，方便冲突后比较和重试。

### TS-04 · 数据库、迁移与并发写入

采用 MySQL 8.4 LTS、InnoDB、Connector/J、Liberty 托管数据源、Jakarta Persistence（JPA）及 JTA。成员关系和投票需要关系约束。旅行与成员、提案与投票人两组组合键分别唯一。应用启动前用 [Flyway 及其 MySQL 模块](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql) 执行版本化 SQL 迁移，关闭 JPA 自动重建表结构。

条目编辑使用乐观版本号。两个并发新增的重叠活动没有共同的条目版本可检查。排期写入在短事务中先锁定旅行行，再读取最新排期并检查冲突。完整方案、改期和发布比较整体版本。局部方案核对相关条目、相邻时间和依赖输入。外部调用放在事务之外。确认后的修改、历史和通知在同一事务内提交。

### TS-05 · 身份认证与权限

针对单一同源浏览器客户端，采用 Jakarta Security 和服务端 HTTP 会话，替代初步建议的 JWT。退出时立即使会话失效，登录时更新会话 ID。通过 HTTPS 使用带 Secure、HttpOnly 和 SameSite 属性的 Cookie，变更数据的请求校验 CSRF 令牌。用持续维护的 Argon2id 库保存加盐密码哈希。

每次受保护操作均检查账户状态、旅行限制、当前成员身份、角色、资源归属及旅行状态。仅有管理员身份无权查看私人行程。参考 OWASP 的[会话](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)与 [CSRF](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html) 指南。

### TS-06 · 辅助规划 Agent

采用 [LangChain4j](https://docs.langchain4j.dev/get-started/) 的 [OpenAI 集成](https://docs.langchain4j.dev/integrations/language-models/open-ai/)，首选 [GPT-5 mini](https://developers.openai.com/api/docs/models/gpt-5-mini) 联调。模型名通过外部配置指定。用 Java 适配器隔离调用，测试可注入固定响应，无须付费请求。接入后先验证工具调用和结构化输出。

1. 由 Java 计算日期匹配、投票评分及排期约束。仅发送允许使用的规划输入，使用活动标识和汇总偏好。模型请求不含姓名、邮箱、凭据及外部服务原始响应。
2. 工具仅开放授权读取。按成员和旅行隔离多轮对话。校验候选条目、调整范围及引用。通过地点服务核实推荐地点，标注未知信息。展示新增、移动、移除和保留项。
3. 必须由成员明确确认。关键依赖过期时保留要求并重新生成预览。仅偏好变化则提示复核。接纳的新地点在应用排期的同一事务中创建零票提案。失败、放弃或过期的预览不改变共享数据。Agent 无权发布。

### TS-07 · 地点、地图与路线

国内演示选用高德开放平台 Web 服务 API：搜索 POI 2.0（`/v5/place/text`）用于地点搜索，驾车路径规划（`/v3/direction/driving`）用于路线时间估算，由后端适配器封装；服务端密钥仅保存在后端，通过环境变量配置。地图透镜在配置了高德 Web端（JS API）密钥时加载高德 JS API 2.0 底图并绘制编号停靠点与连线，未配置或加载失败时退回相对位置示意图；浏览器端 JS API 密钥与安全密钥在构建时通过 `VITE_AMAP_JS_KEY` / `VITE_AMAP_JS_SECURITY` 注入，与后端 Web 服务密钥分开。实地演示前核查网络、配额、署名和允许的数据用途。可重复测试使用合成数据。

用户自行填写的内容与外部地点 ID 分开保存。地点搜索返回的经纬度采用 GCJ-02，与手动填写内容分开记录；按需获取外部详情，遵守高德开放平台[服务条款](https://lbs.amap.com/home/terms)与配额限制。服务故障时保留手动填写和有序列表。未知营业时间保持未知。不同地点缺失路线时，按距离和城市分级提示，无法判断时请用户人工核实。

### TS-08 · 邮件和站内通知

通过 Jakarta Mail 使用 SMTP，本地用 Mailpit 收信，实际发送使用可配置的 SMTP 中继。使用 Jakarta Concurrency 托管邮件任务。一次性验证码绑定邮箱和用途，设置过期时间及频率限制，失败允许重试。发送失败不能激活账户。站内通知存入 MySQL，通过轮询刷新，跳转时重新检查访问权。

### TS-09 · 图片存储

用户头像、旅行封面和提案封面存入私有 Docker 数据卷，生成的文件 ID 及归属信息保存在 MySQL。限制大小，解码校验图片内容，读取时检查权限。用 Java 接口封装存储，后续多实例部署时可以替换为对象存储。

### TS-10 · 接口契约

REST/JSON 接口统一使用 /api/v1。通过 [MicroProfile OpenAPI 3.1](https://openliberty.io/docs/latest/reference/feature/mpOpenAPI-3.1.html) 记录操作、认证、角色、参数、示例及错误响应。开发和演示使用 Liberty 的 /openapi 与交互页面 /openapi/ui。说明如何取得会话及 CSRF 令牌。接口契约区分权限拒绝、版本过期与校验失败。

### TS-11 · 测试验证

JUnit 5 与 Mockito 验证 Java 逻辑和外部服务故障，Testcontainers 搭配 MySQL 验证事务及并发写入，JaCoCo 统计 Java 覆盖率，Vitest 验证前端逻辑，Playwright 验证浏览器流程。结果关联 [75 个必验场景](../requirements/acceptance.zh-CN.md)。视觉效果和真实服务保留人工检查。PDF 导出仍为可选项。

### TS-12 · 构建与部署

用 Dockerfile 分别打包带前端产物的 Nginx 和带 WAR 的 Open Liberty。[Docker Compose](https://docs.docker.com/compose/how-tos/startup-order/) 启动 MySQL，数据库就绪后执行迁移，迁移成功后启动应用。数据库和上传文件使用独立的持久卷。凭据不进入 Git 或镜像。首次可复现构建时锁定工具、依赖和镜像的具体版本。

交付选用 GitHub Actions。拉取请求触发检查，获准发布的版本将镜像按版本推送至 GitHub Container Registry，使用同一批镜像部署到隔离测试环境并记录冒烟测试。镜像仓库和环境权限尚未验证。

### TS-13 · 工程亮点

将 EH-01 至 EH-04 作为核心项，EH-05 作为进阶项。[演示与证据计划](engineering-highlights.zh-CN.md)规定各项完成依据。仅在本地事务中使用 JTA 不单列为事务协调亮点。

## 3. 需求与技术决策对应关系

[评审追溯表](../requirements/review.zh-CN.md)将下列需求关联到业务规则和验收场景。运行平台和交付方式适用于所有功能。

| 能力 | 需求 | 主要决策 |
| --- | --- | --- |
| 账户及个人资料 | FR-01, FR-02 | TS-05, TS-08, TS-09 |
| 旅行、邀请及角色 | FR-03, FR-04, NFR-01 | TS-02, TS-04, TS-05 |
| 日期协商、提案及投票 | FR-05, FR-06, FR-07 | TS-02, TS-03, TS-04, TS-06, TS-07 |
| 排期、校验及发布 | FR-08, FR-09, FR-12, NFR-02 | TS-04, TS-05, TS-07, TS-10, TS-11 |
| 评论和通知 | FR-10, FR-11 | TS-02, TS-05, TS-08 |
| 管理后台 | FR-13 | TS-03, TS-05 |
| 每日地图及规划 Agent | FR-14, FR-15 | TS-03, TS-06, TS-07 |
| 持久化及可用性、响应建议目标 | NFR-03, NFR-04, NFR-05 | TS-03, TS-04, TS-09, TS-11, TS-12 |

## 4. 后续需要细化或试验的事项

- **技术试验。** 用选定功能启动 Liberty，在空 MySQL 数据库执行迁移，登录并调用一个有文档的写接口。再用获授权的测试账户分别验证真实模型、地点与路线查询及邮件发送。确定现场演示方式前，核实演示环境的可用性和费用。
- **详细设计。** [架构决策](architecture-decisions.zh-CN.md)明确时区、备用估算、任务归属和并发变更。[评审记录](../requirements/review.zh-CN.md)记录已确认细则及待实测事项。
