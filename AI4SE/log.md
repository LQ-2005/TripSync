# TripSync | AI4SE exchange and decision log

**English** · [简体中文](log.zh-CN.md)

## 1. Requirements

### REQ-001 | From a planning assistant to group travel decisions

**Team rationale (retrospective)** — We wanted an original project with distinct user roles and enough business rules to make collaboration meaningful. Our group identified a planning agent as a promising direction and asked AI to develop the idea into a concrete use case.

**AI proposal** — For a group trip, AI suggested that friends propose places, vote on activities, build an itinerary and split expenses.

> **AI excerpt** — “例如五个朋友准备去日本旅游，每个人都可以添加想去的景点，通过投票确定行程，旅行过程中记录共同支出，最后自动计算每个人需要支付多少钱。”

**Team review and feedback** — We decided that coordinating dates and preferences already gave the group a meaningful planning problem. Tracking individual purchases and calculating each traveller’s share would expand the scope. We kept travel planning and dropped the financial features.

> **Team feedback** — “讨论下来我们觉得TripSync比较合适，但是考虑到复杂度我们希望去掉关于记账和费用结算的部分”
>
> **Revised AI suggestion** — “建议把共同时间匹配、民主投票决策、行程冲突检测作为三个核心特色。”

**Scope history** — The first draft deferred in-app AI (FR-15). Reviews BR-14 and BR-19 brought suggestions and the planning agent into release 1. Accounting and settlement (FR-17, FR-18) remain excluded. See the [scope register](../docs/requirements/scope.md).

### REQ-002 | First-release features and collaboration rights

**Team decision** — AI initially assigned itinerary editing to the organiser. We retained all three planning features and separated collaborative editing from final publication.

> **AI** — “首版是否纳入这三项特色功能？”
>
> **Team** — “三项都做，包含共同日期匹配、活动投票、行程冲突检测”
>
> **AI** — “首版由谁编辑和发布最终行程？”
>
> **Team** — “全体成员可编辑，只有组织者能发布”
>
> **AI excerpt** — “多人编辑容易出现旧页面覆盖新修改的问题，我会把它写成可验证的验收场景，也检查发布时能否避免误发旧版本。”

**Outcome and check** — The [specification](../docs/requirements/SRS.md) assigns date matching, voting and conflict detection to FR-05, FR-07 and FR-09 respectively. Members can edit one another’s items (FR-08). Only the organiser can publish (FR-12).

[Cases](../docs/requirements/acceptance.md) AC-14 and AC-19 distinguish editing from publication. AC-22 and AC-23 cover conflicting saves and stale publication. The following excerpts are grouped in review order.

### REQ-003 · Accounts and platform boundaries · BR-01–BR-04

**Team instruction** — “先把需要我们确认的业务规则列出来，我们逐条讨论”

**AI** — “你们最初希望系统具有多种用户角色，而系统管理员属于平台级角色，旅行组织者和普通成员属于旅行级角色。”

**Team** — “采取方案b，感觉没有必要多出旅行协同组织者这样的角色” · “使用邮箱注册和邮箱验证码的方式会更完整并且相对简洁” · “就常规个人中心就行”

**Decision and check.** Keep one organiser per trip, email verification and a standard profile. Add management charts but defer complaints and appeals to avoid enlarging the admin module. AC-21 separates administrative powers from private trip access. AC-27 through AC-29 cover recovery, profile and platform controls.

### REQ-004 · Membership and trip ownership · BR-05–BR-09

**AI** — “两种模式同时支持”

**Team decisions in order** — “日期支持固定和协商两种模式，目的地采取方案B，支持多个城市就行” · “邀请码和邀请链接就够了，邮箱邀请可以作为后续拓展功能”

**AI** — “否则组织者刚刚移除某个成员，该成员仍然可以通过之前的邀请码重新加入，移除功能就失去了实际意义。”

**Team** — “被移除的成员需要组织者解除限制后才能重新加入” · “直接转让加二次确认就行了，没必要增加双方确认的复杂度”

