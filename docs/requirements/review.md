# TripSync | Requirements review

**English** · [简体中文](review.zh-CN.md)

**25 of 25 business decisions recorded.** The project representative reviewed the alternatives with AI in sequence. The [log](../../AI4SE/log.md) preserves selected dialogue. This records decisions and document checks. It makes no claim of a separate group test session, named attendees or a working application.

## Decision to scenario index

Use the ID in the [rules](business-rules.md) and [scenarios](acceptance.md). OPT-01 is optional.

| Decision | Reviewed topic | Requirements | Cases |
| --- | --- | --- | --- |
| BR-01 | Roles across trips | FR-04, NFR-01 | AC-21 |
| BR-02 | Email accounts | FR-01 | AC-01, AC-02, AC-27 |
| BR-03 | Profile | FR-02 | AC-28 |
| BR-04 | Platform administration | FR-13, NFR-01 | AC-21, AC-29 |
| BR-05 | Creation | FR-03, NFR-05 | AC-03, AC-04, AC-26 |
| BR-06 | Invitations | FR-04 | AC-05, AC-06 |
| BR-07 | Leaving and removal | FR-04, NFR-03 | AC-24, AC-30, AC-31 |
| BR-08 | Ownership transfer | FR-04 | AC-32 |
| BR-09 | Information, deletion and cancellation | FR-03 | AC-04, AC-33, AC-34 |
| BR-10 | Availability | FR-05 | AC-07, AC-08, AC-10, AC-36 |
| BR-11 | Partial responses | FR-05 | AC-08, AC-09 |
| BR-12 | Consecutive windows and recommendations | FR-05 | AC-07, AC-09, AC-10, AC-36 |
| BR-13 | Late joins and date changes | FR-03, FR-04 | AC-06, AC-34, AC-35 |
| BR-14 | Manual and AI-assisted proposals | FR-06, FR-15 | AC-11, AC-37, AC-38 |
| BR-15 | Proposal integrity | FR-06, FR-08, FR-04 | AC-15, AC-31, AC-38, AC-39 |
| BR-16 | Named ballots | FR-07 | AC-12, AC-40 |
| BR-17 | Preference score | FR-07, FR-15 | AC-13, AC-40, AC-41, AC-42 |
| BR-18 | Ballot lifetime | FR-07, FR-12 | AC-12, AC-13, AC-20, AC-41, AC-49 |
| BR-19 | Planning agent | FR-08, FR-15 | AC-42, AC-43, AC-44 |
| BR-20 | Repeat visits | FR-08, FR-06 | AC-14, AC-15, AC-39 |
| BR-21 | Three levels of validation | FR-09, FR-14, FR-15, NFR-04, FR-12 | AC-16, AC-17, AC-18, AC-25, AC-44, AC-45, AC-46, AC-49 |
| BR-22 | Concurrent edits and history | FR-08, FR-12, FR-15, NFR-02, NFR-03 | AC-22, AC-23, AC-24, AC-43, AC-44, AC-47 |
| BR-23 | Review before publication | FR-12, FR-15, NFR-02, NFR-03, NFR-04 | AC-19, AC-23, AC-24, AC-25, AC-48, AC-49, AC-50 |
| BR-24 | Six travel states | FR-03, FR-08, FR-12, FR-15 | AC-20, AC-50, AC-51, AC-52 |
| BR-25 | Map, notifications and comments | FR-10, FR-11, FR-14, FR-16 | AC-53, AC-54, AC-55, OPT-01 |

## Changes from the initial draft

- A single pending member no longer blocks date selection. Early confirmation is possible, but no replies or universal unavailability prevent selection.
- A fixed trip skips collection. A late joiner accepts selected dates. Modifying dates moves the plan without restarting the poll.
- Replace vote-count sorting with weighted preferences and a participation threshold. Repeated visits share one proposal. The last occurrence must be removed before a core edit.
- In-app AI is core. The draft must survive rejected, stale and invalid suggestions. Shared changes require prior human approval. A warning cannot override a hard conflict.
- Publication protects the plan but can be reopened before departure. During travel only unstarted activities are editable. Suspension and cancellation have different recovery rules.

## Design follow-ups, not additional approvals

| Topic | What still needs specification |
| --- | --- |
| Local dates | Choose the clock for cross-zone trips and a rule for changes to destination cities with linked proposals. |
| Integrations | Select place, mapping, routing, email and AI providers. Set the fallback transfer buffer, missing-data behaviour and email code lifetime. |
| Concurrency | Define dependency tracking for partial AI updates and what happens to confirmation if a member submits a new review while publication is pending. |
| Metrics | Agree how to count active trips, verify proposed screen widths and benchmark targets, and define expiry for a flexible trip whose dates were never selected. |

## Reproduce the checks

Run `python docs/requirements/check.py` and `python tools/check_bilingual.py` at the repository root. See [recorded checks](check-results.txt). These checks cover the index, links and selected examples. Run the acceptance scenarios separately against the implementation.
