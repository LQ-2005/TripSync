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

### PLAN-009 · Interaction model: one living document · 2026-12-23

**Team** — “这样的界面就有点太像把所有功能列出来了，不像是一个连贯的辅助规划了流程”

**Team** — “现在的页面我觉得可以”

**Decision and rationale** · The first desktop model gave every planning step its own page, which read as a list of features instead of one planning conversation. The team approved the living-document prototype: one trip page with four sections (dates, proposals and votes, itinerary, review and publish), each section header carrying at most one primary action, a finished section collapsing to its summary line, a right panel for open items and for the assistant slot, and drawers for members, settings, history and full lists. Other views of the same itinerary stay as lenses. The approved 2.8 document and its prototype were revised in the same change; the navigation diagram D16 is kept as the record of the earlier model.

**Verification** · The revised 2.8, its Chinese version and the offline prototype were updated together, and the prototype runs its documented paths on synthetic data. No requirement, business rule, acceptance case or API operation changed with the interaction model.

- [Revised 2.8](../docs/design/interface.md) · [Offline prototype](../docs/design/prototype.html)

## 3. Implementation

### IMP-001 · First usable release · 2026-12-23

**Team request** — The team asked for the basic framework and the core content of a usable first version before splitting the work. The agreed scope covers M01 to M07 and M09, without the agent, map, notification and administration modules.

**Backend** — A Jakarta EE 10 WAR on Open Liberty uses JPA over MySQL 8.4 and Flyway migrations that create the designed tables. One short transaction per trip write locks the trip row, revalidates against the committed state, bumps the revision counters and records history. A1, A2, A3, A4 and Q2 are implemented as plain classes.

**Frontend and deployment** — A Vue 3 client covers the loop from sign in to publication, and a Compose project starts MySQL, Mailpit, the backend image and Nginx.

**Checks** — 27 unit tests pass for A1, A2, A3, A4 and Q2, including the fixtures of AC-07, AC-13 and AC-66. The backend packages and the client type checks and builds. No database run, container start or browser flow has been performed, so no runtime result is claimed.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-002 · Frontend rebuilt on the living document · 2026-12-23

**Team request** — The team approved the prototype and asked for the skeleton and every page in one pass, with the approved design document revised during development.

**Frontend** — The Vue 3 client was rebuilt on the living document: design tokens and four stylesheets, one API client that carries the CSRF token, a read and a write composable (If-Match, Idempotency-Key, a rejected write keeps the edit), a module registry that generates the routes, the rail and the command palette, three layouts, the four document sections, the right panel, the drawers, the lenses and the entry screens. Planned modules (M08 assistant, M10 comments, M11 places) are registered as disabled entries instead of being hidden.

**Checks** — `vue-tsc --noEmit` and `vite build` pass, and the calendar and chart libraries are split into their own chunks. The offline prototype passed a scripted run of its interactions. No database run, container start or browser session against the backend was performed, so no runtime result is claimed.

**Known deviations** — The contract has no per-member availability, so the dates section shows the member's own row and the aggregated windows. The member view carries no account id, so a vote is attributed to the member whose display name is unique. `PUT /me` takes no If-Match, so the profile has no conflict comparison. Only lifting a restriction exists, not setting one.

- [Revised 2.8](../docs/design/interface.md) · [Offline prototype](../docs/design/prototype.html) · [Bilingual check](../tools/check_bilingual.py)

### IMP-003 · Complete every module and close the business rule gaps · 2026-12-23

**Team request** — “先帮我补充完整所有功能”

**Backend** — Four new module packages and the remaining gaps were added. Planning (M08) covers the assistant thread, background jobs with one slot per member, six read-only tools, a budget of eight calls plus one correction within 90 seconds, candidate states, confirmed apply in one transaction with a receipt, shared snapshot copy and the A5 Java fallback planner. Collaboration (M10) covers proposal comments and in-app notices with an inbox, written in the same transaction as the rule change. Geography (M11) covers place search, route estimates and the daily map, answering 503 for places and falling back to A4 without a Google key. Media and administration (M12) cover magic-number checked image upload, admin metrics and search, restriction actions with a reason and the audit log. The change also adds migration V006 for avatar and cover references, the list of restricted members, the five minute lifecycle sweep and suggestion level warnings separated from the blocking check.

**Frontend** — The assistant panel is wired to real jobs, candidate cards, shares and the conversation; the map lens shows the stops of a day with estimates; proposals embed comments and place search; profile and trip settings upload images; the inbox and admin console read real data; restricted members can be lifted from the members drawer; published trips offer browser printing. Every disabled entry in the registry is now enabled.

**Checks** — 8 new unit tests cover A5 and candidate draft evaluation, and all 35 tests pass. The backend packages and the client passes `vue-tsc --noEmit` and `vite build`. Compose and the environment example gain the media directory and the model and Google variables. An API level smoke run then followed against MySQL 8.4 and an Open Liberty container: migrations V001 to V006 applied, and comments, notices, the map, routes, the fallback assistant message, a Java planner job with confirmed apply, share and copy, media upload, avatar and cover settings and 403 for a non-admin all matched the design; the run found and fixed empty configuration injection and the missing transaction on marking notices as read. No browser flow, integration with a real model or map API, mail delivery, admin restriction actions or periodic sweep in operation was exercised.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-004 · Fix the previous account remaining active after switching account · 2026-12-23

