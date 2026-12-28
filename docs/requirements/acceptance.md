# TripSync | Acceptance scenarios

**English** · [简体中文](acceptance.zh-CN.md)

**Release 1 · 75 required cases** · These are test specifications. See the [initial and regression results](../implementation/acceptance-summary.md) for 13 executed cases. Reset each scenario independently. [Rulebook](business-rules.md) · [Review matrix](review.md)

## Walkthrough and calculation fixtures

Ada organises a trip. Ben and Chen join. Dee initially belongs to a different trip. Set Tokyo and Osaka, 1–7 June 2027, D = 3. Ada can choose early with confirmation if Chen has yet to reply. After the three agree on dates, Ben proposes Museum and Chen suggests Café. Members vote. Add Museum 09:00–11:00. A proposed Café visit at 10:30 overlaps. Move it to 11:15, check travel, preview a local AI change, then have Ada review and publish. No financial action is necessary.

For the separate five-person example use G = available, Y = maybe, R = unavailable. Read each string from 1 to 7 June. The columns below count people over each full three-day window.

`Alice GGGGGRR` · `Bob RGGGYGG` · `Emma GGYGGGR` · `Jack YGGGGGG` · `David GRGGGYG`

| June | G | Y | R | Score | Grade |
| --- | --- | --- | --- | --- | --- |
| 3–5 | 3 | 2 | 0 | 80 | Flexible |
| 2–4 | 3 | 1 | 1 | 70 | Partial |
| 4–6 | 2 | 2 | 1 | 60 | Partial |
| 1–3 | 1 | 2 | 2 | 40 | Partial |
| 5–7 | 1 | 2 | 2 | 40 | Partial |

## Core workflow

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-01 | FR-01 | BR-02 | Register with a verified email, sign in and out, then request the trip list. | Reject access after logout. Signing back in restores only this person's trips. |
| AC-02 | FR-01 | BR-02 | Try blank fields, mismatched passwords, an incorrect code and the same email with changed case or spaces. | No invalid activation, duplicate account or unauthorised session. |
| AC-03 | FR-03 | BR-05 | Ada creates a flexible trip to Tokyo and Osaka for 3 of 7 days without a cover. Create another with fixed dates 2–4 June. | First shows Collecting and default cover. Second shows Scheduling and 3 days. Ada is organiser once in each. |
| AC-04 | FR-03 | BR-05, BR-09 | Try reversed dates, no city, or D of 0, 1.5 or 8 within 7 days. Extend a valid candidate range during collection. | Reject invalid requests. Keep valid prior replies on shared dates and recalculate. |
| AC-05 | FR-04 | BR-06 | Ben joins by code twice. Chen follows the link while signed out and signs in. | Ask both to confirm. Count each once and grant no organiser rights. |
| AC-06 | FR-04 | BR-06, BR-13 | Replace the invitation, try the old link and code, then invite Dee by link after dates are set and add Eve directly by account search. | Old forms fail. Dee must accept the dates. Eve joins immediately and receives a notice. Joining keeps the plan and votes, updates participation and never triggers a rematch. |
| AC-07 | FR-05 | BR-10, BR-12 | Submit the five calendars below. A participant tries to select a window, then the organiser chooses 3–5 June. | Return the specified order. Only the organiser can select. State becomes Scheduling. |
| AC-08 | FR-05 | BR-10, BR-11 | Start with no replies. One of three submits all available. A second submits all unavailable. | First no recommendation, then provisional 100, then partial 50. Show 2/3 and name the pending member. Require extra confirmation. |
| AC-09 | FR-05 | BR-11, BR-12 | All respondents revise an offered window to include one unavailable day each before the organiser saves it. | Recalculate immediately. Reject this now unavailable window even on early confirmation. |
| AC-10 | FR-05 | BR-10, BR-12 | Request 3 days where everybody shares only 2 consecutive days. Try nonconsecutive days and out-of-range input. | Suggest the 2-day alternative and a broader search. No forced change. Do not stitch gaps or accept invalid dates. |
| AC-11 | FR-06 | BR-14 | Manually enter Museum, Sightseeing, Tokyo, Ueno, 120 minutes. Repeat with missing location or zero minutes. | Show a valid proposal, proposer and creation time. No automatic vote or slot. Reject invalid forms. |
| AC-12 | FR-07 | BR-16, BR-18 | Of 3 people Ada votes Interested, Ben changes Neutral to Interested twice, Chen abstains. | Count 2 Interested, 0 Neutral, 0 Against and 1 unvoted. Members see names and 2/3 progress. |
| AC-13 | FR-07 | BR-17, BR-18 | Two of four vote Interested and Neutral. Withdraw the Neutral vote and then the last vote. | 75 at 50% participation is Recommended. Then 100 at 25% is Waiting. Zero votes give no score. |
| AC-14 | FR-08 | BR-20 | Ben adds Museum, Chen changes its time and Ben removes it from the draft. | All three operations succeed. Votes remain. Day view is sorted and includes empty days. |
| AC-15 | FR-08 | BR-15, BR-20 | Use a proposal again tomorrow and twice today at different times. Delete one occurrence. Try a foreign trip's proposal. | Allow cross-day use. Confirm the same-day repeat. Times and notes are independent, votes shared. Other occurrences remain. Reject foreign IDs. |
| AC-16 | FR-09 | BR-21 | Museum runs 09:00–11:00. Add a non-lodging item at 10:30–12:00, 09:30–10:00 or 08:00–12:00. | Block all three. Identify Museum and its time. Preserve the original schedule. |
| AC-17 | FR-09 | BR-21 | At the same place add 11:00–12:00, edit to 11:15–12:15 and then try 10:45–12:15 against Museum. | Allow adjacency and self-edit. Reject the overlap and keep 11:15 as the start. |
| AC-18 | FR-09 | BR-21 | Try zero length, reverse order, outside trip, overnight sightseeing and the same time on a different valid day. | Block the first four. Allow the last if free. |
| AC-19 | FR-12 | BR-23 | Ben tries to publish. Ada tries an empty plan, then confirms a valid plan with one pending member and one change request. | Deny Ben and the empty plan. Warn Ada, permit publication and preserve private member access. |
| AC-20 | FR-12 | BR-18, BR-24 | After publication, attempt a new proposal, vote change, edit and invitation redemption. Repeat after cancellation. | Reject mutations. Members retain read access. Outsiders cannot read the plan. |

