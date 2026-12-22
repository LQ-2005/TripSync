# 2.3 · 模块与组件设计

[English](components.md) · **简体中文**

**已通过 · 2026-12-23 · [详细设计总览](detailed-design.zh-CN.md)**

![D10 服务契约与写入归属](diagrams/10-components.zh-CN.svg)

[编辑 PlantUML 源文件](diagrams/10-components.zh-CN.puml)

## 1. WAR 内部的服务契约

REST 接口调用所属模块的应用服务。下列签名为设计名称。认证上下文单独传递，使用不可变输入，返回视图对象，不暴露持久化实体。对外边界见[操作目录](api.zh-CN.md)。

| 模块 | 代表性服务 | 依赖及保证 |
| --- | --- | --- |
| M01 | AccountService.verify(email, purpose, code) → Account | 验证码按用途消费一次，保存身份并更新会话。邮件失败仍待验证。 |
| M02 | TripService.shift(Range, revision) → Impact | 联合 M04、M07 预览，确认后原子变更日期、条目和历史。 |
| M03 | MembershipService.transfer(memberId) → Trip | 校验同一旅行内有效成员，替换唯一组织者引用。 |
| M04 | MatchingService.rank(days, replies) → Matches | M03 提供有效成员，M02 重算后才确定日期。 |
| M05 | ProposalService.change(input, version) → Proposal | 核对 M07 引用，经 M11 查询，核心变更确认后重置 M06 选票。 |
| M06 | VotingService.cast(proposalId, choice) → Votes | M03、M05 提供成员与提案，仅更新本人的票。 |
| M07 | ItineraryService.apply(candidate, version) → Itinerary | 应用层协调器取得不可变候选，复核 M03、M05、M11 输入。经 TripWriteGuard 写入。 |
| M08 | PlanningService.submit(Plan) → Job | 受限查询 M04–M07、M11，保存私人结果并通过 M10 通知。 |
| M09 | PublicationService.publish(Publish) → Trip | 汇总 M06 风险与 M07 校验，通过 M02 变更旅行状态。 |
| M10 | CollaborationService.notify(event) → recipients | 筛选接收者，通知随原事务保存。打开时重新鉴权。 |
| M11 | GeographyService.estimate(Route) → Estimate | 隔离外部调用，返回来源、不确定性和人工确认标记。 |
| M12 | AdminService.restrict(target, reason) → Audit | 通过 M01 或 M02 变更限制，记录操作者，仅查询汇总视图。 |

## 2. 跨模块写入

TripWriteGuard 开启短 JTA 事务，先锁旅行并读取最新状态。相关成员、提案、条目按稳定 ID 顺序获取。所有影响同一旅行约束的命令遵循此流程，包括投票、反馈和成员变化。规则校验、变更、版本递增、审计和通知同成同败。路线估算在加锁前取得，锁内复核输入引用，不匹配则释放并刷新。锁内不调用外部服务。

通过用例协调器调用模块校验和命令，避免循环写入。例如退出时 M03 撤权、M04 删除空闲记录、M06 删除选票、M08 关闭任务访问，保留 M05 提案和 M07 历史，读取时重算分数。延迟任务也须复核账户及旅行限制。

## 3. 验收主责

每个既有[验收场景](../requirements/acceptance.zh-CN.md)指定一个跟踪模块，跨模块用例需覆盖所有协作服务。此表仅标明模块职责。2.10 暂缓。

| 模块 | 主要需求 | 场景 |
| --- | --- | --- |
| M01 | FR-01, FR-02, NFR-01 | AC-01, AC-02, AC-21, AC-27, AC-28, AC-56, AC-64, AC-68 |
| M02 | FR-03, NFR-05 | AC-03, AC-04, AC-26, AC-33, AC-34, AC-35, AC-52, AC-70, AC-71 |
| M03 | FR-04 | AC-05, AC-06, AC-30, AC-31, AC-32 |
| M04 | FR-05 | AC-07, AC-08, AC-09, AC-10, AC-36 |
| M05 | FR-06 | AC-11, AC-38, AC-39, AC-67 |
| M06 | FR-07 | AC-12, AC-13, AC-40, AC-41 |
| M07 | FR-08, FR-09, NFR-02, NFR-03 | AC-14, AC-15, AC-16, AC-17, AC-18, AC-22, AC-23, AC-24, AC-45, AC-46, AC-47, AC-57, AC-66, AC-69, AC-75 |
| M08 | FR-15, NFR-03 | AC-37, AC-42, AC-43, AC-44, AC-58, AC-59, AC-61, AC-62, AC-63, AC-65, AC-72, AC-73 |
| M09 | FR-12, NFR-04 | AC-19, AC-20, AC-25, AC-48, AC-49, AC-50, AC-51, AC-74 |
| M10 | FR-10, FR-11 | AC-54, AC-55, AC-60 |
| M11 | FR-14 | AC-53 |
| M12 | FR-13 | AC-29 |
