# TripSync | Business rules

**English** · [简体中文](business-rules.zh-CN.md)

**Release 1 · 25 decisions.** BR identifies a review decision, FR identifies a feature. See the [traceability table](review.md) for scenarios. The rules below supersede the initial draft.

## 1. Accounts and roles

### BR-01 · Roles across trips

The platform has an administrator role. Each trip has exactly one organiser and its other members are participants. The creator starts as organiser. Organisers also count as members for availability, votes and editing. Roles are trip-specific. There is no co-organiser role.

### BR-02 · Email accounts

Require a display name, unique email (trimmed and case-normalised), password and matching confirmation. Verify the registration code sent by email before activating the account. Sign in with email and password. Sign out ends the session. A verified email code enables password reset. Provision admin accounts separately. No public role selection or third-party sign-in.

**Q4.** Registration and password reset codes expire after 10 minutes. Allow resend after 60 seconds. Resending invalidates the previous code for the same email and purpose. Reject a code after 5 failed attempts or one successful use.

### BR-03 · Profile

Members may edit their name and avatar, change their password and view their email, registration time and counts of trips created, joined and completed. Omit personal bios, interest tags and stored travel preferences. Planning settings belong to a planning request.

### BR-04 · Platform administration

Administrators can list and search users and trips, disable or restore accounts, and suspend or restore trips. Record significant actions. Show user, trip and active-trip totals, registration trends, trip status distribution, popular destinations and recent actions. Admin access alone exposes basic details only. It grants no access to passwords, private itinerary details, editing or proxy voting. Lifting a suspension does not undo a cancellation.

Travellers and administrators use separate desktop layouts and routes in one web application. Check administrative permissions on the server. Neither an organiser nor an administrator may read another member’s private planning history.

**Q3.** Count each Collecting, Scheduling, Published or Ongoing trip once. Exclude expired, suspended and deleted trips, irrespective of destination or member counts.

## 2. Trips and membership

### BR-05 · Creation

Require a name, one or more destination cities, a date mode and a valid inclusive date range. Description and cover are optional with a default cover. Cities form a list without compulsory sub-trips. Fixed trips calculate duration and enter Scheduling immediately. Flexible trips enter Collecting and require a whole number D of days from 1 through the candidate range length. The creator joins automatically. List only the user's own trips with destination, state and role.

Default the trip clock to the first destination’s regional time zone. Show the chosen zone. The organiser can adjust it before publication, with a preview of affected date boundaries. Device time never controls travel status.

### BR-06 · Invitations

Only the organiser generates or resets the reusable code and link. Reset invalidates both older forms. A recipient signs in or registers, returns to the invitation and confirms joining. No separate approval. During Collecting and Scheduling the organiser can also search existing active accounts by display name or email (with the email masked in results) and add one directly as a member without a link; a single-character query matches a complete display name only and never a partial email address, while longer queries match display names or email addresses; the added account receives an in-app notice, restricted accounts stay excluded until the restriction is lifted, and an existing member cannot be added twice. Show only the information needed for a valid invitation. Invalid invitations reveal no private details. Reuse cannot duplicate or change a role. No email invitations in release 1.

### BR-07 · Leaving and removal

During Collecting and Scheduling, members can see the roster and basic profiles. Participants can leave. The organiser can remove a participant. Revoke access, discard that person's availability and votes, and recompute applicable matches, totals and participation rates. Preserve activities, proposals and history. The organiser manages orphaned proposals. A leaver can rejoin with a valid invitation. A removed person also needs the organiser to lift their restriction, even after a code reset.

### BR-08 · Ownership transfer

An organiser must transfer before leaving. Select a different current participant and confirm once more. Transfer all organiser powers and demote the former organiser to participant in one operation. The recipient need not approve. No sole-member transfer. Preserve proposals, votes and plans. Never leave zero or two organisers.

### BR-09 · Information, deletion and cancellation

Only the organiser may change name, cover, description and cities during Collecting or Scheduling. Candidate dates and D may change only while Collecting. Retain still-valid availability and recalculate. For selected dates see BR-13. The organiser may cancel while Collecting, Scheduling or Published. Only a trip nobody else has ever joined can be soft-deleted. Once another person has joined, even if they leave, cancellation is the only removal option. Require a second confirmation for either action. Hide deleted records from lists. Cancelled trips keep the full history read-only. No recovery in this release.

**Q1.** Reject removal of a destination while an active proposal or either endpoint of a transport item refers to it. List the blocking references. Resolve them by reassignment or removal under the existing protection rules before retrying. Keep at least one city and preserve historical links.

## 3. Choosing dates

### BR-10 · Availability

For flexible trips, mark each candidate day Available, Maybe or Unavailable on a calendar. Support range selection, all available, all unavailable and a submission summary. Before selection members can replace only their own responses. Explicitly unavailable throughout is a submitted response. No reply is a separate status.