**AI** — “建议以**是否曾经有其他成员加入**作为允许删除的判断条件。”

**Team** — “区分删除和取消旅行，当前版本暂不支持恢复，可以作为后续拓展方向”

**Decision and check.** Fixed trips need invitations even after dates are set. AC-06 tests that dependency. AC-30 to AC-33 distinguish leaving from removal, verify a single owner after transfer and prevent deletion by removing all other members.

### REQ-005 · Recommendations with incomplete replies · BR-10–BR-13

**Team** — “增加一个可以协调的状态更符合实际情况，也能让日期匹配这个功能更有特色”

**AI** — “未提交的成员不参与当前匹配计算，也不会被系统默认视为有空或没空。”

**Team** — “实时生成推荐结果，最终由组织者决定是否提前确定日期，这样更加灵活，也不会因为个别成员迟迟未提交而影响整个旅行规划的进度”

**AI** — “优先按照推荐等级排序，同一等级内按照匹配度排序，匹配度相同时优先选择开始日期较早的区间。”

**Team** — “智能调整建议也加上，这样更能体现辅助规划的特色，最终还是由组织者决定，部分成员无法参加时需要二次确认” · “新增成员和修改日期都采用方案B，重新开启日期协商功能当前版本暂不需要”

**Decision and check.** Replaced the all-members gate with provisional recommendations. The five-person fixture ranks 3–5 June first with 80 points. AC-08 separates pending from unavailable. AC-35 checks that a date shift preserves relative days and returns excess items when shortening a trip.

### REQ-006 · Place discovery and member preferences · BR-14–BR-18

**Team correction** — “我觉得需要智能获取景点信息，毕竟辅助规划是我们的创新性之一”

**AI** — “用户可以修改自动填充的内容，确认后再发布活动提案。”

**Team** — “采用方案C2，保留七种活动分类和详细提案字段，同时支持手动创建和智能创建两种方式，自然语言推荐更能体现我们辅助规划Agent的创新性”

**AI** — “如果继续保留原来的五票，就无法准确反映成员的真实意见。”

**Team** — “修改核心信息需要重置投票，已经加入行程的提案需要先移出行程才能删除或修改核心信息” · “实名公开投票就行，方便成员之间沟通协调” · “投票发生变化时只需要更新评分和提示，不要自动修改已有行程” · “允许成员随时修改和撤销投票，不限制次数”

**Decision and check.** The team promoted FR-15 to core scope. Manual entry remains available. AC-37 through AC-41 cover grounded lookup, duplicate warnings, vote protection and thresholds. A single positive ballot out of four gives a provisional 100 but no recommendation.

### REQ-007 · AI planning and concurrent edits · BR-19–BR-22

**AI** — “AI 生成一份独立的候选行程，让用户先查看修改内容。”

**Team** — “所有成员都可以生成和应用AI方案，但是必须经过用户预览和确认，不能直接修改已有行程” · “一个活动提案可以对应多个独立的行程条目，共享活动信息和投票结果” · “住宿不参与普通时间冲突检测”

**AI** — “如果直接应用旧方案，Bob 刚刚添加的景点可能会被覆盖。”

**Team** — “采用乐观锁和B3混合版本控制，过期的AI方案不能直接应用，保留原有规划要求重新生成，增加轻量级操作历史”

**Decision and check.** Preserve the human decision point for both full and partial plans. AC-42 to AC-47 cover scope, preview, stale versions, overnight transport, fallback travel buffers and attribution. The example calculation distinguishes an overnight train from accommodation. No model or routing service was called during this review.

### REQ-008 · Publication and changes during travel · BR-23–BR-24

**AI** — “成员在排期阶段随时可以确认当前版本。”

**Team** — “不强制全员确认，行程发生实质性修改后需要重新确认，增加统一的发布前检查页面，支持主动调用AI进行整体优化”

**AI** — “系统不自动发布未经组织者确认的行程。”

**Team** — “采用六种正式状态，允许组织者在出发前重新开启编辑，旅行中只能调整尚未开始的活动，支持AI局部优化，不需要重新发布，根据旅行日期自动转换状态，未发布且超过结束日期的旅行增加已过期标签，保留历史数据”

