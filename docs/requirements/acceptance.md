# TripSync | Acceptance criteria

**English** · [简体中文](acceptance.zh-CN.md)

These are scenarios for future testing. They contain expected results only. Each scenario starts from the stated preconditions, independently of the previous row unless otherwise noted.

## Walkthrough fixture

Ada organises a Tokyo trip. Ben and Chen participate. Dee is a signed-in outsider who organises a different trip. Use 1–6 June 2027 inclusive, with a requested stay of three days. The numbers below are June calendar dates.

| Member | Available days | Preference on Museum |
| --- | --- | --- |
| Ada | 1, 2, 3, 4, 5 | Interested |
| Ben | 2, 3, 4, 5, 6 | Neutral, later changed to Interested |
| Chen | 1, 2, 3, 4, 5, 6 | No vote |

The intersection is 2–5 June, yielding 2–4 and 3–5 June. Ada selects 2–4 June. Ben schedules Museum on 2 June from 09:00 to 11:00. Chen tries Café at 10:30, then schedules it from 11:00 to 12:00. Ben moves Café to 11:15–12:15. Ada reviews and publishes. A reopened itinerary must include Ben's edit. No step requires a financial record.

## Functional checks

| Case | Requirement | Given / When | Then |
| --- | --- | --- | --- |
| AC-01 | FR-01 | Register Ada, sign in, sign out and request the trip list again. | Access ends at sign-out. Signing back in restores Ada's list. |
| AC-02 | FR-01 | Submit a blank name, an email differing from Ada's only by case or outer spaces, or a wrong password at login. | Reject each attempt. No second account or unauthorised session exists. |
| AC-03 | FR-03 | Ada creates the fixture trip, edits its name and opens her list. | One Collecting trip shows the revised name, Tokyo and organiser role. Ada counts once. |
| AC-04 | FR-03 | Try a reversed range, zero, 1.5 or seven days in a six-day range, then try changing the saved range. | Reject each invalid change. No invalid record or changed range persists. |
| AC-05 | FR-04 | Ben redeems the active code twice. Ada redeems it too. | Ben counts once. Ada stays organiser. Only Ada can replace the code. |
| AC-06 | FR-04 | Dee tries a replaced code or an active code after date selection. | Joining fails, membership is unchanged and trip details remain private. |
| AC-07 | FR-05 | All three submit the dates in the fixture. Ben tries to select dates. Ada then picks 2–4 June. | Show exactly two windows in order. Deny Ben. Accept Ada and switch to Scheduling. |
| AC-08 | FR-05 | Ada and Ben respond. Chen joins but has yet to respond, then explicitly submits no days. | Initially show 2/3 and Chen pending. Then show 3/3 and no match. Selection stays disabled. |
| AC-09 | FR-05 | Before Ada confirms 2–4 June, Ben replaces his dates with 3, 4, 5, 6. | Only 3–5 remains. Reject the stale choice. Refuse out-of-range availability without changing Ben's saved dates. |
| AC-10 | FR-05 | All three list 1, 3, 5 only. Then each replaces that set with 2, 3, 4. | First show no match. Then show exactly 2–4. Gaps never count as consecutive days. |
| AC-11 | FR-06 | Ben submits Museum, Ueno, 120 minutes. Repeat with a blank location or zero duration. | One valid proposal appears with Ben as proposer. No time slot is created. Invalid submissions are rejected. |
| AC-12 | FR-07 | Apply the fixture votes. Ben changes Neutral to Interested and resubmits the same choice. | Final counts are 2 Interested, 0 Neutral, 0 Against, 2/3 cast. Chen remains uncounted. |
| AC-13 | FR-07 | Proposals A, B, C in creation order each get one Interested. A also gets one Against. | Order is B, C, A. No item is scheduled automatically. |
| AC-14 | FR-08 | Ben and Chen schedule the fixture items. Ben edits Chen's item. Chen removes Ben's, then adds it back. | Both can edit. Removal preserves proposal and votes. Museum sorts first. Empty days remain visible. |
| AC-15 | FR-08 | Add Museum again on day two, or submit a proposal ID belonging to another trip. | Both are rejected. No extra entry appears. |
| AC-16 | FR-09 | With Museum at 09:00–11:00, try Café at 10:30–12:00, 09:30–10:00 and 08:00–12:00. | Each overlaps. The message names Museum and its times. No partial change persists. |
| AC-17 | FR-09 | Save Café at 11:00–12:00, edit it to 11:15–12:15, then try to move it to 10:45–12:15. | Adjacency and the valid edit succeed. The last edit fails and Café remains at 11:15. |
| AC-18 | FR-09 | Attempt zero length, reversed times, an overnight slot or 5 June. Try Museum's time on 3 June with a different proposal. | Reject the first four. Allow the same time on a different selected day. |
| AC-19 | FR-12 | Ben tries publishing a valid plan. Ada tries an empty plan, then confirms the updated fixture draft. | Refuse Ben and the empty plan. Accept Ada's current, populated plan. All three see the same ordered result. |
| AC-20 | FR-12 | After publication try adding a proposal, changing a vote, editing an item or joining. | Reject every mutation. Members retain read access. Dee has none. |

## Quality checks

| Case | Requirement | Given / When | Then |
| --- | --- | --- | --- |
| AC-21 | NFR-01 | For each permission in the SRS, try allowed and forbidden actions directly against the server. Include Dee using this trip's IDs and Ben trying to change Chen's vote or availability. | Every denied operation returns no private data and changes nothing. Every permitted operation with valid inputs succeeds. |
| AC-22 | NFR-02 | Ben and Chen load the same draft and save competing edits to Café. | One edit succeeds. The other is told to reload and sees the winning version. No silent overwrite. |
| AC-23 | NFR-02 | Ada previews publication. Ben edits Café before she confirms. Repeat with publication winning the race. | In the first run Ada must refresh and reconfirm. In the second, Ben's late write fails. The released version stays intact. |
| AC-24 | NFR-03 | Restart the application after the walkthrough with the same persistent store and sign in again. | All three memberships, 2–4 June, vote counts, Published status and the two ordered activity times match. |
| AC-25 | NFR-04 | Run the vote, overlap correction and publication flows at both specified widths. | All controls are reachable without horizontal page scrolling. The error identifies Museum and its time. |
| AC-26 | NFR-05 | Use the SRS fixture size, record machine details and make five warm-up requests, then 100 sequential timed reads. | At least 95 complete successfully in two seconds or less. Keep individual timings and response status. |