### BR-11 · Partial responses

Show progress and outstanding names to all members. After the first submission, update recommendations on changes and mark them provisional until everyone replies. Unsubmitted members have no weight. Only the organiser selects dates. Recheck current membership and responses at confirmation. Require a second confirmation if anyone has yet to respond.

### BR-12 · Consecutive windows and recommendations

Enumerate every D-day window inside the inclusive range, including overlapping windows. For each respondent, any Unavailable day rules out the entire window for that person. Otherwise any Maybe means coordination is needed. All Available means confirmed availability.

| Rank | Condition | Selection |
| --- | --- | --- |
| 1 · Perfect | All respondents available | Allowed |
| 2 · Flexible | Nobody unavailable, at least one Maybe | Allowed |
| 3 · Partial | Some but not all unavailable | Confirm again |
| 4 · Unavailable | All respondents unavailable | Block |

Score = (100 × available + 50 × maybe + 0 × unavailable) / respondents. Sort by rank first, then descending score, then earlier start. Show counts, reasons and coordination dates alongside pending replies. With no respondents show no result. If full agreement is unavailable, suggest a shorter feasible stay when one exists or broadening the search range. The organiser decides whether to change the request. Early confirmation still follows BR-11.

### BR-13 · Late joins and date changes

Both modes accept new members during Scheduling after they explicitly accept the selected dates; a direct invitation added by the organiser admits the account immediately and its notice points to the selected dates. Preserve dates, items and votes, update participation and skip rematching. To change selected dates, the organiser reviews the impact and confirms twice. Use saved availability to flag conflicts or unknown dates. Shift items by relative day with local times intact. Append empty days when longer. Return items outside a shortened range to the unscheduled list with their proposals and votes intact. Do not reopen availability collection.

## 4. Proposals and voting

### BR-14 · Manual and AI-assisted proposals

Members can enter an activity, look up a known place, or ask in natural language for several options. Require name, category, one trip city, location and a positive duration in whole minutes. Optional fields are one cover, recommendation or description, reference URL and preferred period (anytime, morning, noon, afternoon, evening or night). Store proposer and creation time. Dates and exact times come later.

Use Sightseeing, Food & Dining, Shopping, Entertainment, Accommodation, Transportation or Other. Retrieve factual details such as name, address, coordinates, source, permitted image and opening hours from a place service where available. Leave unknown facts blank. Label AI descriptions, reasons, time-of-day and duration suggestions. Let the user edit and confirm before submission. Manual entry remains available during outages.

If lookup fails, accept a manual location without coordinates. Let the author request enrichment later. Confirm changes to core information under BR-15 before saving.

### BR-15 · Proposal integrity

Only the proposer or organiser may edit or delete a proposal. Changes to name, category, city or location require confirmation and reset its votes. Changes to cover, description, reference, suggested duration or preferred period preserve votes. Confirm deletion of a voted proposal. First remove **every** scheduled occurrence before deletion or a core change. Compare available place IDs, names, city, address and coordinates to suggest similar proposals. Offer to view the existing one or proceed anyway.

### BR-16 · Named ballots

Each member, including the organiser and proposer, has one equally weighted choice per proposal. Do not vote automatically. Only the voter can change it. Members alone see names by choice, counts, percentages, participation progress and comparisons across activities. Show Interested, Neutral, Against and Not voted separately. Refresh after every change.

### BR-17 · Preference score

Participation = votes cast / current members. Score = (100 × Interested + 50 × Neutral + 0 × Against) / votes cast. Exclude non-voters. With no votes show no score. Below 50% participation display any provisional score but mark the recommendation Waiting. At or above 50% use the following thresholds before rounding.

| Score | Recommendation |
| --- | --- |
| 80–100 | Highly recommended |
| 60 to below 80 | Recommended |
| 40 to below 60 | Discuss |
| Below 40 | Low priority |

The agent uses the score as a preference signal. Members may schedule any proposal. Changes update the score, grade and warnings only. Never add, move or delete an item on the strength of votes alone.

### BR-18 · Ballot lifetime

Voting stays open throughout Collecting and Scheduling, including for scheduled activities. Unlimited changes and withdrawals are allowed. Duplicate submissions cannot add votes. Publishing or cancelling locks ballots. Reopening restores voting with prior choices retained. Warn before publication about scheduled activities with no votes, participation below 50% or scores below 40. These warnings never veto publication.

## 5. Planning and collaboration

### BR-19 · Planning agent

Any member may generate a full draft in one action or refine selected days or items through multiple turns. Offer pace, daily hours, maximum activities per day, meal and rest breaks, preservation of existing items and free-text constraints. Respect the chosen scope. Use destinations, dates, votes, distances, suggested durations, hours, time preferences and existing items. Explain choices and omissions.

