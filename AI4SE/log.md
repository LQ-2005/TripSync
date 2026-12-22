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

**Outcome and check** — The first release addresses three questions. When is everyone free? Which activities do people want? Will they fit the schedule? The original agent idea informed the concept. The proposed [scope register](../docs/requirements/scope.md) defers in-app AI (FR-15) and excludes accounting and settlement (FR-17, FR-18). Codex traced the [three-person trip](../docs/requirements/acceptance.md) from date selection to publication without any expense data.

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

The [acceptance scenarios](../docs/requirements/acceptance.md) cover editing rights in AC-14 and publication rights in AC-19. AC-22 and AC-23 cover concurrent saves and changes made after the organiser previews the draft. The [desk review](../docs/requirements/review.md) checked the permission rules and all 13 [document and example checks](../docs/requirements/check-results.txt) passed. A full team walkthrough and application testing are pending.

### Requirements stage evidence for REQ-001 and REQ-002

- Work commit — `d373375ff746b89e9747f4bf845438c6e558be59`
- [Saved changes for all seven requirements files](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt)
- [English summary for report section 6.1](requirements-summary.md)

## 2. Design and planning

No entry yet. Capture a design choice, the alternatives considered and the check against a requirement.

## 3. Implementation

No entry yet. Link the actual code changes and the check used to verify them.

## 4. Testing and review

No entry yet. Link the test cases, actual results, defects and retest evidence where applicable.

## 5. Delivery

No entry yet. Record deployment instructions, the environment and actual smoke-test results.