**Decision and check.** Separating feedback from publication avoids an approval bottleneck. AC-48 to AC-52 distinguish reopening before departure from direct future-only changes during travel and separate expiry from successful completion.

### REQ-009 · Release boundary · BR-25

**AI** — “天气服务存在预报时间范围、外部接口可用性以及数据准确性等问题。”

**Team** — “地图可视化、站内通知和轻量级活动评论纳入首版，PDF导出时间充足再实现，天气辅助规划作为后续拓展方向。”

**Decision and check.** The three features support existing places, collaboration and discussion. AC-53 to AC-55 cover them. OPT-01 is conditional so the PDF enhancement cannot block acceptance.

### Stage evidence

- REQ-001–REQ-002 · Initial requirements · [d373375ff746b89e9747f4bf845438c6e558be59](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt)
- REQ-003–REQ-009 · Reviewed baseline · [2a9830b739281c5b4f50bed418a19ae7951ce7ee](commits/2a9830b739281c5b4f50bed418a19ae7951ce7ee.txt)
- [Rules](../docs/requirements/business-rules.md) · [Review index](../docs/requirements/review.md) · [Recorded checks](../docs/requirements/check-results.txt) · [Report section 6.1](requirements-summary.md)

The team reviewed the options in conversation. Codex ran 16 document and example checks and compared the language pairs. The 55 required cases describe future application checks. No completed application test or separate group rehearsal is claimed.

## 2. Design and planning

### PLAN-001 · Choosing the platform · 2026-12-22

**Team** — “接下来我们进入第二阶段，先讨论技术栈的选型，结合老师的作业要求和我们目前确定的功能需求，看看采用什么技术栈比较合适”

**AI proposal** — Codex compared a standard Jakarta EE application, Spring Boot and Jakarta EE with MicroProfile. It proposed a separate Vue client and a modular Java application, then grouped the choices into 13 decisions.

**AI excerpt (option C, Jakarta EE with MicroProfile)** — “我目前倾向于**方案 C**”

**Team follow-up** — “这部分你决定就行，主要让我确认一下工程亮点是不是符合要求”

**Decision** · The team delegated the stack and asked to review the assessment fit. Codex compared the proposed highlights against the ten categories in Assignment B before finalising the design.

### PLAN-002 · Prioritising demonstrable engineering work · 2026-12-22

**AI** — “我的建议是选择 4 项核心工程亮点，加上 1 项进阶工程亮点。”

**AI** — “如果最终只完成了自动构建和测试，我们会如实记录为 CI，不将其包装成完整的 CI/CD。”

**Team decision** — “同意，采用4+1方案，其他技术栈由你决定，现在统一更新第二阶段的中英文技术选型文档和AI4SE记录”

**Accepted** · EH-01 through EH-04 cover the product agent, testing, containerization and API documentation. Each supports an existing feature or delivery task. These four exceed the minimum of three. EH-05 adds CI/CD if time allows, with a test deployment and smoke test as completion evidence.

**Delegated choices and revisions** · Codex chose Jakarta EE 10 with Open Liberty and MicroProfile for direct course alignment. A single backend keeps related changes in one transaction. It revised the initial JWT suggestion to server-side sessions for immediate logout in the same-origin client. MySQL, LangChain4j, OpenAI and Google Maps are design choices. The team approved the priorities and delegated selection without individually reviewing the providers.

**Checks** · Codex traced simultaneous inserts in AC-22 and a stale agent preview in AC-44. Item versions alone cannot catch two new overlapping entries. The design adds a short transaction with a trip lock and fresh schedule check. Stale plans retain the instructions and require another preview. The bilingual checks cover document consistency. Runtime behaviour, costs, provider access and deployment remain unverified.

### Technology selection evidence

