# TripSync | Overall acceptance review

**English** · [简体中文](acceptance-summary.zh-CN.md)

**2026-12-28 · Local main baseline · [b84dacb](../../AI4SE/commits/b84dacbd36ce37658d5a49f92ec5764cc35ca5ee.txt)**

**All five fixes passed regression.** The initial run had 9 passes, 3 failures and 1 partial result. The four affected cases now pass, bringing the latest results to 13/13 across both runs. The admin form observation was checked separately. Final acceptance of all 75 cases remains with the team.

[Delivery and sign-off matrix](../delivery/acceptance-matrix.md)

## Regression after the five fixes · 2026-12-28

The isolated stack ran a locally built WAR and Vue production bundle with Flyway V008. The earlier run used the baseline above. The regression used the working tree with the fixes. Controlled replies from a local model stub and a Mailpit outage exercised the actual application and MySQL transactions.

| Area | Change and regression result |
| --- | --- |
| AC-61 · Pass | The budget starts at submission. A managed timer stops blocked work, and the application checks the deadline again before storing a candidate. Delayed final and tool replies both ended in FAILED/TIMEOUT with zero candidates. The database recorded 84.2259 s and 84.2239 s respectively. These are observed durations. The configured limit is 90 s. Both users could retry successfully. Controlled-clock tests rejected replies exactly at 90 s. Cancellation, the eight-tool limit and the single correction limit still held. |
| AC-75 · Pass | AI-created proposals now notify other active members within the same transaction. Concurrent application returned 200 and 409 OUTDATED. An injected receipt failure produced the expected 500. Proposal, item, history and notice counts stayed at (0, 0, 0, 2). The candidate stayed READY. Retry produced (1, 1, 2, 3) with one proposal link for the other member. Replaying the same request added nothing. |
| AC-68 · Pass | V008 stores a reservation per email and purpose in a separate transaction. With SMTP down, registration and reset each returned 503, 429, 429 and created no usable code. Recovery respected the cooldown. At 59 s the request returned 429, at 60 s it returned 204. Two simultaneous sends yielded one 204 and one 429. Superseded, expired and exhausted codes were rejected. |
| AC-25 · Pass | Save and explicit validation identified the conflicting activity, item ID, local time range and time zone. Overlaps no longer generated a negative transfer interval. Voting, correction and publication succeeded at both desktop sizes without horizontal page overflow. |
| M12 · Pass | Switching between Users and Trips cleared the unsubmitted reason in both directions. An empty reason still blocked the operation. The member and administrator routes remained separate. |

The [backend results](evidence/regression/backend.txt) show 63 tests with zero failures, errors or skips. The new deadline tests include time spent waiting in the queue. The Vue type check and production build succeeded. The [API and database records](evidence/regression/results.jsonl) include the timer, rollback, mail and job isolation checks. The [Edge records](evidence/regression/ui.jsonl) include competing edits and retention of the unsaved form. Compare [1366 × 768](evidence/regression/conflict-1366.png) and [1920 × 1080](evidence/regression/conflict-1920.png). The original outcomes below are retained for comparison.

## Coverage by module

The [75 required scenarios](../requirements/acceptance.md) each have one primary assignment. The four work packages cover 17, 19, 19 and 20 scenarios respectively. Counts describe scope only. The last column combines team feedback and existing test records. Cross-module controls appear under their assigned module.

| Module | Assigned scenarios | Count | Evidence and limits |
| --- | --- | ---: | --- |
| M01 Accounts and access | AC-01, AC-02, AC-21, AC-27, AC-28, AC-56, AC-64, AC-68 | 8 | Profile uploads and account switching were reviewed. Live tabs synced account changes. Outage throttling passed regression. |
| M02 Trip lifecycle | AC-03, AC-04, AC-26, AC-33, AC-34, AC-35, AC-52, AC-70, AC-71 | 9 | Creation and editing ran smoothly in the walkthrough. The targeted run covers timed transitions and read latency. |
| M03 Membership and invitations | AC-05, AC-06, AC-30, AC-31, AC-32 | 5 | Review fixes cover code entry, preview and joining. Removal and transfer require separate permission checks. |
| M04 Date matching | AC-07, AC-08, AC-09, AC-10, AC-36 | 5 | No obvious issue reported. Unit tests cover scoring and earlier runtime checks cover partial confirmation. |
| M05 Proposals and places | AC-11, AC-38, AC-39, AC-67 | 4 | No obvious issue reported. Earlier checks include cover images, opening hours and place search. |
| M06 Voting | AC-12, AC-13, AC-40, AC-41 | 4 | API checks covered repeat votes, changes and withdrawals without moving scheduled items. |
| M07 Scheduling and concurrency | AC-14, AC-15, AC-16, AC-17, AC-18, AC-22, AC-23, AC-24, AC-45, AC-46, AC-47, AC-57, AC-66, AC-69, AC-75 | 15 | Overlap, repeat acknowledgement and stale edits were exercised. Concurrent writes and restart checks passed. The revised conflict message identifies the other activity. |
| M08 AI assistant | AC-37, AC-42, AC-43, AC-44, AC-58, AC-59, AC-61, AC-62, AC-63, AC-65, AC-72, AC-73 | 12 | The team reported no obvious issues across 8.1–8.8, from recommendations and multi-turn changes to preview, asynchronous tasks, sharing and version checks. The deadline failure found later passed regression after the fix. |
| M09 Publication and in-trip changes | AC-19, AC-20, AC-25, AC-48, AC-49, AC-50, AC-51, AC-74 | 8 | No obvious issue reported. Earlier runs exercised publication and reopening. |
| M10 Comments and notifications | AC-54, AC-55, AC-60 | 3 | No major issue reported. Earlier runs covered comments, notifications and the inbox. |
| M11 Map | AC-53 | 1 | No major issue reported. Earlier runs loaded the map and estimated routes. |
| M12 Platform administration | AC-29 | 1 | No obvious issue reported. Read, restriction, recovery and logging checks passed. |