## Quality targets

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-21 | NFR-01 | BR-01, BR-04 | Exercise the SRS role matrix directly on the server. Use a foreign organiser, an admin-only user and another member's ID. | No role leaks across trips. Denied operations return no private data or changes. Allowed inputs work. |
| AC-22 | NFR-02 | BR-22 | Save competing edits from one item revision, then save independent compatible items. Race two overlapping inserts. | One same-item save wins. Retain the other's input. Independent saves succeed. At most one conflicting insert succeeds. |
| AC-23 | NFR-02 | BR-22, BR-23 | Preview publication, save a participant edit, then confirm. Repeat with publication first. | Reject stale confirmation and reload for review. In reverse order reject the late edit. |
| AC-24 | NFR-03 | BR-07, BR-22, BR-23 | Restart with persistent storage retained after publishing and sign in again. | Roster, blocks, dates, ballots, order, confirmations, publication and history match. |
| AC-25 | NFR-04 | BR-21, BR-23 | Vote, correct a conflict and publish at 1366 × 768 and 1920 × 1080. | No page-wide horizontal scroll. Errors identify the affected item. |
| AC-26 | NFR-05 | BR-05 | Load a trip with 10 members, 30 proposals and 7 days. Record hardware, warm up 5 times and time 100 sequential reads. | At least 95 succeed within 2 seconds. Retain timings and statuses. |

