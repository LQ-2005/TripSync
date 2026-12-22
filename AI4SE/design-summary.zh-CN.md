# 6.2 设计与规划

[English](design-summary.md) · **简体中文**

**设计已审核 · 2.1–2.9 及 2.11 · 2.10 暂缓**

我们请 Codex 对照 Jakarta EE 作业要求和已确认的协作规则比较技术方案。小组决定工程优先级，具体选型委托 Codex。评估各项的演示方式后，我们选定四项核心亮点和一项进阶目标。核心项包括规划 Agent 集成、综合测试、容器化和 API 文档。CI/CD 需要将可追溯的构建版本部署至测试环境并完成验证后才算完成。

设计将 Vue 客户端、运行在 Open Liberty 上的模块化 Jakarta EE 应用和 MySQL 数据库分开。在一次事务中核对最新行程、保存确认的变更并记录操作人。Agent 提出建议，成员必须预览确认，仅组织者可以发布。我们将产品中的 Agent 与开发过程中使用 AI 的实践分别记录。

Codex 对照课程清单检查方案，推演了并发新增及预览过期两种情形。前者揭示了仅靠条目版本的不足。设计现要求同一次旅行的最终校验与写入串行执行。四项文档检查均通过，覆盖 13 项技术决策、15 项功能、5 项质量需求、亮点优先级及中英文引用。应用测试和服务联调尚未进行。详细契约见下文。

小组评审九项架构决定，将首版范围收窄为电脑浏览器。每名成员在每次旅行中拥有独立私人会话，可主动分享固定快照，其他成员复制后各自调整。选择 Java 规则规划及距离分级估算，使外部服务失败时仍可基础规划。两条规划路径共用排期校验。

Codex 推演方案应用与发布时的并发变化，将需求更新至 75 个场景，分别渲染中英文九类 PlantUML 视图。7 项设计检查和 19 项需求检查均通过，覆盖引用、示例计算和模型结构。并发操作与外部服务故障仍需在应用中实测。

我们委托 Codex 集中起草模块契约、关系数据库、REST 接口、算法、规划工具、电脑端流程及仓库规范。设计检查将 75 个场景对应至 12 个模块，核对 SQL、接口和模型引用。离线原型用示例数据演示了方案过期、分享及发布。小组确认详细设计通过，采纳全部六项建议。

在 2.11 审核时，我们请 Codex 同步双语文档并归档。更新的场景覆盖城市引用、时间歧义、活跃统计、验证码限制、私人副本和规划预算，仍保留 75 个场景。五项详细设计检查通过，含新增的决定、规则和场景追溯。小组暂缓 2.10。本次通过的是设计，应用实测仍待开展。

| 证据 | 仓库路径 |
| --- | --- |
| 对话及决定 | [AI4SE/log.zh-CN.md](log.zh-CN.md) |
| 技术选型 | [docs/design/technology-stack.zh-CN.md](../docs/design/technology-stack.zh-CN.md) |
| 演示计划 | [docs/design/engineering-highlights.zh-CN.md](../docs/design/engineering-highlights.zh-CN.md) |
| 检查及结果 | [docs/design/check.py](../docs/design/check.py) · [docs/design/check-results.txt](../docs/design/check-results.txt) · [中文译本](../docs/design/check-results.zh-CN.txt) |
| 选型工作提交 | [850bd5db78a6a56edb7c5305255036d3ffcd942e](commits/850bd5db78a6a56edb7c5305255036d3ffcd942e.txt) |
| 架构与决策 | [总览](../docs/design/system-architecture.zh-CN.md) · [决策](../docs/design/architecture-decisions.zh-CN.md) · [模型与评审](../docs/design/architecture-review.zh-CN.md) |
| 架构工作提交 | [963a27fe3e062578093b86fcf7dc4b29afea3571](commits/963a27fe3e062578093b86fcf7dc4b29afea3571.txt) |
| 详细设计 | [评审](../docs/design/detailed-design.zh-CN.md) · [检查结果](../docs/design/detail-results.zh-CN.txt) · [be3c5a7b4df2b831c4901cd7c160926ffc74a660](commits/be3c5a7b4df2b831c4901cd7c160926ffc74a660.txt) |
| 设计审核 | [2.11](../docs/design/design-review.zh-CN.md) · [检查](../docs/design/review-results.zh-CN.txt) · [d3088190c0a31a556e9c70657f0d2d08e596d927](commits/d3088190c0a31a556e9c70657f0d2d08e596d927.txt) |
