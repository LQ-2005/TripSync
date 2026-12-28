# TripSync | Acceptance and sign-off matrix

**English** · [简体中文](acceptance-matrix.zh-CN.md)

[Delivery](README.md) · [Original test steps and rules](../requirements/acceptance.md)

The 13 targeted results cover 9 initial passes and 4 regression passes. The remaining 62 rows require individual evidence review. A module walkthrough or code review alone cannot establish every expected outcome. Team sign-off remains pending on all rows. Record each reviewer, date, result and evidence path in the last column. Keep failures and subsequent retests separate.

| Case | Module | Requirement | Expected outcome | Evidence | Team decision |
| --- | --- | --- | --- | --- | --- |
| AC-01 | M01 | FR-01 | Reject access after logout. Signing back in restores only this person's trips. | Confirm per case | Pending |
| AC-02 | M01 | FR-01 | No invalid activation, duplicate account or unauthorised session. | Confirm per case | Pending |
| AC-03 | M02 | FR-03 | First shows Collecting and default cover. Second shows Scheduling and 3 days. Ada is organiser once in each. | Confirm per case | Pending |
| AC-04 | M02 | FR-03 | Reject invalid requests. Keep valid prior replies on shared dates and recalculate. | Confirm per case | Pending |
| AC-05 | M03 | FR-04 | Ask both to confirm. Count each once and grant no organiser rights. | Confirm per case | Pending |
| AC-06 | M03 | FR-04 | Old forms fail. Dee must accept the dates. Eve joins immediately and receives a notice. Joining keeps the plan and votes, updates participation and never triggers a rematch. | Confirm per case | Pending |
| AC-07 | M04 | FR-05 | Return the specified order. Only the organiser can select. State becomes Scheduling. | Confirm per case | Pending |
| AC-08 | M04 | FR-05 | First no recommendation, then provisional 100, then partial 50. Show 2/3 and name the pending member. Require extra confirmation. | Confirm per case | Pending |
| AC-09 | M04 | FR-05 | Recalculate immediately. Reject this now unavailable window even on early confirmation. | Confirm per case | Pending |
| AC-10 | M04 | FR-05 | Suggest the 2-day alternative and a broader search. No forced change. Do not stitch gaps or accept invalid dates. | Confirm per case | Pending |
| AC-11 | M05 | FR-06 | Show a valid proposal, proposer and creation time. No automatic vote or slot. Reject invalid forms. | Confirm per case | Pending |
| AC-12 | M06 | FR-07 | Count 2 Interested, 0 Neutral, 0 Against and 1 unvoted. Members see names and 2/3 progress. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-13 | M06 | FR-07 | 75 at 50% participation is Recommended. Then 100 at 25% is Waiting. Zero votes give no score. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-14 | M07 | FR-08 | All three operations succeed. Votes remain. Day view is sorted and includes empty days. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-15 | M07 | FR-08 | Allow cross-day use. Confirm the same-day repeat. Times and notes are independent, votes shared. Other occurrences remain. Reject foreign IDs. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-16 | M07 | FR-09 | Block all three. Identify Museum and its time. Preserve the original schedule. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-17 | M07 | FR-09 | Allow adjacency and self-edit. Reject the overlap and keep 11:15 as the start. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-18 | M07 | FR-09 | Block the first four. Allow the last if free. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-19 | M09 | FR-12 | Deny Ben and the empty plan. Warn Ada, permit publication and preserve private member access. | Confirm per case | Pending |
| AC-20 | M09 | FR-12 | Reject mutations. Members retain read access. Outsiders cannot read the plan. | Confirm per case | Pending |
| AC-21 | M01 | NFR-01 | No role leaks across trips. Denied operations return no private data or changes. Allowed inputs work. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-22 | M07 | NFR-02 | One same-item save wins. Retain the other's input. Independent saves succeed. At most one conflicting insert succeeds. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-23 | M07 | NFR-02 | Reject stale confirmation and reload for review. In reverse order reject the late edit. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-24 | M07 | NFR-03 | Roster, blocks, dates, ballots, order, confirmations, publication and history match. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-25 | M09 | NFR-04 | No page-wide horizontal scroll. Errors identify the affected item. | [Regression passed](../implementation/acceptance-summary.md) | Pending |
| AC-26 | M02 | NFR-05 | At least 95 succeed within 2 seconds. Retain timings and statuses. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-27 | M01 | FR-01 | Only the new password works. No admin self-registration. | Confirm per case | Pending |
| AC-28 | M01 | FR-02 | Changes persist. Counts distinguish created, joined and completed. Expired is not completed. | Confirm per case | Pending |
| AC-29 | M12 | FR-13 | Controls take effect and leave records. Show status distribution and popular destinations without exposing private plans. Q3 counts exactly 4 active trips. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-30 | M03 | FR-04 | Voluntary leaver can rejoin. Removed member needs both clearance and a valid invitation. | Confirm per case | Pending |
| AC-31 | M03 | FR-04 | Revoke access and recalculate affected results. Keep proposal, scheduled items and history. Organiser can manage the proposal. | Confirm per case | Pending |
| AC-32 | M03 | FR-04 | No transfer without a target or confirmation. Ben immediately becomes sole organiser. Ada can leave. No loss of votes or plans. | Confirm per case | Pending |
| AC-33 | M02 | FR-03 | First disappears after confirmation. Second cannot be deleted. Cancellation preserves read-only history with no restore. | Confirm per case | Pending |
| AC-34 | M02 | FR-03 | Only organiser can edit these in Collecting or Scheduling. Selected dates require a separate impact review. Q1 lists and blocks active references until resolved. Keep historical links. | Confirm per case | Pending |
| AC-35 | M02 | FR-03 | Show impact and conflicts or unknowns before confirmation. Preserve local times, append blank day and return excess activities with votes. No renegotiation. | Confirm per case | Pending |
| AC-36 | M04 | FR-05 | Maybe throughout requires coordination. A single unavailable day overrides it. Tied ranks and scores sort earliest first. | Confirm per case | Pending |
| AC-37 | M08 | FR-15 | Return editable candidates with available factual details and labelled estimates. Unknown hours stay blank. No proposal is saved before approval. | Confirm per case | Pending |
| AC-38 | M05 | FR-06 | Manual entry remains available. Link to the similar proposal and still allow creation. | Confirm per case | Pending |
| AC-39 | M05 | FR-06 | Unauthorised edit fails. Cover keeps votes. Core change and deletion stay blocked until both occurrences are removed. Confirmed core change resets votes. | Confirm per case | Pending |
| AC-40 | M06 | FR-07 | Grades at 80, 60, 40 and 30 are respectively Highly recommended, Recommended, Discuss and Low priority. No forced scheduling. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-41 | M06 | FR-07 | Refresh counts, grade and warnings. Do not move or remove the item. No separate deadline. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-42 | M08 | FR-15 | Explain choices and omissions. Honour limits and preserve selected items. Show a diff, never silently add new proposals. | Confirm per case | Pending |
| AC-43 | M08 | FR-15 | Only day 2 changes on confirmation. Discard and preview leave the shared plan unchanged. The new proposal starts without votes. | Confirm per case | Pending |
| AC-44 | M08 | FR-15 | Block the stale write, retain instructions and preview again. Invalid or failed generation leaves shared data intact. Manual editing works. | Confirm per case | Pending |
| AC-45 | M07 | FR-09 | Lodging permits dinner. Transport and Other can cross dates but block collisions. All must stay inside trip dates. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-46 | M07 | FR-09 | Warn on short transfer and known closure, allow confirmation. Use a labelled tiered estimate. Never infer closure from missing data. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-47 | M07 | FR-08 | Both show actor, time, object, change summary and origin. No rollback control. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-48 | M09 | FR-12 | Cosmetic changes and votes preserve approval. The move invalidates old approvals, retains history and allows a short reason. | Confirm per case | Pending |
| AC-49 | M09 | FR-12 | One page distinguishes warnings and suggestions. Proceed after acknowledgement. Optimisation still requires consent. Hard errors always block. | Confirm per case | Pending |
| AC-50 | M09 | FR-12 | Only Ada succeeds. Retain dates, plan and ballots. Reset approvals, reopen voting and require publication again. | Confirm per case | Pending |
| AC-51 | M09 | FR-12 | Enter Ongoing automatically. Block started items. Save confirmed future edits with history and no republication. End as read-only Completed. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-52 | M02 | FR-03 | Warn without auto-publishing. First enters Ongoing. Second shows Expired, keeps history and never counts as completed. | Confirm per case | Pending |
| AC-53 | M11 | FR-14 | Order and details agree. Show available routes. Keep unlocated activities in the list without fake coordinates. | Confirm per case | Pending |
| AC-54 | M10 | FR-11 | Only intended recipients receive updates. Counts change correctly. Old links cannot bypass membership. | Confirm per case | Pending |
| AC-55 | M10 | FR-10 | Show author and time. Deny the unrelated member. Permit author deletion and organiser moderation. No nested chat. | Confirm per case | Pending |
| AC-56 | M01 | NFR-01 | Separate layouts. Deny direct access and keep the trip private from admin-only accounts. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-57 | M07 | NFR-02 | Update browsing views, preserve local input, show differences and recheck the new edit. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-58 | M08 | FR-15 | One sidebar shows current scope and action cards. No context leaks across trips. | Confirm per case | Pending |
| AC-59 | M08 | FR-15 | Admit only one active job for the pair. Others remain independent. A lookup waits only in its component. | [Targeted pass](../implementation/acceptance-summary.md) | Pending |
| AC-60 | M10 | FR-11 | Only the requester gets a completion notice. Sidebar history and result are available. No automatic application. | Confirm per case | Pending |
| AC-61 | M08 | FR-15 | CANCELLED cannot become COMPLETED. FAILED retains retry inputs. Neither changes the itinerary. Q6 stops at each limit and offers retry, manual or Java planning. | [Regression passed](../implementation/acceptance-summary.md) | Pending |
| AC-62 | M08 | NFR-03 | Restore only for the owner and trip. Deny other readers. Clearing starts an empty context. | Confirm per case | Pending |
| AC-63 | M08 | FR-15 | Fixed snapshot excludes prompt and chat. Neither edit changes it. A current member can preview and confirm a valid snapshot. | Confirm per case | Pending |
| AC-64 | M01 | NFR-01 | No access via revoked share or lost membership. Applied itinerary history survives. Q5 preserves the copy while authorised. Messages clear and generation stops. Saved candidates and history survive. | Confirm per case | Pending |
| AC-65 | M08 | FR-15 | Label the source. Keep fixed items, apply limits, explain omissions and require preview and confirmation. Manual editing works. | Confirm per case | Pending |
| AC-66 | M07 | FR-09 | Label 15, 30, 60, 90, 30 and 0 min respectively. Cross-city checks use at least 120 min with manual review. Unknown stays unknown. No hard block. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-67 | M05 | FR-06 | List and manual entry remain. Enrichment requires approval and respects vote reset and scheduled-item protection. | Confirm per case | Pending |
| AC-68 | M01 | FR-01 | Enforce rate limits and verification. No unverified activation or reset. Existing sign-in works. Q4 allows resend only from 60 seconds. Replaced, expired and exhausted codes fail. | [Regression passed](../implementation/acceptance-summary.md) | Pending |
| AC-69 | M07 | FR-09 | Duration is 7 hours. Block the overlap. Use the arrival point for the next transfer. Q2 rejects the gap and requires a valid offset for the repeated time. | [Review only](../implementation/review-m06-m07.md) | Pending |
| AC-70 | M02 | FR-03 | Server reconciles on request and refuses reopening. Repeated ticks are harmless. Complete only after the inclusive end. | Confirm per case | Pending |
| AC-71 | M02 | FR-03 | Expired stays Collecting, inactive and closed for replies. Preserve applicable data and resume matching after adjustment. | Confirm per case | Pending |
| AC-72 | M08 | FR-15 | Only the first remains valid. The other results become OUTDATED. Jobs remain COMPLETED. Regeneration creates new versions. | Confirm per case | Pending |
| AC-73 | M08 | FR-15 | First two warn with optional regeneration. Cover has no effect. Deletion invalidates. Access loss denies even a valid plan. | Confirm per case | Pending |
| AC-74 | M09 | FR-12 | Require acknowledgement of new concerns, refresh counts, alert on withdrawal and require fresh review of schedule changes. | Confirm per case | Pending |
| AC-75 | M07 | NFR-02 | At most one applies. Reject stale changes. Roll back new proposals, items, history and notices together on failure. | [Regression passed](../implementation/acceptance-summary.md) | Pending |