## Accounts, membership and date changes

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-27 | FR-01 | BR-02 | Reset by email code. Try the old password, new password and public admin registration. | Only the new password works. No admin self-registration. |
| AC-28 | FR-02 | BR-03 | Change nickname, avatar and password. Inspect email, registration time and trip counts including an expired trip. | Changes persist. Counts distinguish created, joined and completed. Expired is not completed. |
| AC-29 | FR-13 | BR-04 | As admin, search, disable and restore a user, suspend and restore a trip. Inspect totals, trends and recent actions. Include one trip per state and three extra Scheduling trips flagged expired, suspended or deleted. Give one active trip two cities. | Controls take effect and leave records. Show status distribution and popular destinations without exposing private plans. Q3 counts exactly 4 active trips. |
| AC-30 | FR-04 | BR-07 | One member leaves and rejoins. Remove another, renew the invitation, then lift the restriction. | Voluntary leaver can rejoin. Removed member needs both clearance and a valid invitation. |
| AC-31 | FR-04 | BR-07, BR-15 | Remove a member who submitted availability, voted and proposed a scheduled activity. | Revoke access and recalculate affected results. Keep proposal, scheduled items and history. Organiser can manage the proposal. |
| AC-32 | FR-04 | BR-08 | Try sole-member transfer. With Ben present, cancel confirmation once and then confirm transfer to him. | No transfer without a target or confirmation. Ben immediately becomes sole organiser. Ada can leave. No loss of votes or plans. |
| AC-33 | FR-03 | BR-09 | Delete a never-shared trip. Try deleting another after everyone else leaves. Confirm cancellation instead. | First disappears after confirmation. Second cannot be deleted. Cancellation preserves read-only history with no restore. |
| AC-34 | FR-03 | BR-09, BR-13 | Change cover, name, description and cities during planning. Try as participant or after publication. Try removing a city referenced by a proposal or transport endpoint. | Only organiser can edit these in Collecting or Scheduling. Selected dates require a separate impact review. Q1 lists and blocks active references until resolved. Keep historical links. |
| AC-35 | FR-03 | BR-13 | Shift a 3-day trip by 4 days. Extend to 4 days, then shrink to 2 after scheduling on day 3. | Show impact and conflicts or unknowns before confirmation. Preserve local times, append blank day and return excess activities with votes. No renegotiation. |

## Proposals, planning and collaboration

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-36 | FR-05 | BR-10, BR-12 | Set a range to Maybe. Add one Unavailable day. Compare overlapping and tied windows. | Maybe throughout requires coordination. A single unavailable day overrides it. Tied ranks and scores sort earliest first. |
| AC-37 | FR-15 | BR-14 | Look up a known place, then request several night views in natural language. Omit hours from the provider response. | Return editable candidates with available factual details and labelled estimates. Unknown hours stay blank. No proposal is saved before approval. |
| AC-38 | FR-06 | BR-14, BR-15 | Disable the place service. Submit manually under each of the seven categories. Enter the same place in another language with a matching location ID. | Manual entry remains available. Link to the similar proposal and still allow creation. |
| AC-39 | FR-06 | BR-15, BR-20 | Try editing another person's proposal. As owner change its cover, then try a city change or deletion with two scheduled occurrences. | Unauthorised edit fails. Cover keeps votes. Core change and deletion stay blocked until both occurrences are removed. Confirmed core change resets votes. |
| AC-40 | FR-07 | BR-16, BR-17 | Use 10 voters. Try 8, 6, 4 or 3 Interested with everyone else Against. Inspect comparison charts. | Grades at 80, 60, 40 and 30 are respectively Highly recommended, Recommended, Discuss and Low priority. No forced scheduling. |
| AC-41 | FR-07 | BR-17, BR-18 | Schedule a low-ranked activity. Change and withdraw votes repeatedly, including after scheduling. | Refresh counts, grade and warnings. Do not move or remove the item. No separate deadline. |
| AC-42 | FR-15 | BR-17, BR-19 | Generate a multi-city plan using votes, pace, hours, daily limit, breaks and free text. Require existing proposals only. | Explain choices and omissions. Honour limits and preserve selected items. Show a diff, never silently add new proposals. |
| AC-43 | FR-15 | BR-19, BR-22 | Ask for a quieter day 2, refine again, then discard. Repeat with an ordinary member accepting one sourced new suggestion. | Only day 2 changes on confirmation. Discard and preview leave the shared plan unchanged. The new proposal starts without votes. |
| AC-44 | FR-15 | BR-19, BR-21, BR-22 | Edit an affected item after AI preview. Try applying, then regenerate. Also simulate invalid AI output and service failure. | Block the stale write, retain instructions and preview again. Invalid or failed generation leaves shared data intact. Manual editing works. |
| AC-45 | FR-09 | BR-21 | Schedule overnight accommodation and dinner within it. Test night transport and Other across midnight, with a conflicting next-day activity. | Lodging permits dinner. Transport and Other can cross dates but block collisions. All must stay inside trip dates. |
| AC-46 | FR-09 | BR-21 | Leave 15 minutes for a 50-minute route, then simulate missing route data, closed hours and unknown hours. | Warn on short transfer and known closure, allow confirmation. Use a labelled tiered estimate. Never infer closure from missing data. |

