# TripSync | First-release scope

**English** · [简体中文](scope.zh-CN.md)

**Purpose** · Help friends decide when to travel, choose activities and publish one shared itinerary. A group can complete the entire workflow without recording any money.

## Decisions from the project conversation

| Decision | What the user confirmed | Effect on the release |
| --- | --- | --- |
| D1 | Choose TripSync and drop accounting and settlement to control complexity. | Exclude expense entry, splitting, balances, settlement and payments. |
| D2 | Include all three proposed features. | Common-date matching, activity voting and schedule conflict detection are required. |
| D3 | All members edit the itinerary. Only the organiser publishes it. | An ordinary member can add, change and remove draft items. Publication is a separate permission. |

[Source excerpts and decisions](../../AI4SE/log.md) · [Detailed requirements](SRS.md)

## Proposed delivery scope

The following boundaries turn D1–D3 into a manageable release. They are recommendations for team review. The FR numbers follow the most recent project checklist.

| ID | Feature | First-release boundary | Reason |
| --- | --- | --- | --- |
| FR-01 | Accounts | Include registration, sign-in and sign-out | Each action needs a known participant. |
| FR-02 | Profile management | Defer editing and avatars. Capture a display name at registration. | A name is enough to identify trip members. |
| FR-03 | Trip management | Include create, list, view and planning details | A trip groups its own members, activities and dates. |
| FR-04 | Membership | Include invitations, joining, roster and trip roles | Keep planning private to the group. |
| FR-05 | Date matching | Include personal availability and common consecutive dates | D2. |
| FR-06 | Activity proposals | Include named suggestions with location and duration | A shared shortlist supports voting and scheduling. |
| FR-07 | Voting | Include one changeable preference per member per proposal | D2. |
| FR-08 | Daily itinerary | Include shared draft editing and ordered daily views | D3. |
| FR-09 | Time conflicts | Include validation on creation and edits | D2. |
| FR-10 | Comments | Defer | Voting covers the first decision workflow. |
| FR-11 | Notifications | Defer | A refreshed trip view shows current status. |
| FR-12 | Publication | Include organiser publication and a read-only final plan | D3. |
| FR-13 | Platform administration | Defer | Trip-level roles cover the current workflow. |
| FR-14 | Maps | Defer | Written locations suffice for scheduling. |
| FR-15 | In-app AI | Defer | The team can test matching and voting with fixed inputs. AI4SE still applies to development. |
| FR-16 | PDF itinerary export | Defer | Members can view the published plan in the app. |
| FR-17 | Shared accounting | Exclude | D1. |
| FR-18 | Expense settlement | Exclude | D1. |

## End-to-end outcome

An organiser invites two friends. All three submit availability and vote on proposals. The organiser sets a date range. The friends schedule activities on a shared draft, correct an overlap and review the daily view. The organiser publishes the latest version. All three can reopen the same final plan.

The proposal assumes one destination time zone, day-level availability, same-day activities and a shared trip schedule. Live cursors, booking services, route optimisation and real-time chat are outside this release. [Review open assumptions](review.md) before committing to a design.