## Evidence and fixes

| Source | Result | Interpretation |
| --- | --- | --- |
| [Backend test output](evidence/backend-unit-20261228.txt) | 60/60 | Fresh offline run of `mvn -o -B -ntp test` on a temporary copy of the backend source and POM, JDK 17 and Maven 3.9.16. All 11 suites ran with zero failures, errors or skips. |
| [API retest](review-m06-m07.md) | 16/16 | The earlier merged build ran the [script](../../test_m06_m07.py) including setup. The original run scored 15/16 because AC-17 omitted the acknowledgement required by AC-15. Confirming the repeat allowed the adjacent slot and returned 201. |
| [Edge browser tests](../../frontend/tests/session-invite.spec.ts) | 6/6 | The [pre-merge record](../../AI4SE/log.md) covers mocked session and invitation flows. The separate live two-tab check is recorded below. |
| [First release](first-release.md) and team walkthrough | M01–M12 | Earlier service and browser checks supplement the team’s manual observations. The walkthrough did not produce a separate execution record for each scenario. |

[PR #1](https://github.com/LQ-2005/TripSync/pull/1) supplied the voting and scheduling review. [PR #11](https://github.com/LQ-2005/TripSync/pull/11) corrected deleted-item retries and duplicate warning IDs. Docker checks returned 404 for the deleted item and required separate acknowledgements. [PR #12](https://github.com/LQ-2005/TripSync/pull/12) addressed uploads, session changes and invitations. The three test totals above use different units and overlap in coverage.

### Administration snapshot

Before the manual review, anonymous access to metrics returned 401. The review administrator received 200 from metrics, users, trips and logs. Name, email and trip-title searches found the expected records. An unmatched title returned an empty list. The database and dashboard agreed on **32 users, 24 trips and 21 active trips**. The 21 comprised 3 collecting, 13 scheduling, 4 published and 1 ongoing. The 3 completed trips were excluded. This live snapshot uses different data from the AC-29 fixture with 4 active trips. The log was initially empty. No credentials are included.

## Initial targeted acceptance run · 2026-12-28

**13 executed · 9 passed · 3 failed · 1 partial.** These are verdicts for the selected cases only. Earlier module observations remain historical evidence. The team has not signed off all 75 cases.

The isolated Docker project used the local backend image `tripsync-backend:b84dacb`, the existing frontend build, Nginx, Open Liberty, MySQL 8.4, Mailpit and headless Edge. The accounts and trips were synthetic. A local model stub returned controlled tool requests, invalid replies and delayed drafts through the normal model adapter. The application ran its own job lifecycle, authorisation, validation and writes. No external model quality or production email delivery was measured.

| Case | Focus | Result | Observed behaviour |
| --- | --- | --- | --- |
| AC-21 | Roles | Pass | Ordinary members could edit items and their own availability, vote, comment and leave. Organiser-only calls returned 403. Another trip’s organiser and a platform-only admin received 404 on private resources. Denied operations left trip versions unchanged. A private job and candidate returned 200 only for the owner. |
| AC-22 | Concurrent edits | Pass | Same item and version returned 200 and 412. The losing Edge form retained its edited start time. Different items both returned 200. Overlapping additions returned 201 and 409 with one saved item. |
| AC-23 | Publication order | Pass | Editing first made the previous publication preview stale (409 OUTDATED). Publishing after a fresh review succeeded. A late edit returned 409 and the published itinerary stayed unchanged. |
| AC-24 | Restart | Pass | Stopped the backend, restarted MySQL with its volume intact, then restarted the backend and logged in again. All 10 snapshot sections matched, including 3 members, 1 restriction, dates, 1 ballot, 3 ordered items, 2 feedback rows, publication and 13 history entries. Feedback was compared in storage because the review API filters by current revision. |
| AC-25 | Desktop usability | Fail | At 1366 × 768 and 1920 × 1080, voting, correcting an overlap and publishing succeeded without page overflow. A conflicting save returned 409 with a generic message. Explicit validation returned both IDs, but the form showed only a warning code and did not identify the other activity by name or time. |
| AC-26 | Trip detail reads | Pass | 10 members, 30 proposals, 7 days. All 100 measured requests succeeded within 2 seconds after 5 warm-ups. The target was at least 95. |
| AC-29 | Administration | Pass | One trip in each state plus expired, suspended and deleted scheduling fixtures yielded 4 active trips. The two-city trip counted once. Search, six months of registrations, state distribution and destinations were checked. Restrictions blocked login and trip access with 403. Both recovered with 200. Active count moved 4 → 3 → 4. All four audit entries included actor, target, time and reason. |
| AC-51 | Trip clock | Pass | Shifted fixture dates and item timestamps together. Observed PUBLISHED → ONGOING through SQL without a trip read. The past edit returned 409. Local AI preview left the plan intact. Confirming moved a future item from 09:00 to 14:00 with AGENT history and no republication. After shifting past the end, a read showed COMPLETED and editing returned 409. |
| AC-56 | Route isolation | Pass | Edge redirected an ordinary member to /trips and displayed the admin layout only at /admin for the administrator. Four admin reads and one write by the member returned 403. The administrator’s private trip list was empty. |
| AC-59 | Task isolation | Pass | Simultaneous submissions for the same user and trip returned 202 and 409 JOB_ACTIVE. Another member and another trip completed independently. While the assistant waited for a delayed reply, its send button was disabled and a vote succeeded before the reply. |
| AC-61 | AI limits | Fail | Cancellation persisted after a late reply. A ninth tool request and a second invalid output stopped with BUDGET_EXCEEDED and INVALID_OUTPUT. Retry input survived. Job 5 timed out only after 133.3240 s. Job 12 accepted a final response at 101.1229 s and reached COMPLETED. Both exceeded 90 s. No shared items were added. |
| AC-68 | Mail outage | Fail | With Mailpit stopped, registration and reset each returned 503 three times within 60 seconds. No challenge row survived to enforce the retry interval. Invalid activation and reset were denied and existing login worked. With mail available, 59 s returned 429, 60 s returned 204, the old code failed, and the new code worked. Expiry at 10 minutes and exhaustion after 5 mistakes worked. |
| AC-75 | Atomic application | Partial | Two full plans at revision 1 returned 200 and 409 OUTDATED. A temporary database constraint rejected the application receipt before commit. The request failed with 500 as intended. Versions and row counts were unchanged, the candidate stayed READY and retry returned 200. The successful AI application created a proposal, an item and two history entries but no proposal notification. A manual proposal in the same trip generated one. Notification rollback remains unproven. |

### Reproduction and evidence

- [API and database observations](evidence/special/results.jsonl) and [browser observations](evidence/special/ui.jsonl) use the case numbers above. In the live two-tab test, signing out cleared the other tab’s profile. Signing in with the second test account replaced the previous identity. A separate usability issue remains in administration. An unsent restriction reason carried from Users to Trips.
- [1366 × 768](evidence/special/conflict-1366.png) and [1920 × 1080](evidence/special/conflict-1920.png) show the save error and the explicit validation panel respectively. The second activity was moved onto the first, then corrected and published. Validation also suggested a negative transfer interval for the overlap.
- [Before restart](evidence/special/before.json) and [after restart](evidence/special/after.json) contain the synthetic trip data. The [injected failure](evidence/special/constraint.txt) came from a temporary check on the candidate’s `request_receipt.result_ref`. Removing the check allowed a retry. Counts for proposals, occurrences, changes and notices were (0, 0, 0, 2) before and after failure and (1, 1, 2, 2) after retry.
- [All 105 timings](evidence/special/reads.json) cover sequential authenticated `GET /api/v1/trips/17` calls over loopback through Nginx, including response decoding. Intel Core i7-14650HX, 24 logical processors, 16.94 GB host RAM, Docker 24 CPUs and 8.20 GB. Excluding warm-ups, median 9.353 ms, nearest-rank P95 28.106 ms, P99 31.656 ms, maximum 32.921 ms. This is a local single-client test.
- For code expiry and resend boundaries, the test shifted stored issue and expiry timestamps. SMTP outage tests stopped and restarted only the isolated Mailpit service. Delivery recovered with HTTP 204. For the AI deadline, compare the model-call log with the persisted job times in the API evidence. Job 6 completed at 89.3356 s, while job 12 received two delayed responses and completed beyond the limit.

### Original recommendations addressed in regression

1. Enforce the remaining time budget during model calls and recheck it before accepting a draft. Retest both a late tool response and a late final answer.
2. Keep the resend cooldown effective when mail delivery fails. Verify both registration and reset during an outage and after recovery.
3. Identify the conflicting activity directly on save. Clear unsent admin reasons when switching forms.
4. Check the AI proposal notification against BR-25. Retest successful delivery to another member, then force a rollback and verify no notice survives.

The first run used unchanged business code. The subsequent fixes retained the original acceptance thresholds.