## Review, lifecycle and supporting features

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-47 | FR-08 | BR-22 | Save one manual change and one approved AI update. Inspect the history as a member. | Both show actor, time, object, change summary and origin. No rollback control. |
| AC-48 | FR-12 | BR-23 | Confirm the plan. Change cover or votes, then move an item. Request changes on the new version. | Cosmetic changes and votes preserve approval. The move invalidates old approvals, retains history and allows a short reason. |
| AC-49 | FR-12 | BR-18, BR-21, BR-23 | Inspect a draft with a no-vote, low-score and low-turnout activity, a short transfer and an empty day. Request AI optimisation. | One page distinguishes warnings and suggestions. Proceed after acknowledgement. Optimisation still requires consent. Hard errors always block. |
| AC-50 | FR-12 | BR-23, BR-24 | Before departure, try reopening as Ben, then Ada with confirmation. Publish again. | Only Ada succeeds. Retain dates, plan and ballots. Reset approvals, reopen voting and require publication again. |
| AC-51 | FR-12 | BR-24 | Advance a released trip to departure, then beyond its end. Try editing a started activity and adjusting a future one by AI preview. | Enter Ongoing automatically. Block started items. Save confirmed future edits with history and no republication. End as read-only Completed. |
| AC-52 | FR-03 | BR-24 | Keep a selected trip unpublished on departure day. Publish one copy during travel. Leave another until after its end. | Warn without auto-publishing. First enters Ongoing. Second shows Expired, keeps history and never counts as completed. |
| AC-53 | FR-14 | BR-25 | Choose a date and switch between map and list. Open a numbered stop. Remove a coordinate and a route estimate. | Order and details agree. Show available routes. Keep unlocated activities in the list without fake coordinates. |
| AC-54 | FR-11 | BR-25 | Trigger each event in BR-25. Read one message then mark all read. Follow a notification after removal. | Only intended recipients receive updates. Counts change correctly. Old links cannot bypass membership. |
| AC-55 | FR-10 | BR-25 | Post a short comment. Try deletion by an unrelated participant, then by its author or organiser. | Show author and time. Deny the unrelated member. Permit author deletion and organiser moderation. No nested chat. |

## Desktop architecture and planning safeguards

