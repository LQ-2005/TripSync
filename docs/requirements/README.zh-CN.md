# TripSync｜需求文档

[English](README.md) · **简体中文**

**CST3492 · 作业 B · 第一阶段 · v1.2**

25 项业务决定已记录，首版覆盖 15 项功能和 5 项质量要求，共 75 个必验场景。PDF 导出为可选增强，天气联动留待后续。本阶段仅定义需求和预期结果。

**v1.2 · 2026-12-23。** [设计评审](../design/design-review.zh-CN.md)记录 Q1–Q6 的通过结果。六个既有场景补充验收条件，保留原有 75 个场景和 25 条业务规则编号。

**v1.1 变更。** [系统总体架构](../design/system-architecture.zh-CN.md)按 AR-01 至 AR-09 细化原有 25 条规则。AC-25 改为电脑端验收，在原有 55 项基础上新增 AC-56 至 AC-75。[变更矩阵](../design/architecture-review.zh-CN.md)关联两个阶段。

| 文档 | 审核重点 |
| --- | --- |
| [首版范围](scope.zh-CN.md) | 纳入、可选与排除内容 |
| [需求规格说明书](SRS.zh-CN.md) | 角色、权限、六种状态与质量目标 |
| [业务规则](business-rules.zh-CN.md) | 按评审顺序查阅决定、评分与例外 |
| [验收标准](acceptance.zh-CN.md) | 示例数据与预期行为 |
| [评审追溯表](review.zh-CN.md) | 各决定对应的需求、验收编号及设计待定项 |
| [AI4SE 日志](../../AI4SE/log.zh-CN.md) · [报告草稿](../../AI4SE/requirements-summary.zh-CN.md) | 关键交互、取舍及 Git 证据 |

同目录维护中英文版本，任务和测试沿用相同编号。修改后运行 `python docs/requirements/check.py` 和 `python tools/check_bilingual.py`，并复核语义。
