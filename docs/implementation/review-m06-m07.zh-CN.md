# M06/M07 代码审核记录（陈昊宗 2453197）

[English](review-m06-m07.md) · **简体中文**

审核范围：M06 投票（`backend/.../voting/`）、M07 排期编辑·时间与冲突·并发版本（`backend/.../itinerary/`、`shared/TripWriteGuard`、`shared/Idempotency`、`shared/Fingerprints`）。
验收场景：AC-12、13、40、41（M06）；AC-14~18、22~24、45~47、57、66、69、75（M07），共 19 项。
审核方式：AI 辅助静态审查（逐类阅读 + 对照验收场景验算）+ 人工复核 + API 动态实测（Docker Compose 部署）。

## 1. 验收场景对照结果

下表记录原始代码审查。勾选表示找到实现依据，动态测试范围见第 4、6 节。

| AC | 检查点 | 实现位置 | 静态审查 |
|---|---|---|---|
| AC-12 | 改票/重复提交不重复计数，未投名单与进度可见 | `VotingService.vote()` upsert；`build()` 汇总 missing | ✅ |
| AC-13 | 50%→75 分推荐；25%→100 分仍等待；零票无评分 | `VoteScorer.score()`（算术复核 150/2=75、100、null） | ✅ 有单测 |
| AC-40 | 80/60/40/30 分四档，均不强制排期 | `VoteScorer` 阈值 80/60/40；投票不写行程 | ✅ |
| AC-41 | 改票撤票更新票数等级，不自动移动/删除活动 | `VotingService` 仅写 ballot；无截止日期字段 | ✅ |
| AC-14 | 增/改/移除成功，票数保留，日视图有序含空白日 | `ItineraryService.add/edit/remove`；`items()` 按 startUtc 排序 | ✅ |
| AC-15 | 跨日允许、同日须确认、时间备注独立、拒绝跨旅行 | `ScheduleValidator.duplicates()` 同日 WARNING；`requireProposal()` 校验 tripId | ✅ |
| AC-16 | 与博物馆重叠三例均阻止并指出冲突项 | `ScheduleValidator` 扫描线 OVERLAP（算法完备性已验） | ✅ |
| AC-17 | 首尾相接允许、自身编辑允许、重叠拒绝 | `entries(tripId, excludeItemId)` 排除自身；`isBefore` 严格判断 | ✅ |
| AC-18 | 零时长/倒置/超范围/跨夜违规阻止 | `DURATION`/`RANGE`/`CROSS_NIGHT` 检查 + DB `CHECK (end_utc > start_utc)` | ✅ 双保险 |
| AC-22 | 同项仅一方成功、独立修改均成功、冲突新增最多一项 | `entity.rev != expectedVersion` + `TripWriteGuard` 悲观行锁 | ✅ |
| AC-23 | 拒绝过期发布，反向拒绝迟到编辑 | `PublicationService` planRev/reviewRev 双版本 OUTDATED | ✅ |
| AC-24 | 重启后各类状态一致 | Flyway 迁移 + MySQL 持久化 | ✅（动态复测待补） |
| AC-45 | 住宿豁免重叠、交通/其他可跨夜、均不得超范围 | `exemptFromOverlap()`/`allowsMidnight()`/RANGE | ✅ |
| AC-46 | 交通不足/确定闭馆提示可继续，缺路线分级估算，未知不判闭馆 | TRANSFER/HOURS 为 WARNING 级；`covers()` 未知返回 null 不告警 | ✅ |
| AC-47 | 历史含操作人/时间/对象/变动摘要/来源，无回滚 | `TripChangeEntity`（actor/happenedAt/target/before/after/source） | ✅ |
| AC-57 | 刷新后差异显示、重新编辑须再校验 | ETag=planRev；`edit()` 每次重跑 `validate()` | ✅ |
| AC-66 | 1/5/15/16km→15/30/60/90，缺坐标 30、同地 0、跨城 120 人工确认、未知未知 | `TransferEstimator.estimate()`（分档算术已复核） | ✅ 有单测 |
| AC-69 | 不存在时刻拒绝、重复时刻强制偏移、跨时区重叠阻止 | `TimePointResolver.resolve()` Q2 规则；UTC 重叠判断 | ✅ 有单测 |
| AC-75 | 竞争应用至多一成功、失败整体回退 | `TripWriteGuard` REQUIRES_NEW 事务 + 版本校验 | ✅ |

## 2. 发现的问题

### BUG-1｜幂等重放已删除条目导致 NPE 500（建议修复）

- **位置**：`ItineraryService.add()` 第 134–137 行 + `ItineraryViews.item()` 第 23 行
- **复现**：`POST /items`（带 Idempotency-Key）成功 → `DELETE /items/{id}` 删除该条目 → 客户端超时重试同一 Idempotency-Key
- **实际**：`idempotency.replay()` 返回原条目 id，`em.find()` 查已删除行返回 null，`ItineraryViews.item(null)` 解引用 NPE → 500。且该 key 的收据永久留存，后续重试持续 500
- **期望**：返回 404/410 或明确的业务错误，而非 500
- **影响**：并发/重试边界（AC-22/75 语义），低概率但真实可触发

### BUG-2｜DUPLICATE 警告 ID 撞车，勾选联动（IMP-023 残留）

