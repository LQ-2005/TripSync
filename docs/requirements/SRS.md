# TripSync | Software requirements specification

**English** · [简体中文](SRS.zh-CN.md)

**Version 0.1 · Requirements review**

The [scope register](scope.md) distinguishes user decisions D1–D3 from proposed operating rules. The product is a multi-tier Jakarta EE web application with a user interface, server-side business logic and persistent storage. Frameworks, schema, endpoints and deployment choices belong to design.

## 1. People and permissions

An account can organise one trip and participate in another. The creator is the sole organiser of that trip and also counts as a member for matching, voting and editing. “Participant” below means a joined member other than the organiser. Roles never transfer across trips.

| Action | Signed-in non-member | Participant | Organiser |
| --- | --- | --- | --- |
| Create a separate trip or redeem a valid invitation | Yes | Yes | Yes |
| View this trip, member names and results | No | Yes | Yes |
| Manage this trip's details and invitations | No | No | Collecting only |
| Submit or replace own available dates | No | Collecting | Collecting |
| Change another person's availability or vote | No | No | No |
| Select final dates | No | No | Collecting only |
| Propose activities or vote | No | Until publication | Until publication |
| Add, edit or remove any draft item | No | Scheduling | Scheduling |
| Publish final itinerary | No | No | Scheduling only |
| Change a published plan | No | No | No |

Guests may register or sign in. A person with an invite code must authenticate before joining. Membership checks apply to individual activities and itinerary items as well as trip pages.

## 2. Trip lifecycle

| State | What the group can do | Condition for leaving the state |
| --- | --- | --- |
| Collecting | Invite, submit availability, propose and vote | Organiser selects one eligible window using current responses. |
| Scheduling | Propose, vote and jointly edit the itinerary | Organiser publishes a current, valid, non-empty draft. |
| Published | Read the final itinerary and voting results | Terminal in this version. |

Selecting dates closes joining and freezes the roster, trip details and dates. The roster must stay fixed so that everyone included in the selected window remains accounted for. No action takes a trip backwards in this proposed release. A failed transition leaves the previous state intact.

## 3. User stories and rules

### FR-01 | Accounts

As a traveller, I want to return to my own trips after signing out.

Register with a display name, email and password. Require nonblank fields and a unique email after trimming and case normalisation. Reject invalid credentials. Signing out ends access until a new sign-in. A signed-in user sees only trips they belong to.

### FR-03 | Trip workspace

As an organiser, I want to set the destination and length before asking others when they can travel.

Creating a trip requires a name, destination, inclusive candidate start and end dates and a positive whole number of travel days D. D must fit the range. The creator joins automatically. The trip list shows the name, destination, state and user's role. During Collecting, the organiser may edit the name and destination. The candidate range and D are fixed at creation to keep existing responses valid. When dates are selected, show the final range separately.

### FR-04 | Invitations and membership

As an organiser, I want to control who can join my trip.

While Collecting, the organiser can issue a reusable invitation code or replace it to invalidate the previous code. Joining with a valid code adds a participant and updates the roster and response count. Reusing it cannot duplicate membership or change an existing role. Invalid or closed codes disclose no private trip details.

### FR-05 | Common dates

As a member, I want to find a continuous break that works for the entire group.

1. Each member submits a set of available calendar dates within the candidate range. A new submission replaces that person's earlier set. An explicit “none available” is a response. A missing response is not.
2. Show responses received out of total members. While any are missing, report who has yet to respond and prevent date selection. Do not silently drop new members from the calculation.
3. Once all respond, list every sequence of D consecutive calendar days available to every member. Sort by start date, earliest first. A longer shared interval may yield overlapping choices.
4. If there is no match, report that outcome and allow revised responses. When the organiser chooses a window, recheck it against the latest roster and availability. Reject obsolete choices.

### FR-06 | Activity proposals

As a member, I want to suggest a place so others can evaluate it.

Before publication, any member can submit a nonblank activity name, location and a positive whole number of minutes as the suggested duration. Display the proposer and details to the trip. Proposals are shared within one trip. A proposal alone does not reserve time.

### FR-07 | Activity voting

As a member, I want to change my preference while the group is still deciding.

For each proposal a member may choose Interested, Neutral or Against. A subsequent choice replaces the earlier one. Show counts for each choice, votes cast and total membership. Missing votes are separate from Neutral. Sort by Interested count descending, then Against count ascending, then creation order. All proposals remain eligible for scheduling regardless of votes. A vote never inserts, removes or moves an itinerary item.

### FR-08 | Shared daily itinerary

As a member, I want to adjust activities added by friends and see an ordered plan for each day.

During Scheduling, any member can add a proposal from this trip, edit an existing item's day or times, or remove it from the draft. Removing a scheduled item preserves its proposal and votes. A proposal may appear once in the draft. Use destination-local calendar dates and minute precision. Show the proposal's duration as a suggestion. The saved start and end determine the actual duration. Order by day and start time, including days with no activities.

### FR-09 | Conflict detection

As an editor, I want to know exactly which existing activity blocks a proposed change.

Require a selected trip day and same-day times with start strictly before end. An overlap exists on the same day when **new start < existing end** and **existing start < new end**. Touching endpoints are allowed. Exclude the item being edited from its own check. Reject the entire invalid change, identify the conflicting activity and interval, and preserve the previous draft. Calendar checks do not estimate travel time.

### FR-12 | Publication

As an organiser, I want everyone to see the same final version I approved.

Only the organiser can publish. Present the current draft for confirmation. On confirmation, require at least one item, validate the full itinerary again and check that no intervening change occurred. Reject a stale confirmation and request review of the latest version. Successful publication locks the trip and makes the ordered itinerary available to all members. It does not create a public link.

## 4. Quality requirements

These targets are proposed for the group project. Each has an observable [acceptance scenario](acceptance.md).

| ID | Quality | Proposed target |
| --- | --- | --- |
| NFR-01 | Access control | Enforce the role and trip boundary on every server operation. No unauthorised read or successful write in the access matrix checks. |
| NFR-02 | Concurrent editing | Two writes based on the same draft revision cannot silently overwrite one another. At most one succeeds. The other editor receives a conflict and can reload. Publication follows the same rule. |
| NFR-03 | Persistence | After an application restart with storage retained, members, date selections, votes and the published order must be identical. |
| NFR-04 | Usability | At 390 px and 1366 px viewport widths, the vote, schedule and publication flows must be usable without page-wide horizontal scrolling. Validation errors identify the affected field or conflicting item. |
| NFR-05 | Response time | In a documented local environment with 10 members, 30 proposals and a 7-day itinerary, at least 95 of 100 warmed trip-view requests must succeed within 2 seconds each. Record hardware and timing. |

## 5. Course constraints

Demonstrate the client, server components and data storage. Plan at least three engineering highlights from the assignment list. Comprehensive testing, containerisation and API documentation are candidates for design review. Keep AI interaction and verification records across all five stages. The app does not need an LLM to support this workflow.
