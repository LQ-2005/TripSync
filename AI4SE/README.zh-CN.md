# TripSync 的 AI4SE 记录指南

[English](README.md) · **简体中文**

全组共用 [中文日志](log.zh-CN.md)。五个阶段各有一个标题，按实际工作顺序追加条目。每次 AI 对需求、设计、代码、测试或交付有重要影响时，用文末模板记一条。可将同一任务的多轮追问合在一条中，保留先后顺序。

只保留会影响需求、方案或验证结果的关键对话。省略一般性咨询、进度询问和重复确认。把组内讨论作为背景概述，直接引语仅使用可核对的对话原文。

## 第一阶段归档

[需求文档](../docs/requirements/README.zh-CN.md)已同步 25 项决定。REQ-001 至 REQ-002 对应初稿，REQ-003 至 REQ-009 对应本次评审。两次工作提交均已导出。查阅[评审追溯表](../docs/requirements/review.zh-CN.md)和[报告第 6.1 节](requirements-summary.zh-CN.md)。后续小组实测需另记实际参与者、日期和结果。

## 设计审核完成 · 2.10 暂缓

PLAN-001 和 PLAN-002 记录[技术选型](../docs/design/technology-stack.zh-CN.md)和 [4+1 方案](../docs/design/engineering-highlights.zh-CN.md)。参见[第 6.2 节草稿](design-summary.zh-CN.md)。运行 `python docs/design/check.py` 和 `python tools/check_bilingual.py` 核对引用及双语文件。详细设计引用用 `python docs/design/check_detail.py` 检查。

PLAN-003 至 PLAN-006 记录[架构评审及 PlantUML 模型目录](../docs/design/architecture-review.zh-CN.md)。需求 v1.1 保留原有场景编号并增加 20 项。复核新版需求时还需执行 `python docs/requirements/check.py`。

PLAN-007 记录[详细设计](../docs/design/detailed-design.zh-CN.md)的起草，PLAN-008 记录 Q1–Q6 通过及 [2.11 评审](../docs/design/design-review.zh-CN.md)。2.10 暂缓。证据汇总见[第 6.2 节](design-summary.zh-CN.md)。

## 以后如何保存证据

1. 将相关工作和验证结果提交到 Git，核对本次提交包含的文件。
2. 确认 HEAD 指向要引用的工作提交。如果已经有更新的提交，用实际要引用的 ID 替代 HEAD。以下命令在仓库根目录的 PowerShell 中运行。

~~~powershell
$commit = git rev-parse HEAD
New-Item -ItemType Directory -Force -Path AI4SE/commits | Out-Null
git show --format="commit %H%n%s" --patch --output="AI4SE/commits/$commit.txt" $commit
Write-Output $commit
~~~

3. 打开导出文件检查内容，删除对话摘录和证据里的密钥、个人信息等敏感内容。如有脱敏，标明处理位置。复制真实提交 ID 和导出文件路径到日志，后续再提交这两项。无需为了写入 ID 修改原提交。不要把导出文件本身的存档提交再当作同一条工作的引用。

## 各阶段可以保留什么

| 阶段 | 工作成果示例 | 组员如何验证 |
|---|---|---|
| 需求 | 项目范围、验收条件 | 逐项对照团队决策和用户场景 |
| 设计与规划 | 数据表、API、权限表 | 用两位成员投票和其中一人改票的例子检查设计 |
| 实现 | 投票接口代码 | 记录调用前后的数据及接口响应 |
| 测试与审查 | 冲突检测用例、缺陷修复 | 保存测试输出和修复后复测结果 |
| 交付 | 部署说明、配置示例 | 从干净环境启动并完成一次核心操作，记录结果 |

## 最终提交前

英文报告第 6 章按五个阶段分别写小节，每节包括目标、指示 AI 执行的步骤、团队产出、检查方法和实际结果、证据路径及至少一个相关 Git 提交 ID。用简短摘要连接日志和证据。每个引用的提交都要在源码目录附上对应改动。已有文件按路径引用即可。解压最终 ZIP 后检查所有引用是否能找到。

## 双语维护

项目英文正式版与中文审核版同目录存放。用页首链接切换语言。新增或修改文档时同步两版，在仓库根目录运行 `python tools/check_bilingual.py`，再核对两版的实际含义。

## 通用条目模板

### [条目编号]｜[任务简称]

**日期、记录人和 AI 工具**　[…]

**目标**　[…]

**相关需求或任务单**　[…]

#### 关键对话（按发生顺序）

1. **用户提问**　[脱敏后的原文摘录]

   **AI 回复**　[相关原文摘录]

2. **后续指令**　[…]

   **AI 回复**　[…]

#### 团队决策与理由

- 接受、修改或拒绝　[针对哪项建议？为什么？最终改了什么？]

#### 成果与验证

- 成果　[仓库相对路径或链接]
- 检查　[检查人、步骤或命令、输入与预期结果]
- 实际结果　[观察到的结果、遗留问题和复测情况]
- 证据　[评审记录、测试输出或其他证据的链接]
- 相关工作提交　[真实 Git 提交 ID]
- 已保存的改动　[导出文件的链接]