- **位置**：`ScheduleValidator.duplicates()` 第 140 行，id 为 `"DUPLICATE-" + proposalId`
- **复现**：同一提案同日排入 3 次 → 3 条 DUPLICATE 警告共享同一 id → 面板勾选一项全部联动
- **实际**：与 IMP-023 修复前 `TRANSFER-new` 同模式缺陷；该修复只覆盖草稿新条目键（`new1`/`new2`），未覆盖 DUPLICATE 类
- **证据**：`ScheduleValidatorTest.sameDayRepeatIsAWarning` 仅测 2 次重复（1 条警告），未覆盖 3 次及以上
- **建议**：id 加序号（如 `DUPLICATE-<proposalId>-<n>`）或改用 itemIds 组合键

### 次要观察（不阻塞交付）

1. `ItineraryService.history()` `setMaxResults(200)`：变更超 200 条时历史视图截断（DB 仍保留）。AC-24 的"历史一致"在超大行程下有边界
2. `VotingResource.vote/withdraw` 未调 `lifecycle.refresh()`（`GET votes` 调了）：日期驱动的状态转换可能晚最多 5 分钟（sweep 周期）才生效
3. `BallotEntity` JPA 层未声明 `@UniqueConstraint(proposal_id, member_id)`（DB 层已有，Flyway 管 schema，实际安全）；建议补声明以防未来 JPA 建表

## 3. 单元测试证据

`mvn test`（backend 目录，JDK 25 / `-release 17`，Maven 3.9.16）：**Tests run: 45, Failures: 0, Errors: 0, Skipped: 0**，BUILD SUCCESS。

| 测试类 | 用例 | 结果 | 覆盖场景 |
|---|---|---|---|
| VoteScorerTest | 5 | ✅ | AC-13 阈值与等待态 |
| ScheduleValidatorTest | 11 | ✅ | AC-16/17/18/45/46 冲突与警告分级 |
| TimePointResolverTest | 5 | ✅ | AC-69 不存在时刻/重复时刻 |
| TransferEstimatorTest | 5 | ✅ | AC-66 分档估算 |
| DateMatcherTest | 5 | ✅ | 日期匹配（M04 交叉） |
| PlacesServiceTest / JavaPlannerTest / PlanCodecTest / PlanEvaluatorTest | 14 | ✅ | 其余模块交叉回归 |

## 4. 原始 API 测试（15/16）

Docker Compose 部署（MySQL 8.4 + Open Liberty + Nginx + Mailpit），Python 脚本调用 REST API 实测：

| 测试项 | 场景 | 结果 |
|---|---|---|
| 注册登录 | 3 账号注册、验证码、会话 | ✅ |
| 旅行与邀请 | 创建固定旅行并邀请两人 | ✅ |
| 提案 | 创建博物馆提案 | ✅ |
| AC-12 | 改票不重复计数（3人：Ada投、Ben改票、Chen不投） | ✅ 想去=2 未投=1 |
| AC-13 | 低参与率等待（1票/3人） | ✅ WAITING |
| AC-13 | 零票无评分 | ✅ score=None |
| AC-41 | 空行程投票后仍为空 | ✅ items=0 |
| AC-14 | 添加活动 | ✅ id=1 rev=1 |
| AC-14 | 编辑活动（改时间） | ✅ rev=2 |
| AC-16 | 重叠插入被拦截 | ✅ 409 |
| AC-17 | 首尾相接触发 DUPLICATE 需确认（AC-15 同日须确认机制） | ❌ 期望 201，实际 409 ACK_REQUIRED |
| AC-18 | 零时长被拦截 | ✅ 409 |
| AC-18 | 时间倒置被拦截 | ✅ 409 |
| AC-22 | 过期版本编辑被拒绝 | ✅ 412 |
| AC-47 | 历史记录含操作人和操作类型 | ✅ 3条记录 |
| AC-14 | 移除活动 | ✅ 204 |

**测试脚本**：`50625fb:test_m06_m07.py`（原始版本）。

## 5. 人工复核说明

以上结论由 AI 辅助生成，已人工核对关键算术（VoteScorer 阈值、TransferEstimator 分档）、并发语义（悲观锁 + REQUIRES_NEW）与边界条件（零时长/跨夜/夏令时）。单元测试 45/45 全过，API 动态实测 15/16 通过（AC-17 未按 AC-15 确认同日重复，脚本判定失败）。最终以人工复核结论为准。

## 6. 合并前复测 · 2026-12-28

在隔离副本合并 #1、#11 和 #12，用 JDK 17 打包 WAR 并通过 Docker Compose 启动独立环境。原脚本复现 15/16。修订后的 [API 脚本](../../test_m06_m07.py) 通过 16/16，包含准备步骤。AC-17 在同地安排首尾相接的同一提案，先核对唯一的重复警告，再确认并验证返回 201。AC-41 对已排期的低分提案改票和撤票，核对评分变化及条目保持不变。AC-47 核对操作人、类型、时间、来源、对象及变动。

合并版后端通过 60 项单元测试。另用真实 API 验证 #7 删除后重试返回 404，#8 同日安排三次返回三个独立警告 ID，仅确认一条仍被拒绝，全部确认后保存成功。

19 项场景仍需分别验收。AC-22 仅验证旧版本返回 412。并发编辑、发布竞争、重启后全量状态核对、竞争应用和故障回滚（AC-22、23、24、75）及 Testcontainers 集成测试仍待执行。
