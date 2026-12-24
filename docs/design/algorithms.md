# 2.6 · Planning algorithms

**English** · [简体中文](algorithms.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

[Rules](../requirements/business-rules.md) · [Worked examples](../requirements/acceptance.md) · [Agent](agent.md)

## A1 · Consecutive date matching

For R respondents over N days and duration D, reject invalid ranges before scoring. Ignore missing submissions. Keep a submitted all-unavailable calendar. Build per-person prefix counts of unavailable and negotiable days. For each start from 0 through N − D, subtract prefix counts at both boundaries. Any unavailable day marks the person unavailable for the window. Otherwise any negotiable day means coordination. Count everyone once.

~~~text
score = (100 × available + 50 × negotiable) / R
rank  = perfect → flexible → partial → unavailable
sort  = rank ASC, exact score DESC, start ASC
~~~

No replies means no recommendation. Block universal unavailability. Require a second confirmation for a partial match or missing replies. For a shorter suggestion, scan the longest run of days on which nobody is unavailable and return the best shorter window with its duration under the same score and sort order, so the organiser can adopt it directly; still suggest a wider window when no window works. Never change dates automatically. Complexity O(RN + N log N), space O(RN). In AC-07 the first window is 3–5 June with 3 available and 2 negotiable, scoring 80.

## A2 · Vote score and participation

For each active member keep at most one ballot. Let V be votes and M current members including the organiser. Return no score for V = 0. If 2V < M, show Waiting even with a high score. Otherwise compare the integer numerator against each threshold times V. Round only for display. Grouping ballots is O(V) per proposal. Retries replace the same ballot.

~~~text
numerator = 100 × interested + 50 × neutral
score = numerator / V
80…100 HIGH     60…<80 RECOMMENDED     40…<60 DISCUSS     <40 LOW
~~~

AC-13 gives 75 for one interested and one neutral vote among four members. Withdrawing the neutral vote produces 100 with only 25% turnout and therefore Waiting. A vote alone never moves an item.

## A3 · Schedule validation

1. Resolve each local endpoint against its region. Reject nonexistent wall times and ask for an explicit offset if two instants match. For transport use the arrival city for the end. Confirm both endpoint dates fall in the trip range and actual duration is positive. Permit overnight accommodation, transport and other activities only.
2. Replace the edited ID in the proposed set. Sort non-lodging entries by UTC start and track the latest end and its owner. An earlier start than that end is a hard conflict. Touching endpoints are allowed. Lodging still receives range and duration checks. Sorting costs O(N log N).
3. Check same-day duplicates, known opening intervals and transfers separately. Warnings require acknowledgement. Missing hours stay unknown. Dense or empty days are suggestions. Repeat the checks on current data at save, apply and publication. AC-69 spans 7 hours across zones.

## A4 · Transfer estimate

Prefer a route estimate between different places. On failure use the previous arrival point and next departure point. Use authorised coordinates in radians for the haversine formula. Clamp a to [0,1]. Use the unrounded distance to choose a tier. A straight line cannot establish a real route. Each calculation is O(1).

~~~text
a = sin²(Δlat/2) + cos(lat1) × cos(lat2) × sin²(Δlon/2)
km = 2 × 6371 × asin(√a)
same place → 0
same city → ≤1 km 15 min / ≤5 km 30 min / ≤15 km 60 min / farther 90 min
same city without coordinates → 30 min
different cities → screen at 120 min and request manual review
unknown relationship → no numeric estimate, manual review
~~~

## A5 · Java fallback planner

Input includes allowed days, existing proposals, fixed items, meal and rest windows, daily hours and count limit. Fail early on incompatible fixed constraints. Reserve fixed intervals first. Use ranked proposals with sufficient turnout in descending score order, then provisional proposals. Break ties by preferred slot fit, shorter transfer, then proposal ID. No automatic deletion or unrequested new place. This heuristic favours predictable results and does not guarantee a global optimum.

~~~text
draft ← copy(fixed and out-of-scope items)
for proposal in ranked remaining proposals:
    gaps ← eligible free intervals within requested days and daily limits
    options ← fit duration after inbound and before outbound transfers
    discard hard conflicts and known closed slots
    if no option: record omission and reason
    else: insert best option and update adjacent gaps
validate draft, attach warnings, omissions, source JAVA and baseline versions
return preview without applying
~~~

For P proposals and G maintained gaps a scan costs O(P log P + PG) plus final validation, assuming precomputed transfer data. Example with a 09:00–12:00 window, lunch protected from 11:30, a 90-minute museum and a 60-minute café at different stops with a 30-minute buffer gives 09:00–10:30 for the museum. The café would finish at 12:00, so show it unscheduled. A human can review and override advisory buffers. AC-65 checks fallback behaviour.