Offer an existing-proposals-only mode and an opt-in mode for new places. Label new suggestions with reasons and sources. Create an unvoted proposal for each accepted addition only when applied. Present additions, moves, removals and unchanged items before any shared write. The member can discard, refine or confirm. Java rechecks membership, state, versions and schedule. Reject or repair unsafe proposals and preview any changed result again. Apply confirmed changes together or leave the draft unchanged. The agent cannot confirm or publish.

**Interaction.** One collapsible trip sidebar and page shortcuts use a single agent with read-only tools. Show the active trip, day and activity. Let the user change or clear the selection within the trip. Cards support place lookup, proposed activities and plan comparison. There is no separate full-screen chat.

**Execution.** Simple requests wait in their own panel. Complex generation and optimisation run in the background with one pending or running planning job per member and trip. Others can plan independently. Closing the page does not cancel a job. Show actual steps and task history in the sidebar. Notify the requester on success. On cancellation or failure preserve instructions for retry and ignore late results. Task states are PENDING, RUNNING, COMPLETED, FAILED and CANCELLED.

**Privacy.** Keep one persistent private conversation per member and trip. Restore it after login. Its owner can clear it and start again. Only an explicit share exposes a fixed plan snapshot to current members. Exclude prompts, private messages and private task details. Notify recipients. They can copy and refine a private version or preview and apply a valid snapshot under the usual checks. The author can revoke the share. Revoke trip access on departure, including old links. Revocation does not undo an applied plan.

**Versions.** Candidates move from READY to APPLIED, OUTDATED or DISCARDED. An outdated candidate can be discarded or regenerated as a new version. A completed job stays completed even when its result becomes stale. PRIVATE and SHARED describe visibility separately. Keep the confirming member and source in applied history. Closed trips permit history only.

**Model outage.** Offer retry, manual scheduling or explicitly labelled Java rule-based planning. Rank existing proposals by preferences, preserve requested fixed entries and fit duration, daily limits, breaks, known hours and transfers. Explain omissions. Do not claim language understanding or suggest new places in this mode. Both paths require the same checks, preview and human confirmation.

**Q5.** Revoking a share leaves independent private copies accessible to their owners while they remain members. Clearing a thread deletes its messages and cancels pending or running generation. Keep saved candidates and applied history. Late results cannot repopulate the cleared thread.

**Q6.** Each complex planning request initially permits at most 8 tool calls, 1 correction and 90 seconds in total. Stop when a further step would exceed a limit. Offer retry, manual planning or the Java planner without changing the shared itinerary.

### BR-20 · Repeat visits

One proposal can have multiple occurrences. Share source details and votes. Each occurrence owns its date, start, end and notes. Allow different days freely and warn before same-day repeats. Overlap rules still apply. Removing one occurrence preserves all others. Order the plan by day and time, including empty days.

### BR-21 · Three levels of validation

Use destination-local dates and minute precision. Accommodation, Transportation and Other may cross midnight. Only Accommodation is exempt from ordinary overlap checks. All entries need valid dates and times. In edits exclude the current item from self-comparison. Compare full intervals including night travel. Adjacent endpoints are allowed.

| Level | Conditions | Effect |
| --- | --- | --- |
| Error | Non-positive duration, out of trip, forbidden overnight or overlapping occupied intervals | Block save, application and publication. Identify conflict and keep prior data. |
| Warning | Same-day repeat, insufficient transfer time or known closing hours | Explain and allow explicit confirmation. |
| Suggestion | Dense day, long detour or empty day | Offer optional improvements. |

Use a route estimate for different places when available, otherwise a labelled estimate from the rules below. No forced buffer at the same place. Check date-specific hours and closure days when known. Unknown hours do not imply closure. Apply these rules to manual and AI changes. A correction that still fails cannot be applied.

Transport records departure and arrival locations, local dates, minutes and regional zones independently. Compare actual instants for duration, ordering, started status and overlap. Estimate the next transfer from the arrival location. Tokyo 10:00 (UTC+9) to Bangkok 15:00 (UTC+7) on the same day takes 7 hours.

When no route is available use the following initial advisory settings. Use permitted straight-line distance only. Never present a rule as a live route or block solely on the buffer.

| Condition | Buffer in minutes |
| --- | --- |
| Same place | 0 |
| Same city, up to 1 km, over 1 to 5 km, over 5 to 15 km, over 15 km | 15, 30, 60, 90 respectively |
| Same city, no usable coordinates | 30 |
| Different cities | At least 120 for screening, ask the traveller to check |
| Relationship unknown | Unknown, request manual review |

**Q2.** Reject a local time that does not exist in its region. If a local time maps to two instants, require a choice of valid offset for that endpoint. The trip clock still governs lifecycle dates.

