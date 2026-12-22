# TripSync | Requirements review

**English** · [简体中文](review.zh-CN.md)

**25 of 25 business decisions recorded.** The project representative reviewed the alternatives with AI in sequence. The [log](../../AI4SE/log.md) preserves selected dialogue. This records decisions and document checks. It makes no claim of a separate group test session, named attendees or a working application.

## Decision to scenario index

Use the ID in the [rules](business-rules.md) and [scenarios](acceptance.md). OPT-01 is optional.

| Decision | Reviewed topic | Requirements | Cases |
| --- | --- | --- | --- |
| BR-01 | Roles across trips | FR-04, NFR-01 | AC-21, AC-56 |
| BR-02 | Email accounts | FR-01 | AC-01, AC-02, AC-27, AC-68 |
| BR-03 | Profile | FR-02 | AC-28 |
| BR-04 | Platform administration | FR-13, NFR-01 | AC-21, AC-29, AC-56 |
| BR-05 | Creation | FR-03, NFR-05 | AC-03, AC-04, AC-26, AC-70 |
| BR-06 | Invitations | FR-04 | AC-05, AC-06 |
| BR-07 | Leaving and removal | FR-04, NFR-03, NFR-01 | AC-24, AC-30, AC-31, AC-64 |
| BR-08 | Ownership transfer | FR-04 | AC-32 |
| BR-09 | Information, deletion and cancellation | FR-03 | AC-04, AC-33, AC-34, AC-71 |
| BR-10 | Availability | FR-05 | AC-07, AC-08, AC-10, AC-36 |
| BR-11 | Partial responses | FR-05 | AC-08, AC-09 |
| BR-12 | Consecutive windows and recommendations | FR-05 | AC-07, AC-09, AC-10, AC-36 |
| BR-13 | Late joins and date changes | FR-03, FR-04 | AC-06, AC-34, AC-35 |
| BR-14 | Manual and AI-assisted proposals | FR-06, FR-15 | AC-11, AC-37, AC-38, AC-67 |
| BR-15 | Proposal integrity | FR-06, FR-08, FR-04 | AC-15, AC-31, AC-38, AC-39, AC-67 |
| BR-16 | Named ballots | FR-07 | AC-12, AC-40 |
| BR-17 | Preference score | FR-07, FR-15 | AC-13, AC-40, AC-41, AC-42, AC-65, AC-73 |
| BR-18 | Ballot lifetime | FR-07, FR-12 | AC-12, AC-13, AC-20, AC-41, AC-49, AC-74 |
| BR-19 | Planning agent | FR-08, FR-15, FR-11, NFR-03, NFR-01, NFR-02 | AC-42, AC-43, AC-44, AC-58, AC-59, AC-60, AC-61, AC-62, AC-63, AC-64, AC-65, AC-72, AC-75 |
| BR-20 | Repeat visits | FR-08, FR-06 | AC-14, AC-15, AC-39 |
| BR-21 | Three levels of validation | FR-09, FR-14, FR-15, NFR-04, FR-12 | AC-16, AC-17, AC-18, AC-25, AC-44, AC-45, AC-46, AC-49, AC-65, AC-66, AC-69 |
| BR-22 | Concurrent edits and history | FR-08, FR-12, FR-15, NFR-02, NFR-03 | AC-22, AC-23, AC-24, AC-43, AC-44, AC-47, AC-57, AC-63, AC-72, AC-73, AC-75 |
| BR-23 | Review before publication | FR-12, FR-15, NFR-02, NFR-03, NFR-04 | AC-19, AC-23, AC-24, AC-25, AC-48, AC-49, AC-50, AC-74, AC-75 |
| BR-24 | Six travel states | FR-03, FR-08, FR-12, FR-15 | AC-20, AC-50, AC-51, AC-52, AC-70, AC-71 |
| BR-25 | Map, notifications and comments | FR-10, FR-11, FR-14, FR-16, NFR-01, FR-06, FR-01 | AC-53, AC-54, AC-55, AC-60, AC-64, AC-67, AC-68, OPT-01 |

## Changes from the initial draft

- A single pending member no longer blocks date selection. Early confirmation is possible, but no replies or universal unavailability prevent selection.
- A fixed trip skips collection. A late joiner accepts selected dates. Modifying dates moves the plan without restarting the poll.
- Replace vote-count sorting with weighted preferences and a participation threshold. Repeated visits share one proposal. The last occurrence must be removed before a core edit.
- In-app AI is core. The draft must survive rejected, stale and invalid suggestions. Shared changes require prior human approval. A warning cannot override a hard conflict.
- Publication protects the plan but can be reopened before departure. During travel only unstarted activities are editable. Suspension and cancellation have different recovery rules.

## v1.1 · Architecture reconciliation

The [change matrix](../design/architecture-review.md) links AR-01 through AR-09 to the original decisions and cases. Desktop replaces mobile acceptance. A private candidate can persist across sessions without altering the shared schedule. Relevant dependency changes invalidate a plan, while a vote change normally gives advice. A trip can adjust an expired candidate range only before date selection.

## v1.2 · Approved design details

The [review matrix](../design/design-review.md) traces the six decisions to the rules and cases. City references, ambiguous times, active counts, email-code limits, shared copies and the planning budget now have acceptance criteria. Provider access, desktop behaviour and response times require runtime verification.

## Reproduce the checks

Run `python docs/requirements/check.py` and `python tools/check_bilingual.py` at the repository root. See [recorded checks](check-results.txt). These checks cover the index, links and selected examples. Run the acceptance scenarios separately against the implementation.
