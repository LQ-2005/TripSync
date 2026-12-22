# TripSync | Requirements

**English** · [简体中文](README.zh-CN.md)

**CST3492 · Assignment B · Stage 1 · v1.1**

All 25 decisions are recorded. The release covers 15 features and 5 quality requirements with 75 required scenarios. PDF export is optional. Weather integration is deferred. No implementation or application test results are claimed here.

**Change in v1.1.** [System architecture](../design/system-architecture.md) refines the 25 rules under AR-01 to AR-09. AC-25 now covers desktop screens. AC-56 to AC-75 extend the original 55 cases. The [change matrix](../design/architecture-review.md) connects both stages.

| Read | Purpose |
| --- | --- |
| [Scope](scope.md) | Included, optional and excluded work |
| [Specification](SRS.md) | Roles, permissions, six states and quality targets |
| [Business rules](business-rules.md) | Decisions in review order, scoring and exceptions |
| [Acceptance](acceptance.md) | Worked examples and expected behaviour |
| [Review index](review.md) | Decision-to-case mapping and design follow-ups |
| [AI4SE log](../../AI4SE/log.md) · [Report draft](../../AI4SE/requirements-summary.md) | Selected exchanges, rationale and Git evidence |

Keep the English and Simplified Chinese versions together. Preserve the same identifiers in issues and tests. Run `python docs/requirements/check.py` and `python tools/check_bilingual.py` after edits, then compare meaning.
