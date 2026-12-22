# 6.1 Requirements

**English** · [简体中文](requirements-summary.zh-CN.md)

Our group wanted an original project with several user roles and enough business complexity to make collaboration meaningful. We explored the idea of a planning agent and asked AI to develop it further. In the group travel scenario, friends could choose places, schedule activities and share expenses. After reviewing the extra work involved in tracking purchases and settling balances, we narrowed TripSync to collaborative itinerary planning.

In response to our feedback, AI recommended common-date matching, activity voting and schedule conflict detection. We adopted all three. The draft scope defers in-app AI integration. We also revised the initial organiser-only editing proposal. All members can edit the draft, while only the organiser can publish it.

We confirmed the first-release features and permissions. Codex walked through a three-person trip using the written rules and checked selected date, vote and overlap calculations. All 13 document checks passed. The specification covers nine functional requirements, five quality targets and 26 acceptance scenarios. One of them, AC-23, requires the organiser to review the latest draft if a member changes it after preview. A full team walkthrough and application tests are pending.

| Evidence | Repository path |
| --- | --- |
| Decisions and exchanges | [AI4SE/log.md](log.md), REQ-001 and REQ-002 |
| Scope | [docs/requirements/scope.md](../docs/requirements/scope.md) |
| Specification | [docs/requirements/SRS.md](../docs/requirements/SRS.md) |
| Acceptance criteria | [docs/requirements/acceptance.md](../docs/requirements/acceptance.md) |
| Review | [docs/requirements/review.md](../docs/requirements/review.md) |
| Check output | [docs/requirements/check-results.txt](../docs/requirements/check-results.txt) |
| Work commit | [d373375ff746b89e9747f4bf845438c6e558be59](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt) |
