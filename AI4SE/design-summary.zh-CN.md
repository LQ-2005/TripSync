# 6.2 设计与规划

[English](design-summary.md) · **简体中文**

**阶段性报告 · 技术选型**

我们请 Codex 对照 Jakarta EE 作业要求和已确认的协作规则比较技术方案。小组决定工程优先级，具体选型委托 Codex。评估各项的演示方式后，我们选定四项核心亮点和一项进阶目标。核心项包括规划 Agent 集成、综合测试、容器化和 API 文档。CI/CD 需要将可追溯的构建版本部署至测试环境并完成验证后才算完成。

设计将 Vue 客户端、运行在 Open Liberty 上的模块化 Jakarta EE 应用和 MySQL 数据库分开。在一次事务中核对最新行程、保存确认的变更并记录操作人。Agent 提出建议，成员必须预览确认，仅组织者可以发布。我们将产品中的 Agent 与开发过程中使用 AI 的实践分别记录。

Codex 对照课程清单检查方案，推演了并发新增及预览过期两种情形。前者揭示了仅靠条目版本的不足。设计现要求同一次旅行的最终校验与写入串行执行。四项文档检查均通过，覆盖 13 项技术决策、15 项功能、5 项质量需求、亮点优先级及中英文引用。应用测试和服务联调尚未进行。后续设计将细化模块接口、数据结构及业务边界。

| 证据 | 仓库路径 |
| --- | --- |
| 对话及决定 | [AI4SE/log.zh-CN.md](log.zh-CN.md) |
| 技术选型 | [docs/design/technology-stack.zh-CN.md](../docs/design/technology-stack.zh-CN.md) |
| 演示计划 | [docs/design/engineering-highlights.zh-CN.md](../docs/design/engineering-highlights.zh-CN.md) |
| 检查及结果 | [docs/design/check.py](../docs/design/check.py) · [docs/design/check-results.txt](../docs/design/check-results.txt) · [中文译本](../docs/design/check-results.zh-CN.txt) |
| 选型工作提交 | [850bd5db78a6a56edb7c5305255036d3ffcd942e](commits/850bd5db78a6a56edb7c5305255036d3ffcd942e.txt) |
