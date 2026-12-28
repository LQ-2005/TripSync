# 2.11 · Design review and evidence archive

**English** · [简体中文](design-review.zh-CN.md)

**2026-12-23 · Design approved · Stage 2.10 deferred**

The project representative accepted the detailed design and all six recommendations in the recorded exchange. This review covers stages 2.1–2.9 and their consistency with [requirements v1.2](../requirements/README.md). It closes the design review only. No team assignment, development schedule or application acceptance is included.

## 1. Reviewed deliverables

| Stage | Reviewed material | Finding |
| --- | --- | --- |
| 2.1 | [Technology choices](technology-stack.md) · [Highlights](engineering-highlights.md) | Four core highlights and one conditional CI/CD goal. Evidence of implementation remains to be collected. |
| 2.2 | [Architecture](system-architecture.md) · [Matrix](architecture-review.md) | AR-01 to AR-09 cover access, planning, availability, time and concurrent changes. |
| 2.3 | [Components](components.md) | 12 modules cover all 75 case IDs. Each case has one primary module. |
| 2.4 | [Data model](database.md) · [DDL](schema.sql) | 25 tables. Destination retirement preserves old references. Code issuance and invalidation support resend limits. |
| 2.5 | [REST catalogue](api.md) · [OpenAPI](openapi.json) | 85 operations and 69 schemas including direct invitations and the organiser-only list of blocked members. Request checks remain on the server. |
| 2.6 | [Algorithms](algorithms.md) | Five algorithms share criteria for manual, AI and Java-generated changes. |
| 2.7 | [Agent](agent.md) | Read-only tools, bounded generation, explicit preview and confirmation. |
| 2.8 | [Screens](interface.md) · [Prototype](prototype.html) | The earlier offline walkthrough used synthetic data. Production integration is outstanding. |
| 2.9 | [Conventions](development.md) | Approved repository structure, module boundaries, change and evidence conventions. |

## 2. Six decisions traced to acceptance

The [approved decisions](detailed-design.md) refine existing [rules](../requirements/business-rules.md) and [cases](../requirements/acceptance.md). The last column identifies the expected behaviour to verify after implementation.

| ID | Feature | Rule | Case | Expected result |
| --- | --- | --- | --- | --- |
| Q1 | FR-03 | BR-09 | AC-34 | Return blocking references before removal. Preserve historical destinations. |
| Q2 | FR-09 | BR-21 | AC-69 | Reject a gap. Choose an explicit offset for a repeated time. |
| Q3 | FR-13 | BR-04 | AC-29 | Four eligible states, three exclusion flags, one count per trip. |
| Q4 | FR-01 | BR-02 | AC-68 | 10 minutes, 60 seconds, 5 failures. Resend replaces the old code. |
| Q5 | NFR-01 | BR-19 | AC-64 | Revocation respects independent copies. Clearing cancels work without deleting saved candidates. |
| Q6 | FR-15 | BR-19 | AC-61 | Stop at 8 calls, 1 correction or 90 seconds. Keep the shared schedule unchanged on failure. |

## 3. Checks and evidence

See the [requirements results](../requirements/check-results.txt), [architecture results](check-results.txt), [detail results](detail-results.txt) and [review checks](review-results.txt). D01–D16 retain English and Chinese PlantUML sources and SVG previews. Their structure was checked using existing files. No new diagram or prototype run was required for this text and contract revision.

[PLAN-008](../../AI4SE/log.md) and [report section 6.2](../../AI4SE/design-summary.md) link the work commit and exported patch. MySQL execution, provider integration, deployed API behaviour, performance and system acceptance remain unverified. Stage 2.10 stays outside this approval.