- PLAN-001–PLAN-002 · [Technology choices](../docs/design/technology-stack.md) · [Engineering highlights](../docs/design/engineering-highlights.md) · [Section 6.2 draft](design-summary.md)
- [Design checks](../docs/design/check.py) · [Recorded results](../docs/design/check-results.txt) · [Requirements review](../docs/requirements/review.md)
- [850bd5db78a6a56edb7c5305255036d3ffcd942e](commits/850bd5db78a6a56edb7c5305255036d3ffcd942e.txt)

### PLAN-003 · Desktop and collaboration · AR-01–AR-03

**Team** — “接下来我们进入2.2系统总体架构设计，先讨论一下整体架构应该怎么设计，有哪些问题需要我们确认、”

**AI** — “同一前端项目，独立管理后台布局”

**Team** — “同一个Vue项目，用户端和管理端采用独立的布局和路由，这样既能保证用户体验，也不会增加太多开发和维护成本”

**AI** — “用户端全面适配电脑、平板和手机。”

**Team revision** — “暂时只考虑电脑使用，因为我们短期开发时间有限并且开发资源有限”

**AI** — “只有检测到数据变化时，才获取对应的最新数据。”

**Team** — “版本检测加智能轮询和手动刷新就够了，既能保证多人协作的使用体验，也不会增加太多开发成本，WebSocket实时协同作为后续拓展方向”

**Outcome** · Separate routes preserve a common build. The team narrowed the device scope. Codex revised NFR-04 and AC-25 and added AC-56 and AC-57 for access and unsaved edits. Desktop sizes and polling intervals are proposed test settings.

### PLAN-004 · Assistant ownership · AR-04–AR-06

**AI** — “统一 AI 助手 + 业务页面快捷入口”

**Team** — “支持自动上下文感知和结构化交互卡片，单Agent加多工具调用就够了，没必要增加独立的全屏AI聊天页面”

**AI** — “简单任务直接返回结果，复杂任务在后台执行。”

**Team** — “支持主动取消和完成通知，同一成员在同一旅行中同时只能执行一个复杂规划任务，任务记录集成到AI侧边助手就行”

**AI** — “分享时生成一份固定的方案快照。”

**Team** — “采用私人持续会话加主动分享候选方案，其他成员可以复制后独立调整，这样既能保护个人隐私，也能体现多人协作规划的特色，公共方案投票和多会话管理作为后续拓展方向”

**Outcome** · AC-58 to AC-64 separate job completion from applying a candidate. A recipient can change a copy without seeing another member’s prompt or altering the original. Cancellation must suppress late output. The sidebar avoids a second management interface.

### PLAN-005 · Resilience and time · AR-07–AR-08

**AI** — “基础规划算法生成的结果必须明确标记来源，避免用户误认为是大模型生成的方案。”

**Team** — “增加基于Java规则的基础自动规划算法，交通时间根据距离和城市分级估算，这样既能保证系统的可靠性，也能体现我们自己的算法设计能力”

**AI** — “后台定时任务 + 请求时校验”

**Team** — “活动采用当地时间，跨时区交通独立设置出发和到达地点及时间，旅行主要时区默认采用第一个目的地城市的时区，状态自动转换采用方案C，未确定日期的旅行过期后允许组织者调整候选日期”

**Outcome** · AC-65 to AC-71 cover outages and time boundaries. Codex checked the distance tiers and recalculated 7 hours from the Tokyo and Bangkok example. The lifecycle still has six states.

### PLAN-006 · Concurrent changes and models · AR-09

**AI** — “局部规划只检查可能实际影响当前方案的数据。” · “只有在真正向数据库提交修改时，才进行短暂的事务保护和版本检查。”

**Team** — “采用上述推荐方案，现在根据我们讨论的结果统一更新第二阶段的中英文系统总体架构设计文档、架构图和AI4SE记录，同时同步修改第一阶段涉及变更的需求文档”

**Team follow-up** — “所有模型使用puml格式”

**Outcome** · Preserve edits for comparison. Classify critical, advisory and irrelevant changes. Check local dependencies and require acknowledgement of new publication risks. Short final transactions let other members edit during preview. AC-72 to AC-75 include unrelated changes, stale inputs, new suggestions and rollback. Codex rendered all 18 PlantUML sources and adjusted overlapping interface labels after inspecting previews.

