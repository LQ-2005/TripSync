# TripSync | Architecture decisions

**English** · [简体中文](architecture-decisions.zh-CN.md)

[Architecture](system-architecture.md) · [Traceability](architecture-review.md) · [Business rules](../requirements/business-rules.md) · [AI4SE](../../AI4SE/log.md)

The team selected the directions below. Numeric defaults, internal state names, conflict detection details and operational policies are implementation proposals unless the team explicitly selected them. Revisit them during testing.

## AR-01 · One Vue project, two layouts

Share authentication, request code and reusable controls. Separate member routes from /admin and apply independent navigation. A second frontend would duplicate builds. A single shared menu would mix planning with moderation. Enforce authorisation again at the server.

## AR-02 · Desktop release

The team narrowed the responsive proposal to desktop due to limited development time. Support varying desktop windows. Proposed checks use 1366 × 768 and 1920 × 1080. Check the sidebar, calendar, review controls and admin tables. Defer dedicated tablet and phone layouts, PWA installation, offline content and system push. Keep in-app notices.

## AR-03 · Version checks and polling

Poll only versions needed by the visible page. Fetch changed resources on demand and offer manual refresh. Back off on failure, slow or pause when hidden and check on focus. Keep local edits separate for comparison. Manual refresh alone delays discovery, while repeatedly fetching the entire plan costs bandwidth. WebSocket collaboration is deferred.

| Initial seconds | Views |
| --- | --- |
| 10 | Availability, votes, schedule, publication review |
| 15 | Proposals, comments, roster |
| 30 | Notifications |
| 60 | Admin metrics |

## AR-04 · Contextual planning sidebar

A single agent handles typed requests and page shortcuts. Display the trip, day and selected activity before sending. Clear scope when switching trips. Use read-only tools for dates, places, votes, routing and schedule checks. Cards open a place, proposed activity or full difference view. A dedicated full-screen assistant and several independent agents would duplicate context and controls.

## AR-05 · Background planning and cancellation

Short lookups and simple questions wait in their component. Persist complex plans, bulk recommendations and optimisations as background jobs with real step names, cancellation and completion notices. Expose history inside the sidebar. Atomically reserve one PENDING or RUNNING job per member and trip. Bound total concurrency separately. Allow independent users and trips. Never hold a trip lock during generation.

![D08 Job and candidate lifecycles](diagrams/08-planning-states.svg)

[PlantUML source](diagrams/08-planning-states.puml)

Cancellation wins only while a task is active. Ignore late replies after cancellation and release the slot exactly once. The underlying provider may still charge. A successful task can later have an outdated result. Failed or cancelled work can be retried as a new job.

## AR-06 · Private thread, shareable snapshots

A shared chat would mix personal requests. Keep one recoverable thread per member and trip. Send only relevant recent context. Allow clearing the thread. A version explicitly shared with members excludes raw dialogue. Other members may copy it into their own thread or apply a valid snapshot after confirmation. Copies may change independently. The author can revoke the share. Sharing is separate from candidate validity. No public link, plan voting or multiple threads in this release.

## AR-07 · Service outages

A model outage should leave travellers with a usable planning tool. Offer a labelled Java planner alongside manual editing and retry. A proposed greedy pass protects fixed entries, places higher-ranked feasible activities in free slots and reports exclusions. It uses existing proposals and makes no new factual claims. The shared validator checks both paths. A fallback demonstration alone cannot establish live SE4AI integration.

A single fixed buffer would conceal cross-city risk. Follow BR-21 for distance tiers and unknowns. Missing map or place data leaves list and manual entry available. Never infer closure from unknown hours. SMTP failure preserves verification and allows a limited retry. See [deployment safeguards](deployment-architecture.md).

## AR-08 · Local times and the trip clock

Store local date, time and region for each endpoint. Compare actual instants. Default the trip clock to the first city. Proposed policy allows organiser adjustment before publication with impact preview. Changing a device clock cannot alter state. At local midnight on the start day a published trip begins. At midnight after the final day it completes. Reconcile on access and key writes plus a proposed five-minute sweep. Apply a transition only once. Late publication during the trip enters Ongoing directly.

![D09 Trip lifecycle](diagrams/09-trip-states.svg)

[PlantUML source](diagrams/09-trip-states.puml)

Expiry is a flag. The organiser can repair an expired undecided window without losing valid responses. Selected dates cannot return to negotiation. An unpublished expired plan never counts as completed.

## AR-09 · Concurrent edits and publication

Allow edits through generation and review. During final submission lock the trip briefly and recheck the latest committed schedule. A stale item returns the latest record for comparison with the preserved form. Two overlapping inserts cannot both succeed. Compatible independent edits can both commit.

| Input change | Candidate behaviour |
| --- | --- |
| Dates, relevant zone, referenced deletion, core details or duration, material schedule dependency | Reject as outdated. Preserve the owner’s instructions and regenerate a new revision for preview. |
| Vote, extra proposal or changed roster with access intact | Show the difference. Offer regeneration or continued validation. |
| Trip title, cover, ordinary comment or avatar | Continue. These alone do not invalidate the candidate. |

A full plan compares the schedule revision. For a local plan compare the selected range’s membership and versions, referenced proposal inputs, overnight intersections and adjacent transfer constraints. Requery the range to detect inserts. An unrelated edit on day 5 cannot invalidate day 2 by itself. Access denial or a blocking conflict takes precedence over the table.

Publication checks the current organiser, state and plan. Refresh after material changes. New or changed risks and new suggestions require acknowledgement. Changed or withdrawn feedback triggers an alert. Confirmations without advice update the count. Ordinary comments do not veto release. See [both transaction sequences](system-architecture.md).