**Team request** — “我一开始使用 novo 账号创建了一次旅行，然后又登录了 amor 账号，为什么这个账号也可以看见这个旅行”

**Cause** — The request identity came from the Liberty container security context. The authentication mechanism `SessionAuthenticationMechanism` carried `@AutoApplySession`; signing in invalidated the old session and created a new one inside a request that was already authenticated as the previous account, so the new session inherited that authentication. Later requests kept the previous account as the container principal, which is why `GET /trips` and newly created trips belonged to the old account while `GET /session` already showed the new one. Non-member isolation itself was correct; the defect was in identity resolution.

**Fix** — The authentication mechanism and `AccountPrincipal` were removed and `ApiFilter` now establishes the request identity straight from the server side session attributes `ACCOUNT_ID` and `ADMIN`. Signing in only replaces the session attributes and signing out only invalidates the session, so the next request sees the change immediately. Packaging must run clean first, otherwise the removed mechanism class stays in the WAR.

**Checks** — All 35 unit tests pass. At API level: after novo created a trip and amor signed in directly, amor's list was empty, the trip answered 404, and a trip created by amor had amor as its creator; after signing out `GET /trips` answered 401; signing in as novo again showed only novo's own trip; the server log contains no `SESN0008E` or unhandled exception.

### IMP-005 · Audit against the design documents and close experience gaps · 2026-12-23

**Team request** — “ok，现在运行使用体验非常不好，很多功能感觉非常不完善，请你按照之前我们的设计文档一一核对”

**Audit** — The backend resources, services and domain classes and the whole Vue client were compared one by one with interface.md, components.md, api.md, business-rules.md, algorithms.md, acceptance.md and openapi.json. The gaps were mostly on the client: missing confirmations and feedback, polling that never paused, deep links that were not followed, raw history values, and a chat prompt with a literal `/n`.

**Fixes** — Backend: the assistant prompt separators were corrected to newlines. Client: the email code button shows a 60 second resend countdown and errors are localized; polling suspends while the tab is hidden and rechecks on return (BR-22); `?proposal=` opens the ideas section at that proposal and `?share=` opens the assistant tab; the date grid supports Shift range selection and shows a submission summary (BR-10); city settings list the blocking references of a refused removal (Q1); ownership transfer, member removal and leaving need a second confirmation (BR-08); the invite link can be copied; change history formats important before and after values and localizes actions and fields (BR-22); the admin console labels the active-trip metric and localizes states and actions; a failed planning job offers retry, the Java planner and manual scheduling, and clearing the thread needs confirmation; the review lists suggestions and publish rejection warnings; a plan acknowledgement keeps the real risk messages and stale writes show the conflict comparison (BR-22/BR-23); proposals need a second click to delete, highlight the member's vote and compare conflicts; reading an inbox entry updates the unread badge.

**Checks** — All 35 unit tests pass, `mvn clean package` succeeds, and `vue-tsc --noEmit` and `vite build` pass. No browser session was run in this entry.

**Still open** — Known closing hours are not checked by A3 because opening hours are not stored on proposals (BR-21); changing the trip zone has no preview of affected date boundaries (BR-05); the creation wizard has no optional cover (BR-05); the trip list groups by state rather than strictly by what needs the member; the map lens has no list/map switch or stop detail (AC-53); media files are readable by any signed-in account; inbox entries show only kind and time because the contract carries no text; a browser smoke run is still pending.