### Architecture evidence · 2026-12-22

- PLAN-003–PLAN-006 · [Architecture](../docs/design/system-architecture.md) · [Decision record](../docs/design/architecture-decisions.md) · [Model catalogue and traceability](../docs/design/architecture-review.md)
- [Design checks](../docs/design/check-results.txt) · [Requirements checks](../docs/requirements/check-results.txt) · [Updated cases](../docs/requirements/acceptance.md) · [Section 6.2](design-summary.md)
- [963a27fe3e062578093b86fcf7dc4b29afea3571](commits/963a27fe3e062578093b86fcf7dc4b29afea3571.txt)

Codex ran the design, requirements and bilingual checks. The 75 cases specify expected behaviour. Application and provider tests are pending.

### PLAN-007 · Detailed design for review · 2.3–2.9

**Team** — “2.3到2.9你可以直接完成然后再让我确认吗”

**AI** — “我会直接完成 2.3–2.9 的双语设计、PlantUML 模型和 AI4SE 记录，最后集中列出需要你们确认的决定。”

**Team follow-up** — “完成后不用过多重复检查”

**AI** — “最后只做一轮必要检查，覆盖双语一致性、模型渲染、接口与数据表对应关系，以及原型的主要操作。”

**At drafting time** · The team authorised the drafts against v1.1. Q1–Q6 were awaiting review. PLAN-008 records their subsequent approval.

**Outputs and checks** · Codex mapped the 75 cases to 12 modules, checked table names, foreign key targets and API references, and rendered 7 paired models. In the offline prototype Codex exercised cancellation, stale rejection, regeneration, sharing, copying, application and organiser publication. The model response was simulated. MySQL execution, deployed endpoints, live providers and application acceptance remain outstanding.

- [Design review and open questions](../docs/design/detailed-design.md) · [Desktop demo](../docs/design/prototype.html) · [Checks](../docs/design/check_detail.py) · [Results](../docs/design/detail-results.txt)
- [be3c5a7b4df2b831c4901cd7c160926ffc74a660](commits/be3c5a7b4df2b831c4901cd7c160926ffc74a660.txt)

### PLAN-008 · Design sign-off and archive · 2026-12-23

**AI** — “我将剩余需要团队决定的事项集中整理如下，其他技术细节已经由我完成设计。”

**Team** — “采用上述推荐方案，详细设计通过，现在同步更新中英文文档和AI4SE记录，团队分工与开发计划先不做先完成2.11”

**AI** — “我会把 Q1–Q6 和 2.3–2.9 的通过状态同步到中英文文档，补齐 2.11 设计审核与证据归档。”

**Decision and rationale** · The team approved all six recommendations. Protect referenced cities, resolve ambiguous times and count distinct active trips to prevent broken references, time shifts and inflated totals. Bound email retries and agent work. Keep copies independent of the original share and cancel outstanding generation on chat clearing. The team explicitly deferred 2.10. The completed review under 2.11 covers the design only.

**Verification** · Codex refined six existing cases in v1.2, linked each decision to its rule and case, and updated the SQL and API contracts. The 19 requirements, 7 architecture and 5 detailed design checks passed. The 16 bilingual model pairs and SVG files were present. No new application run, provider test or team rehearsal is claimed.

- [Review matrix](../docs/design/design-review.md) · [Approved design](../docs/design/detailed-design.md) · [Checks](../docs/design/review-results.txt) · [Report section 6.2](design-summary.md)
- [d3088190c0a31a556e9c70657f0d2d08e596d927](commits/d3088190c0a31a556e9c70657f0d2d08e596d927.txt)

## 3. Implementation

No entry yet. Link the actual code changes and the check used to verify them.

## 4. Testing and review

No entry yet. Link the test cases, actual results, defects and retest evidence where applicable.

## 5. Delivery

No entry yet. Record deployment instructions, the environment and actual smoke-test results.