### BR-22 · Concurrent edits and history

Use optimistic locking. Check a single edit or removal against its item revision. Validate all writes against current scheduling constraints, including simultaneous inserts. Different items may save independently if compatible. Reject stale overwrites and retain unsaved input for comparison. Maintain a plan revision for date shifts, publication and full AI drafts. Check affected revisions and dependencies for partial plans. Reject stale AI results, retain instructions, regenerate against current data and preview again.

Show members a lightweight history with actor, time, action, object, important before/after values and manual or AI-assisted origin. Record the confirming person for AI changes. No rollback or live WebSocket editing in this release.

**Synchronisation.** Poll versions for the active view and allow manual refresh. Suspend or slow polling when hidden and recheck on return. Refresh changed data during browsing. While editing, preserve input, show the latest differences and offer either the current record or a new edit based on it. Never silently merge or overwrite.

**Impact.** A changed date, relevant zone, referenced proposal deletion, core detail or duration change, or relevant schedule change invalidates a candidate. A full plan depends on the whole schedule. A local change depends on its scope, new or deleted items there and adjacent overnight or transfer constraints. An unrelated day stays independent. Votes, additional proposals and roster changes normally warrant a notice and optional regeneration. Names of trips, covers, comments and avatars alone have no effect. Lost access, a forbidden state or a hard conflict always blocks the operation.

## 6. Publication and the trip lifecycle

### BR-23 · Review before publication

During Scheduling, each member can confirm the current plan, request changes with a short comment, or leave their status pending. Display progress. Material changes to dates, times or scheduled items, including an applied AI revision, invalidate earlier confirmations but preserve their history. Name, cover, description, votes and unscheduled proposals alone do not. No separate approval state or unanimity requirement.

The organiser reviews one consolidated page. Block empty, invalid, conflicting or stale plans. Include BR-18 and BR-21 warnings, pending members and change requests. Allow proceeding after warnings. Optional AI optimisation still requires preview and consent. Recheck the current version and publish only on the organiser's explicit action. A stale preview must be refreshed. Publication is private to members.

Keep editing open during review. If the schedule or dates change, stop and refresh the review. If there is a new or changed warning or a new suggestion from a member, show it and require organiser acknowledgement. Update changed or withdrawn feedback with an alert. Refresh simple confirmations silently. New comments or covers alone do not block. On final submission serialise the checks and write. Reject a late edit after publication closes editing.

### BR-24 · Six travel states

See the [state and permission tables](SRS.md). Before departure, only the organiser can reopen a published trip after a second confirmation. Return to Scheduling with the same dates, proposals, votes and items. Reset confirmations, retain history and require publication again. This does not restart date negotiation.

A published trip becomes Ongoing on the start date and Completed after the inclusive end date. During travel only future activities can be added or adjusted, manually or by confirmed AI preview. Never change an activity that has started or move a future item into the past. Save to the shared plan with history, without another publication or vote. Completed and Cancelled trips are read-only.

Never auto-publish. Warn when the start arrives without publication. If published within the travel dates enter Ongoing directly. Once the selected end date passes, an unpublished plan gets an Expired label. Preserve its data and exclude it from completion counts. Expired is a label, not a seventh state.

Use the trip clock for start and the day after the inclusive end. Reconcile automatically on a schedule and again on access or action. Beyond the candidate end, an undecided trip stays Collecting with an Expired flag. Stop availability submissions and exclude it from active counts. Preserve records. The organiser may set a new valid candidate range, retain applicable responses, recalculate and clear expiry. This exception never restores a cancelled trip or reopens selected dates.

## 7. Supporting features

### BR-25 · Map, notifications and comments

**Daily map.** Switch between list and map and select a day. Number places in visit order, open activity details from markers and display available route and transfer estimates. Keep unlocated activities in the list. No live positioning or navigation.

**In-app notifications.** Notify the organiser on a new join or a change request, the incoming organiser on transfer and other members on proposals, date selection or adjustment, publication, reopening, cancellation and in-trip changes. Provide an unread count, mark-one/read-all controls and links subject to current access checks. Refresh or polling suffices.

**Proposal comments.** Members can post short text with author and time and delete their own comments. The organiser may remove inappropriate comments. Keep discussion flat with no rich media or live chat. Publication feedback remains attached to a plan version.

**Optional** · A printable PDF of the published plan may include the cover, dates, destinations, daily activities, times, places, transfer estimates and notes if time allows. **Future** · Weather data and automatic weather-based advice.

On map failure switch to the ordered list and offer reload. Keep planning available. Completion notices go only to the requester. Sharing notices lead to the authorised snapshot, never the conversation. Recheck access before returning any result. Email errors permit a rate-limited retry, never an unverified account or password reset.
