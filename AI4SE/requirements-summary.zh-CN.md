# 6.1 需求分析

[English](requirements-summary.md) · **简体中文**

我们希望用辅助规划工具帮助朋友们共同决定旅行安排。我们请 AI 细化构思、比较方案，并把讨论结论写成业务规则和验收场景。为聚焦多人协调，我们删去记账和结算，并将全员共享的编辑权与组织者的发布权分开。

我们逐项评审了 25 个业务问题，修订了初稿中必须等待全员回复的限制。成员可以把某天标为可以协调，组织者了解未回复情况后可二次确认暂定日期。未提交者不参与评分，明确表示无法参加的人则计入结果。

我们将辅助规划 Agent 纳入首版。成员可用自然语言查找地点，参考集体投票规划行程，单独调整某天并保留其他安排。每次 AI 修改均须预览和人工确认。遇到过期方案，应保留原要求重新生成，防止覆盖他人修改。每日地图、站内通知和评论纳入首版，PDF 导出视时间而定，天气联动暂缓。

我们通过追问和逐项决策核对未回复、撤票及 AI 预览期间他人编辑的处理。Codex 将结果映射到 15 项必做功能、5 项质量要求和 55 个必验场景。16 项文档与示例检查全部通过，包括五人日期匹配、50% 投票参与门槛和跨夜冲突示例。结果仅针对需求规格，后续还须针对实际应用测试。

| 证据 | 仓库路径 |
| --- | --- |
| 交互与决策 | [AI4SE/log.zh-CN.md](log.zh-CN.md) |
| 范围 | [docs/requirements/scope.zh-CN.md](../docs/requirements/scope.zh-CN.md) |
| 规格说明书 | [docs/requirements/SRS.zh-CN.md](../docs/requirements/SRS.zh-CN.md) |
| 业务规则 | [docs/requirements/business-rules.zh-CN.md](../docs/requirements/business-rules.zh-CN.md) |
| 验收标准 | [docs/requirements/acceptance.zh-CN.md](../docs/requirements/acceptance.zh-CN.md) |
| 评审记录 | [docs/requirements/review.zh-CN.md](../docs/requirements/review.zh-CN.md) |
| 检查与结果 | [docs/requirements/check.py](../docs/requirements/check.py) · [docs/requirements/check-results.zh-CN.txt](../docs/requirements/check-results.zh-CN.txt) |
| 初稿提交 | [d373375ff746b89e9747f4bf845438c6e558be59](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt) |
| 评审后提交 | [2a9830b739281c5b4f50bed418a19ae7951ce7ee](commits/2a9830b739281c5b4f50bed418a19ae7951ce7ee.txt) |

**后续修订。** 上文数量对应原始需求基线。[架构评审](../docs/design/architecture-review.zh-CN.md)调整电脑端范围并新增 AC-56 至 AC-75。修订及证据见[第 6.2 节](design-summary.zh-CN.md)。

**v1.2。** [设计审核](../docs/design/design-review.zh-CN.md)细化六个既有场景，保留全部 75 个编号。见[日志](log.zh-CN.md)中的 PLAN-008。
