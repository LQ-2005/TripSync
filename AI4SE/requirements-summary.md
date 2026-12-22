# 6.1 Requirements

**English** · [简体中文](requirements-summary.zh-CN.md)

Our goal was to define a trip-planning workflow that a small group could complete together. We asked AI to analyse the assignment, suggest project topics and narrow the scope of TripSync. We removed expense tracking and settlement to limit development complexity. We selected common-date matching, activity voting and time-conflict detection. We also changed the proposed editing permissions so that anyone in the group can edit the draft and only the organiser can publish.

The resulting specification contains nine functional requirements, five quality targets and 26 acceptance scenarios. We checked the proposed scope and editing rights through follow-up questions. Codex traced a three-person trip through the written rules and checked example calculations for date matching, voting and overlapping times. Thirteen document checks passed. The review also identified a risk when a participant edits the draft after the organiser previews it. AC-23 requires the organiser to review the updated draft before publishing. A full team walkthrough and application tests remain outstanding.

| Evidence | Repository path |
| --- | --- |
| Decisions and exchanges | [AI4SE/log.md](log.md), REQ-001 and REQ-002 |
| Scope | [docs/requirements/scope.md](../docs/requirements/scope.md) |
| Specification | [docs/requirements/SRS.md](../docs/requirements/SRS.md) |
| Acceptance criteria | [docs/requirements/acceptance.md](../docs/requirements/acceptance.md) |
| Review | [docs/requirements/review.md](../docs/requirements/review.md) |
| Check output | [docs/requirements/check-results.txt](../docs/requirements/check-results.txt) |
| Work commit | [d373375ff746b89e9747f4bf845438c6e558be59](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt) |