| Case | Requirement | Rule | Given / When | Expected result |
| --- | --- | --- | --- | --- |
| AC-56 | NFR-01 | BR-01, BR-04 | Open a member and an admin route, then call an admin API as a traveller. | Separate layouts. Deny direct access and keep the trip private from admin-only accounts. |
| AC-57 | NFR-02 | BR-22 | Two tabs view a trip. Edit in one, return to the hidden tab and refresh during an unsaved edit. | Update browsing views, preserve local input, show differences and recheck the new edit. |
| AC-58 | FR-15 | BR-19 | Open a day shortcut, select a stop, clear it and switch trips. | One sidebar shows current scope and action cards. No context leaks across trips. |
| AC-59 | FR-15 | BR-19 | Race two complex requests by one member on one trip. Try a second member, another trip and a simple lookup. | Admit only one active job for the pair. Others remain independent. A lookup waits only in its component. |
| AC-60 | FR-11 | BR-19, BR-25 | Close the page while generation runs. Reopen after success. | Only the requester gets a completion notice. Sidebar history and result are available. No automatic application. |
| AC-61 | FR-15 | BR-19 | Cancel a running job before the reply. Deliver a late result. Simulate a failed retry. Separately request a ninth tool call, a second correction or exceed 90 seconds. | CANCELLED cannot become COMPLETED. FAILED retains retry inputs. Neither changes the itinerary. Q6 stops at each limit and offers retry, manual or Java planning. |
| AC-62 | NFR-03 | BR-19 | Sign out and restore the thread. Request it as another member, organiser or admin. Clear it as owner. | Restore only for the owner and trip. Deny other readers. Clearing starts an empty context. |
| AC-63 | FR-15 | BR-19, BR-22 | Share a plan, refine the original, then copy and edit as another member. | Fixed snapshot excludes prompt and chat. Neither edit changes it. A current member can preview and confirm a valid snapshot. |
| AC-64 | NFR-01 | BR-07, BR-19, BR-25 | Revoke a share. Remove a member and follow older task and share links. Copy before revocation. Clear chat during generation before removal. | No access via revoked share or lost membership. Applied itinerary history survives. Q5 preserves the copy while authorised. Messages clear and generation stops. Saved candidates and history survive. |
| AC-65 | FR-15 | BR-17, BR-19, BR-21 | Disable the model. Request Java planning with a fixed item and more proposals than fit. | Label the source. Keep fixed items, apply limits, explain omissions and require preview and confirmation. Manual editing works. |
| AC-66 | FR-09 | BR-21 | Remove routes. Test distinct same-city places at 1, 5, 15 and 16 km, missing coordinates, same place, another city and unknown relation. | Label 15, 30, 60, 90, 30 and 0 min respectively. Cross-city checks use at least 120 min with manual review. Unknown stays unknown. No hard block. |
| AC-67 | FR-06 | BR-14, BR-15, BR-25 | Disable places and maps. Enter a location manually. Restore lookup and change the core location of a voted proposal. | List and manual entry remain. Enrichment requires approval and respects vote reset and scheduled-item protection. |
| AC-68 | FR-01 | BR-02, BR-25 | Fail email during signup and reset. Retry rapidly and sign in as an existing user. Try resends at 59 and 60 seconds. Separately test the old code, expiry at 10 minutes and 5 failures. | Enforce rate limits and verification. No unverified activation or reset. Existing sign-in works. Q4 allows resend only from 60 seconds. Replaced, expired and exhausted codes fail. |
| AC-69 | FR-09 | BR-21 | Fly Tokyo 10:00 to Bangkok 15:00 on the same date. Add a Bangkok visit at 14:30. Also test an invalid and a repeated local time. | Duration is 7 hours. Block the overlap. Use the arrival point for the next transfer. Q2 rejects the gap and requires a valid offset for the repeated time. |
| AC-70 | FR-03 | BR-05, BR-24 | Create a Tokyo-first trip. Reach departure midnight in Tokyo before the next timer tick. Try reopening from a different device zone. | Server reconciles on request and refuses reopening. Repeated ticks are harmless. Complete only after the inclusive end. |
| AC-71 | FR-03 | BR-09, BR-24 | Leave dates undecided past the candidate end. Try responding and then extend to a valid range as organiser. | Expired stays Collecting, inactive and closed for replies. Preserve applicable data and resume matching after adjustment. |
| AC-72 | FR-15 | BR-19, BR-22 | Optimise day 2. Separately edit unrelated day 5, add a day 2 stop and change a transfer spanning midnight into day 2. | Only the first remains valid. The other results become OUTDATED. Jobs remain COMPLETED. Regeneration creates new versions. |
| AC-73 | FR-15 | BR-17, BR-22 | After preview independently change a vote, add a proposal, edit a cover, delete a cited proposal or lose membership. | First two warn with optional regeneration. Cover has no effect. Deletion invalidates. Access loss denies even a valid plan. |
| AC-74 | FR-12 | BR-18, BR-23 | During review add advice or a new warning. Separately confirm, withdraw feedback and change the schedule. | Require acknowledgement of new concerns, refresh counts, alert on withdrawal and require fresh review of schedule changes. |
| AC-75 | NFR-02 | BR-19, BR-22, BR-23 | Race two full plans on the same revision. Inject a failure before commit in a separate run. | At most one applies. Reject stale changes. Roll back new proposals, items, history and notices together on failure. |

## Optional exercise

**OPT-01 · FR-16 · BR-25** — If export ships, print a published itinerary and compare the dates, order, places, transfers and notes with the member view. Otherwise mark this exercise out of scope.
