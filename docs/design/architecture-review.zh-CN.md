# TripSync｜架构评审与模型索引

[English](architecture-review.md) · **简体中文**

[总体架构](system-architecture.zh-CN.md) · [架构决策](architecture-decisions.zh-CN.md) · [需求 v1.2](../requirements/README.zh-CN.md) · [验收场景](../requirements/acceptance.zh-CN.md) · [AI4SE](../../AI4SE/log.zh-CN.md)

## 1. 架构评审引入的 v1.1 变更

保留原有 25 条业务编号和 15 项必做功能。AC-25 改为电脑窗口验收。新增 20 个场景，共 75 个必验场景，PDF 导出仍为可选项。原有映射见[完整追溯表](../requirements/review.zh-CN.md)。

| 编号 | 决定 | 规则 | 重点需求 | 场景 | 模型 |
| --- | --- | --- | --- | --- | --- |
| AR-01 | 双布局 | BR-01, BR-04 | FR-13, NFR-01 | AC-21, AC-56 | D01, D02 |
| AR-02 | 电脑端范围 | BR-21, BR-23 | NFR-04 | AC-25 | D02 |
| AR-03 | 轮询与编辑 | BR-22 | NFR-02 | AC-22, AC-57 | D02, D06 |
| AR-04 | 上下文与卡片 | BR-19 | FR-15 | AC-42, AC-58 | D04, D06 |
| AR-05 | 后台任务 | BR-19, BR-25 | FR-11, FR-15 | AC-59, AC-60, AC-61 | D06, D08 |
| AR-06 | 私人与共享方案 | BR-07, BR-19, BR-22, BR-25 | FR-15, NFR-01, NFR-03 | AC-62, AC-63, AC-64 | D01, D08 |
| AR-07 | 故障降级 | BR-02, BR-14, BR-15, BR-17, BR-19, BR-21, BR-25 | FR-01, FR-06, FR-09, FR-14, FR-15 | AC-53, AC-65, AC-66, AC-67, AC-68 | D03, D05, D06 |
| AR-08 | 时区与过期 | BR-05, BR-09, BR-21, BR-24 | FR-03, FR-09 | AC-69, AC-70, AC-71 | D09 |
| AR-09 | 并发变更 | BR-17, BR-18, BR-19, BR-22, BR-23 | NFR-02, FR-12, FR-15 | AC-22, AC-23, AC-72, AC-73, AC-74, AC-75 | D06, D07, D08 |

## 2. PlantUML 模型目录

| 视图 | 可编辑源文件 | 预览 |
| --- | --- | --- |
| D01 系统上下文 | [01-context.zh-CN.puml](diagrams/01-context.zh-CN.puml) | [SVG](diagrams/01-context.zh-CN.svg) |
| D02 应用容器与职责 | [02-containers.zh-CN.puml](diagrams/02-containers.zh-CN.puml) | [SVG](diagrams/02-containers.zh-CN.svg) |
| D03 后端分层 | [03-layers.zh-CN.puml](diagrams/03-layers.zh-CN.puml) | [SVG](diagrams/03-layers.zh-CN.svg) |
| D04 业务模块依赖 | [04-modules.zh-CN.puml](diagrams/04-modules.zh-CN.puml) | [SVG](diagrams/04-modules.zh-CN.svg) |
| D05 部署拓扑 | [05-deployment.zh-CN.puml](diagrams/05-deployment.zh-CN.puml) | [SVG](diagrams/05-deployment.zh-CN.svg) |
| D06 规划、预览与提交 | [06-planning.zh-CN.puml](diagrams/06-planning.zh-CN.puml) | [SVG](diagrams/06-planning.zh-CN.svg) |
| D07 并发变更下的发布审核 | [07-publication.zh-CN.puml](diagrams/07-publication.zh-CN.puml) | [SVG](diagrams/07-publication.zh-CN.svg) |
| D08 任务与候选方案生命周期 | [08-planning-states.zh-CN.puml](diagrams/08-planning-states.zh-CN.puml) | [SVG](diagrams/08-planning-states.zh-CN.svg) |
| D09 旅行生命周期 | [09-trip-states.zh-CN.puml](diagrams/09-trip-states.zh-CN.puml) | [SVG](diagrams/09-trip-states.zh-CN.svg) |

每次同步编辑同一视图的两份 .puml 文件。SVG 仅为生成的预览。在仓库根目录将 PLANTUML_JAR 环境变量指向本地 PlantUML JAR。本次渲染使用 1.2025.4、Java 17 和微软雅黑。

~~~powershell
java -jar $env:PLANTUML_JAR -charset UTF-8 -failfast2 -nometadata -tsvg "docs/design/diagrams/*.puml"
python docs/design/check.py
python docs/requirements/check.py
python tools/check_bilingual.py
~~~

## 3. 评审边界

[设计检查译本](check-results.zh-CN.txt)及[原始输出](check-results.txt)核对引用、模型配对和结构。[需求检查](../requirements/check-results.zh-CN.txt)覆盖规则矩阵及示例计算。开发后仍需实测后台任务、事务竞争、电脑端界面及服务集成。[2.11 评审](design-review.zh-CN.md)列出已通过的详细设计和 v1.2 补充内容。