- [Design index](../docs/design/detailed-design.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-006 · Close the remaining rule and experience gaps · 2026-12-23

**Team request** — Continue closing the remaining rule and experience gaps.

**Backend** — Migration V007 adds `opening_hours` to the proposal and `ProposalInput` gains an optional `hours` list (openapi.json and schema.sql updated together). The place service hours are stored with the proposal and A3 now warns with `HOURS-…` when a known weekday line is Closed or does not cover the slot; unknown or unparseable hours never imply closure, and accommodation and transport are skipped. Media download is limited to the owner and active members of a trip that uses the asset, answering 404 to everyone else. `PUT /me` accepts `clearAvatar` so a member can remove their avatar.

**Frontend** — Picking a place stores its opening hours on the proposal; trip settings preview the date boundary shift when the zone changes; the map lens gains a map/list switch, stop details (address, time, next estimate, description) and a list fallback when loading fails; the creation wizard accepts an optional cover; the inbox shows the trip title; window reasons and city blocking references are localised; the trip list groups by whether the member still needs to reply; the profile can remove the avatar and explains that completed counts exclude expired trips.

**Checks** — 37 unit tests pass, including two new cases for known closing hours and unknown hours. `mvn clean package`, `vue-tsc --noEmit` and `vite build` pass. On the running local stack: Flyway applied V007, sign in and the trip list work, a proposal created with opening hours produced a `HOURS-new` warning for a slot at 18:00 on a 09:00–17:00 day and none at 10:00, the owner downloaded the media asset with 200 while a new account received 404, and setting then clearing the avatar returned the expected values. Browser flows were not exercised.

**Still open** — Opening hours come from the regular weekday descriptions of the place service, so one-off public holidays are not known; the zone preview is computed in the browser; a member in Scheduling is grouped as in progress because the contract carries no per-trip action flag; a browser smoke run is still pending.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-007 · Browser smoke run and setup-order crash fix · 2026-12-23

**Follow-up** — Run the browser smoke set out earlier but not yet performed.

**Findings** — The unfinished browser smoke was run with a headless Edge driven by Playwright against the local stack (Nginx, backend, MySQL, Mailpit). The trip document logged `Cannot access 'trip' before initialization` twice per load: `blank()` in `IdeasSection.vue` and `blankSlot()` in `PlanSection.vue` read the `trip` computed while the form refs were being initialised, and both refs were declared before the computed. Vue aborted those two component setups, so the proposal and schedule bodies were missing while the rest of the document looked normal. The regression came from the recent default city and zone initialisation and was not visible to `vue-tsc`, the build or the unit tests.

**Fix** — Moved the `trip` computed and the computeds derived from it above the form refs in both components; no behaviour changed. Rebuilt the frontend (`vue-tsc --noEmit`, `vite build`) and served the new bundle through Nginx.

**Checks** — Browser flows with two fresh accounts passed without page errors: sign-up with a code from Mailpit, the trip wizard, generating an invite link and joining as the second member, submitting availability, Chinese window reasons on a partial window, the confirm-required rejection and the confirmed choice, creating a proposal, voting (turnout 50%, score 100.0), adding an itinerary item, both members confirming, organiser publication and the other member seeing the published state. Trip 5 covered the calendar, map and table lenses, the drawers, the command palette, inbox and profile; the profile language switch to English and back worked, and the admin overview rendered for a temporarily promoted smoke account that was reverted afterwards. No page errors or server 5xx responses remained.

**Still open** — One-off public holiday closures remain unknown to A3, the zone boundary preview stays browser-side, and a member in Scheduling is still grouped as in progress; media upload and admin write actions were covered only by the earlier API smoke, and the testing and delivery chapters of the report remain to be written.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-008 · Actionable shorter-trip suggestion and custom date range · 2026-12-23

**Team request** — “A 和 B 一起做，日期范围选择器也加上”

**Change** — A1 now returns the best shorter window alongside `shorterDays`: `DateMatcher.Result` carries a `shorterWindow` scored and ranked like full windows, `Matches` exposes it in the API contract and the schema, and one added unit test covers the case where the only full-length window is partial. The dates section shows no window works for everyone when no perfect or flexible window exists, renders the shorter window as an actionable suggestion whose confirmation shortens the trip and re-matches, and gives the organiser a start/end date picker that previews the matching window and refusal messages before choosing. Both interface and algorithm documents were updated in English and Chinese.

**Checks** — 38 unit tests pass (`DateMatcherTest` includes the new shorter-window case); `mvn package`, `vue-tsc --noEmit` and `vite build` pass. Against the local stack, a temporary collecting trip with one unavailable first day returned a single partial window and a perfect two-day `shorterWindow` in `GET /matches`. In headless Edge as organiser: the section showed the fallback heading and the shorter card; confirming the shortening changed the trip to two days and produced the recomputed windows; the date picker rejected a three-day range with the exact-length message, previewed the two-day perfect window, and chose it successfully. No page errors; the smoke trip data was restored afterwards.

**Still open** — Ordinary members still cannot decide or veto final dates; giving them a date vote or a confirmation requirement needs a requirements change (SRS, BR, AC, OpenAPI). The offline prototype has not been redrawn for the picker or the shorter suggestion.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-009 · AMap place and route adapter for the domestic scenario · 2026-12-23

**Team request** — “Key 我还没拿到，先把高德适配器写好保留降级，然后告诉我整个系统需要的所有外部服务的key如何配置”

**Change** — M11 now uses AMap (高德开放平台) Web Service APIs instead of Google Maps Platform. `PlacesService` calls POI Search 2.0 `/v5/place/text` for name, address, POI id, GCJ-02 coordinates, opening hours and the first photo (`source=AMAP`), and driving directions `/v3/direction/driving` for whole route minutes. The key is read on demand from `tripsync.amap.key` (`TRIPSYNC_AMAP_KEY`, server-side only; compose and the env example updated). Without a key search still answers 503 `PLACES_UNAVAILABLE` and route estimates keep the A4 fallback; when AMap replies with status 0 or the call fails, search reports unavailable and routing falls back. Three offline parser tests cover normal and empty-array fields, failure status, seconds-to-minutes conversion and unusable responses. The client place-search label now names AMap; the TS-07 design paragraphs, context diagram labels and implementation notes were updated in English and Chinese. `compose.yaml` and `.env.example` also expose the SMTP host, port, auth, STARTTLS and credentials so a real relay can be configured from `.env` alone.

**Checks** — 41 unit tests pass (`PlacesServiceTest` adds 3, with a test-scoped JSON-P provider); `mvn package` and `npm run build` pass. Live AMap calls were not tested because no key has been obtained yet; the local backend was restarted with the new WAR and the unconfigured fallback still returns 503.

**Still open** — Provide `TRIPSYNC_AMAP_KEY` (a Web Service key) to exercise real search and routing; the map lens remains a relative schematic rather than AMap tiles; any coordinates stored earlier from other providers would need GCJ-02 verification.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-010 · Real AMap basemap in the map lens with schematic fallback · 2026-12-23

**Team request** — “可以，先按 A 改好，Key 我拿到后填”

**Change** — The map lens now loads the AMap JS API 2.0 basemap when a browser key is configured at build time (`VITE_AMAP_JS_KEY`, optional `VITE_AMAP_JS_SECURITY` in `frontend/.env`), draws numbered stop markers with clickable labels, a dashed polyline in visit order and auto-fits the view; marker selection stays in sync with the stop details card. When no key is present or the script fails to load, the lens keeps the previous relative schematic and shows a short fallback notice; the note under the map switches to AMap attribution (GCJ-02) when the real map is shown. Styles and English/Chinese keys were added, `frontend/.env.example` was created and the local `.env` was excluded from git. TS-07 and the implementation notes were updated in both languages.

**Checks** — `vue-tsc --noEmit` and `vite build` pass. In headless Edge as a member of the smoke trip with a temporary coordinate on the scheduled proposal, the AMap script and tiles loaded (HTTP 200), the map container rendered with one marker and the AMap attribution note; the probe coordinate was restored afterwards. No page errors besides an expired-session 401 during login.

**Still open** — The security code is optional and left empty so far; if the key requires one, paste `VITE_AMAP_JS_SECURITY` and rebuild. Saved coordinates from earlier manual entries remain unlocated until a place is picked through search. The offline prototype has not been redrawn.

- [Implementation note](../docs/implementation/first-release.md) · [Bilingual check](../tools/check_bilingual.py)

### IMP-011 · Fix assistant jobs failing on explicit JSON nulls · 2026-12-23

**Team request** — The assistant job card showed FAILED for every request.

**Cause** — The model followed the draft template and returned explicit null values for itemId, newActivity, start and end. `PlanCodec.draftFromJson` called the JSON-P number and object getters directly, which throws ClassCastException on JSON null, and the job runner reported the failure as a generic FAILED state.

**Fix** — PlanCodec now reads numbers, objects and arrays tolerantly (missing or null become null) and skips null entries in omitted; AgentEngine verifies that tool and final arguments have the expected types and fixes the literal `/n` separators in the prompt template; JobRunner logs the underlying stack trace at WARNING. A new PlanCodecTest adds three offline cases.

**Checks** — 44 unit tests pass, the WAR was rebuilt and the backend restarted. A live job on the test trip completed and stored a READY candidate with KEEP, MOVE and ADD changes plus one opening-hours warning. No browser run was claimed for this entry.

### IMP-012 · Fix applying a shared plan that lacked activity details · 2026-12-23

**Team request** — Applying a shared plan answered that a new activity was missing required fields.

**Cause** — The model produced newActivity with only name and cityId. PlanEvaluator tolerated the missing fields, but `PlanningService.resolveProposal` required category, location and durationMinutes, so a candidate could be READY and still fail on apply or on applying a shared copy.

**Fix** — resolveProposal now derives a missing location from the start place, defaults an unknown category to OTHER and computes missing durationMinutes from start and end; the ADD branch resolves times before the proposal. The AgentEngine prompt requires name, category, cityId, location and durationMinutes for newActivity while preferring an existing proposalId.

**Checks** — 44 unit tests pass. Applying shared plan 3 on the test trip succeeded at planVersion 3 with six activities created; the WAR was rebuilt and the backend restarted.

### IMP-013 · Investigate the blank map and default new trips to Asia/Shanghai · 2026-12-23

**Team request** — “为什么现在地图无法正常显示了”

**Cause** — Three separate gaps were found. The AMap JS API 2.0 key requires its paired security code, which was empty, so the loader answered INVALID_USER_SCODE and tiles failed. The six activities previously added by the agent had no coordinates, so the map lens had no stops to pin. New trips also defaulted to the Asia/Tokyo zone.

**Fix** — Coordinates, addresses and provider IDs for the affected proposals were backfilled through the backend AMap Web Service key, the map lens prompt was kept for unlocated stops, and NewTripView now defaults each city to Asia/Shanghai. The frontend still needed the browser security code, which was recorded as the next step. The local system was stopped at the team's request after the investigation.

**Checks** — Headless Edge showed the AMap script loading with HTTP 200 while the security initialisation call failed with code 10008, and the trip map showed the fallback once coordinates were present. Existing trips were left on their stored zone.

### IMP-014 · Configure the AMap browser security code · 2026-12-23

**Team request** — The team supplied the JS API security code.

**Change** — The value was written to `frontend/.env` as `VITE_AMAP_JS_SECURITY` (kept out of Git) and the client was rebuilt.

**Checks** — Headless Edge on the trip map lens confirmed that `restapi.amap.com/v3/log/init` returned status 1 OK and the real AMap basemap rendered with numbered markers in GCJ-02. The four local containers were stopped again at the team's request afterwards.

### IMP-015 · Ten usability refinements and the AMap security pair · 2026-12-24

**User request** — “10 条体验优化” covering trip creation, covers, date wording, panel width, assistant presentation, conflict display, calendar styling, auto-location, stale text and the map list.

**Items**
- Trip creation: every city has its own time zone selector (17 IANA zones, default Asia/Shanghai).
- Cover upload: `deploy/nginx.conf` raises `client_max_body_size` to 8m so a cover upload no longer returns 413.
- Date wording: rewritten around date options and the section cards simplified.
- Panel width: the right panel can be dragged to a persisted width (280 to 680 px).
- Assistant presentation: the Java source selector and global task or candidate numbers were removed, the server paid path is kept, plans are numbered per member and progress and failure text is localised; add and create actions toggle forms with an explicit close control.
- Conflict display: warning text is localised by warning ID prefix through a shared helper used by schedule items and assistant cards.
- Calendar: loads the zh-CN locale, starts on Monday, uses 30-minute slots and rounded event cards.
- Auto-location: picking a place in the proposal form locates on save; `JobRunner.locate` looks up coordinates, address and opening hours for new activities before storing a candidate, outside the trip lock, and PlanCodec serialises hours.
- Stale text: the map lens drops the old schematic notice.
- Map list: the map lens drops the duplicate list view.

**Checks** — 44 unit tests pass; `mvn package`, `vue-tsc --noEmit` and `vite build` pass; the WAR was rebuilt and restarted. No browser screenshot run was performed for this entry.

### IMP-016 · Cover presentation and trip list cover thumbnails · 2026-12-24

**User request** — “封面的展示不好，而且在旅行列表里面也没有封面的展示” (the five points in one message are split into IMP-016 to IMP-021).

**Cause** — The trip document showed the cover only at a small size near the title without a banner composition, and although the trip list API returned `coverId`, the list rows did not render a cover.

**Fix** — DocumentView shows a 190 px rounded cover banner with a gradient overlay and white title at the top; each trip list row shows a 92x58 cover thumbnail with a gradient initial placeholder when there is no cover.

**Checks** — `vue-tsc --noEmit` and `vite build` pass and the rebuilt bundle is served through Nginx; an API-level check confirmed the trip list returns coverId.

### IMP-017 · Redesigned proposal comment box and proposal cover images · 2026-12-24

**User request** — “提案的发表评论的框做得不好，同时我希望提案这里可以增加用户可以上传图片让页面看起来更丰富一点”

**Change** — ProposalComments was rebuilt with avatar bubbles, a focus-ring textarea, a 0/255 counter and a primary send button. Proposal cards show a 176 px cover image; the proposal form previews the cover thumbnail with upload, replace, remove and hint messages, storing the uploaded image as the proposal cover through the media API.

**Checks** — `vue-tsc --noEmit` and `vite build` pass; the media endpoint returned 200.

### IMP-018 · Richer assistant planning suggestions with descriptions, periods, links and images · 2026-12-24

**User request** — “agent助手也可以在帮助规划的时候帮忙填的信息更加丰富一点包括描述链接图片什么的”

**Change** — The AgentEngine prompt asks candidate new activities for description, preferred period, AMap link and cover; PlanContext and AgentTools expose proposal descriptions, links and opening hours; JobRunner.locate fills in coordinates, address, opening hours and an AMap link and downloads the first AMap photo into the media store as the cover, and PlanCodec serialises hours; candidate cards show description, link and thumbnail.

**Checks** — `mvn package` passes and the backend was restarted; the candidate structure and the client candidate card include description, link and cover fields.

### IMP-019 · Remove the duplicate “发起提案” entry · 2026-12-24

**User request** — “发起提案的按钮点右边这个就弹出左边这个，感觉这样的设计不好啊，要不然就保留一个就行了”

**Cause** — The section header button and a secondary “发起提案” button opened the same form, so two entries coexisted and their difference was unclear.

**Fix** — Each section header keeps a single primary create entry (the trip document primary button opens the proposal form directly) and the duplicate secondary “发起提案” button was removed; creating a proposal still expands inline in its section, and editing an existing proposal opens a centred dialog (see IMP-025).

**Checks** — `vue-tsc --noEmit` and `vite build` pass.

### IMP-020 · Conflict state updated too slowly · 2026-12-24

**User request** — “冲突项的更新不是很及时”

**Cause** — The client polled every 15 seconds and did not refresh when the window regained focus; the backend also did not bump the trip review revision on several writes, so the client could not notice schedule changes.

**Fix** — Polling drops from 15 seconds to four seconds and refreshes immediately on window focus; the backend bumps `trip.reviewRev` for itinerary adds, edits and deletes, agent apply, proposal edit or delete, and date selection and shifting, so conflict state is noticed promptly.

**Checks** — `mvn package`, `vue-tsc --noEmit` and `vite build` pass and the backend was restarted.

### IMP-021 · Search accounts for direct invitation · 2026-12-24

**User request** — “邀请成员这里，我感觉可以增加一个直接搜索邀请像github那样的”

**Change** — Added `GET /trips/{trip}/invite-suggestions?q=` (organiser only, at least two characters, excludes active members, masked email, at most eight suggestions) and `POST /trips/{trip}/invitations/direct` (`Idempotency-Key`, admits the member directly, reuses restricted or left rows, writes an INVITE notice, limited to Collecting and Scheduling). The members drawer adds a debounced search box that invites the chosen account directly. The requirement and interface documents were updated accordingly (see IMP-026).

**Checks** — 44 unit tests pass; API-level checks covered sign in, invite suggestions (short query returns empty), direct invitation and backend 200 responses.

### IMP-022 · Fix blank proposal score chart in a collapsed section · 2026-12-24

**User request** — “这里怎么空白了”

**Cause** — The proposal score chart sits in a section that starts collapsed with `v-show`, so ECharts initialised against a zero-size container; expanding the section never recalculated the canvas size.

**Fix** — ScoreChart now initialises only when the host has a non-zero size, observes the host with ResizeObserver and the window resize event to initialise or resize when the section expands or the right panel width changes, and de-duplicates identical sizes.

**Checks** — `vue-tsc --noEmit` and `vite build` pass; the rebuilt bundle is served through Nginx.

### IMP-023 · Fix warning checkboxes ticking every warning · 2026-12-24

**User request** — “发现一个bug，这里勾选一个所有都会被勾选”

**Cause** — New draft items have no itemId, so `ScheduleValidator` generated the same `TRANSFER-new` warning ID for every new occurrence. The panel tracked ticks by warning ID, so ticking one ticked all warnings sharing that ID.

**Fix** — For draft entries without an itemId the validator now derives a stable position key (`new1`, `new2` and so on) through an IdentityHashMap, so every warning class gets unique IDs. `PlanningService.applyDraft` keeps compatibility with the legacy `new` confirmation IDs stored on older candidates. AssistantPanel keys ticks by position plus warning ID and maps back to warning IDs on submit. A ScheduleValidator test covers three consecutive new entries having distinct transfer warning IDs.

**Checks** — 45 unit tests pass; the WAR was rebuilt and the backend restarted; the client builds. Existing candidates can still be acknowledged and applied.

### IMP-024 · Fix candidate apply rejecting a localised preferred period · 2026-12-24

**User request** — “这里为什么点应用又出现应用不了的情况了”

**Cause** — The agent wrote the preferred period as the Chinese word “上午” in newActivity.period; resolveProposal parsed the field as a strict enum and rejected the whole candidate with 400 Unknown preferred period, even though preview validation had accepted it.

**Fix** — resolveProposal now maps common Chinese and English period words to the enum and falls back to ANY for an unknown value, and unknown categories fall back to OTHER instead of failing. The AgentEngine prompt lists the exact enum values and allows omission.

**Checks** — 45 unit tests pass, the WAR was rebuilt and restarted, and the captured candidate on the test trip applied with 200, writing five activities and reaching APPLIED.

### IMP-025 · Fix silent delete results and move edit forms into centred dialogs · 2026-12-24

**User request** — “这里删除为什么点了确认删除后没有办法删除，然后编辑都要统一到这个窗口最上面编辑这样不太方便”, and asked “同时检查下面日程是不是也是这样”.

**Cause** — Delete endpoints answer 204 with an empty body; the mutation helper returned that empty string and the proposal and schedule components treated it as falsy, so their success branch never ran and no refresh or feedback appeared. Proposal deletion in use also returned PROPOSAL_IN_USE, which was not surfaced. Editing an item opened the form at the top of its section, forcing a scroll back. Schedule items use the same components and had the same problem.

**Fix** — useMutation now normalises an empty 204 response to a successful result, fixing proposal, item, member removal, leave, trip deletion and comment deletion together. Proposal and schedule deletion check the failure state and show the error, including a localised PROPOSAL_IN_USE message. Editing an existing proposal or schedule item opens a centred dialog (veil, close control, 88vh internal scrolling), while creating a new one still expands inline at its section.

**Checks** — `vue-tsc --noEmit` and `vite build` pass and the rebuilt client is served. No browser smoke run was claimed for this entry.

### IMP-026 · Synchronise requirement and design documents · 2026-12-24

**User request** — “那你对应更新一下”

**Change** — This round's changes were synchronised into the English and Chinese documents. BR-06 was extended so the organiser may search existing active accounts by display name or email (masked in results) during Collecting and Scheduling and add one directly. BR-13 records that a direct invitation admits the account immediately and its notice points to the selected dates. AC-06 covers the direct invitation path. The 2.8 interface document was corrected against the current build: the assistant panel and map lens are wired, the cover banner and list thumbnails, proposal cover images and redesigned comments, one create entry per section, the resizable right panel, four-second polling, centred edit dialogs, warning text localised by warning ID, and direct invitation search in the members drawer. The contract adds two operations and now lists 84 operations and 69 schemas. The offline prototype remains the earlier demonstration and was not redrawn.

**Checks** — The requirements check passes with 25 decisions and 75 cases, and the design checks pass with 84 operation IDs, 69 schema references and matching bilingual catalogues. No runtime behaviour changed in this documentation revision.

- [Interface](../docs/design/interface.md) · [Business rules](../docs/requirements/business-rules.md) · [OpenAPI](../docs/design/openapi.json)

## 4. Testing and review

### REV-001 · M06/M07 code review and unit tests · 2026-12-25

**Task source**　Team lead asked everyone to review the implemented code: "submit through PRs instead of pushing and merging directly … and do not rely on AI alone when reviewing, because many bugs cannot be found by AI; record truthfully when there is no bug, and record only what is valuable."

**Goal**　Review the implementations of M06 voting and M07 schedule editing, time and conflicts, and concurrent versions, check them against the 19 acceptance scenarios, and record valuable findings.

**Related requirements or work items**　AC-12, 13, 40, 41 (M06); AC-14~18, 22~24, 45~47, 57, 66, 69, 75 (M07); FR-07~09, NFR-02, NFR-03, BR-16~BR-23.

#### Key dialogue (in order)

1. **User question**　"I own voting, schedule editing, time and conflicts, and concurrent versions … can you do as much as possible of the static review and the dynamic deployment work?"

   **AI reply**　Presented the review workflow (tools, static review, dynamic testing, recording and submission), then read through the five `voting/` classes, the seven `itinerary/` classes and the three concurrency helpers in `shared/`, verifying score thresholds, transfer tiers, the overlap sweep-line algorithm and lock semantics against the 19 acceptance scenarios.

#### Team decisions and rationale

- Accepted　AI static findings were treated only as a draft and manually rechecked before recording, as the team lead required: the VoteScorer threshold arithmetic (75/100 scores and the waiting state), the TransferEstimator tiers (15/30/60/90/30/0/120 minutes), sweep-line completeness and the pessimistic lock plus REQUIRES_NEW semantics were rechecked by hand.
- Recorded　Following the "record only what is valuable" rule: all 19 acceptance scenarios have implementation evidence and unit tests cover the key boundaries, so they are not listed one by one; two defects and three minor observations are kept.

#### Outcome and verification

- Outcome　[Review record](../docs/implementation/review-m06-m07.md)
- Check　`mvn test` (backend, Maven 3.9.16 / JDK 25 `-release 17`)
- Actual result　Tests run: 45, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS. Found BUG-1 idempotent replay of a deleted item causes an NPE 500, BUG-2 colliding DUPLICATE warning ids (residual from IMP-023: acknowledging one checks all when the same proposal is scheduled three times on one day), plus three minor observations such as history truncation and delayed state refresh. The original API script passed 15/16 checks. AC-17 omitted duplicate confirmation. AC-22 checked only a stale version. Concurrency tests for AC-22, 23 and 75 and the AC-24 restart test remain pending.
- Evidence　[Review record](../docs/implementation/review-m06-m07.md); [commit export](commits/50625fbdf08ade4ff634c1caad6890506062e8ed.txt)
- Related work commit　`50625fbdf08ade4ff634c1caad6890506062e8ed`
- Saved changes　[commits/50625fbdf08ade4ff634c1caad6890506062e8ed.txt](commits/50625fbdf08ade4ff634c1caad6890506062e8ed.txt)

#### Pre-merge addendum · 2026-12-28

- **Original request** “现在先把组员的审查以及修改检查一下，没有问题就合并”
- **Review and changes** Reproduced the failure raised in the [#1 review](https://github.com/LQ-2005/TripSync/pull/1), corrected duplicate unit-test counts and missing API rows, and preserved the original results. Added AC-17 acknowledgement, AC-41 voting on a scheduled item and AC-47 history assertions.
- **Verification** The integration of #1, [#11](https://github.com/LQ-2005/TripSync/pull/11) and [#12](https://github.com/LQ-2005/TripSync/pull/12) passed 60/60 backend tests, 16/16 API script checks and 6/6 mocked Edge tests. Separate Docker checks covered core paths for #2, #4, #6, #7 and #8. Cross-tab checks for #5 used mocked APIs. [Retest scope](../docs/implementation/review-m06-m07.md)

### REV-002 · Overall acceptance review · 2026-12-28

- **Team direction** “已经审查的板块就不审查了” The team reused the earlier reviews and examined the remaining modules in sequence.
- **Review exchange** “可以，直接创建一个用于审查的管理员账号，然后继续M12的审查” Codex provisioned a dedicated local administrator, compared the dashboard with the database and provided checks for permissions, restrictions and logs.
- **Team feedback** “M12这个板块也没有发现什么明显异常，接下来进行整体验收总结”
- **Output and limits** Codex mapped all 75 assignments to 12 modules, separated observations from executed checks and identified missing evidence for concurrent writes, recovery and performance. The team has not approved a scenario-level pass rate.
- **Verification** [Overall review](../docs/implementation/acceptance-summary.md) · [Fresh backend run, 60/60](../docs/implementation/evidence/backend-unit-20261228.txt) · [Reviewed baseline and prior retest evidence](commits/b84dacbd36ce37658d5a49f92ec5764cc35ca5ee.txt) `b84dacbd36ce37658d5a49f92ec5764cc35ca5ee`. The API and mocked browser results are from the earlier integration review.

### REV-003 · Targeted system tests · 2026-12-28

- **Request** “可以，接下来直接帮我完成剩余的专项测试，测试完成后同步更新中英文验收文档和AI4SE记录”
- **Approach** Codex used a separate database, synthetic accounts, local mail, controlled model responses and Edge. It compared both sides of concurrent edits, reversed the order of editing and publication, restarted the isolated services, measured the prescribed workload and injected a transaction failure.
- **Evidence review** A successful retry after the injected failure created a proposal without a new notification. A manual proposal in the same trip did create one. Codex therefore classified AC-75 as partial. AC-25, AC-61 and AC-68 failed on conflict identification, the total AI deadline and outage retry throttling respectively. The original walkthrough remains recorded.
- **Outcome** 9 passed, 3 failed and 1 partially passed among 13. Fixes and final acceptance remain pending team review. No implementation changes were made. [Results and evidence](../docs/implementation/acceptance-summary.md) · [Baseline](commits/b84dacbd36ce37658d5a49f92ec5764cc35ca5ee.txt)

### REV-004 · Fixes and targeted regression · 2026-12-28

- **Team request** “可以，直接修复上述五个问题，然后对受影响的功能进行回归测试，测试完成后同步更新中英文验收文档和AI4SE记录”
- **Changes** Codex enforced the planning deadline from submission, moved proposal notifications into the application transaction and separated the email cooldown from SMTP delivery using V008. The scheduling form identifies the overlapping item and the admin form clears unsent reasons across tabs.
- **Review** Retained the original failure evidence. Tested AC-61 with delayed final and tool responses, AC-75 with a forced write failure, retry and replay, AC-68 with a mail outage and simultaneous requests, and AC-25 in two Edge viewport sizes. Both directions of the M12 tab switch were checked. Removed the redundant overlap row after checking the smaller screen.
- **Result** All five fixes passed the targeted checks. Backend tests passed 63/63. The Vue build passed. Final team sign-off for the full set of 75 cases is pending. [Bilingual report and evidence](../docs/implementation/acceptance-summary.md) · [Pre-fix baseline](commits/b84dacbd36ce37658d5a49f92ec5764cc35ca5ee.txt). The test build included local changes on top of this baseline.

## 5. Delivery

### DEL-001 · Deployment verification and source packaging · 2026-12-28

- **User request** “进入交付阶段”
- **AI response summary** Exported the application from a clean commit, tested the standard Docker build and a locally built WAR in separate environments, and prepared the [delivery record](../docs/delivery/README.md) and [acceptance matrix](../docs/delivery/acceptance-matrix.md).
- **Decisions for review** Kept the standard build as the default. Added a prebuilt WAR option for slow dependency downloads and corrected the local port overrides. Documented the existing organiser-only GET /trips/{trip}/restrictions endpoint without changing permissions.
- **Verification** The frontend built and 63/63 backend tests passed. Each deployment passed the same 15/15 smoke checks with fresh databases migrated through V008. The organiser received HTTP 200 and a member received HTTP 403. All 85 method and path pairs matched after correction. Schema equivalence was outside this check.
- **Limits** The tests used Mailpit and verified fallback behaviour without live model or map keys. Team sign-off on all 75 cases and the final submission are pending.

#### Five-stage evidence index

| Stage | Selected work | Commit and saved changes |
| --- | --- | --- |
| Requirements | Business rules and acceptance criteria | [2a9830b](commits/2a9830b739281c5b4f50bed418a19ae7951ce7ee.txt) |
| Design | Detailed design review | [d308819](commits/d3088190c0a31a556e9c70657f0d2d08e596d927.txt) |
| Implementation | Application and deployment files | [575c11c](commits/575c11cc334b4684429f63b476a538e776d7aaf5.txt) |
| Testing | Five fixes and regression evidence, used as the delivery baseline | [545420c](commits/545420c3f08a6b265a06ecd475593091613c05f4.txt) |
| Delivery | Build options, smoke script, API catalogue and verification results | [259dccb](commits/259dccba08ea270fcd8ba05f31b22439242abdba.txt) |
