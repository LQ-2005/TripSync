# TripSync | Release scope

**English** · [简体中文](scope.zh-CN.md)

**Version 1.1 · Requirements** · Deliver the collaborative trip workflow with an AI planning assistant. All 25 business decisions are recorded in the [rulebook](business-rules.md).

- D1 · Keep travel planning and exclude accounting and settlement.
- D2 · Include common dates, activity voting and conflict detection.
- D3 · Members edit together. Only the organiser publishes. The agent proposes changes for a person to approve.

## Delivery boundary

| ID | Feature | Release | Decisions |
| --- | --- | --- | --- |
| FR-01 | Accounts | Include | BR-02 |
| FR-02 | Personal centre | Include | BR-03 |
| FR-03 | Trips | Include | BR-05, BR-09, BR-13, BR-24 |
| FR-04 | Membership | Include | BR-01, BR-06, BR-07, BR-08, BR-13 |
| FR-05 | Date matching | Include | BR-10, BR-11, BR-12 |
| FR-06 | Proposals | Include | BR-14, BR-15 |
| FR-07 | Voting | Include | BR-16, BR-17, BR-18 |
| FR-08 | Shared itinerary | Include | BR-19, BR-20, BR-22, BR-24 |
| FR-09 | Schedule checks | Include | BR-21 |
| FR-10 | Proposal comments | Include | BR-25 |
| FR-11 | In-app notifications | Include | BR-25 |
| FR-12 | Review and release | Include | BR-18, BR-22, BR-23, BR-24 |
| FR-13 | Administration | Include | BR-04 |
| FR-14 | Daily map | Include | BR-21, BR-25 |
| FR-15 | Planning agent | Include | BR-14, BR-17, BR-19, BR-21, BR-22, BR-23, BR-24 |
| FR-16 | PDF export | Optional | BR-25 |
| FR-17 | Shared accounting | Exclude | D1 |
| FR-18 | Settlement | Exclude | D1 |

Release 1 includes 15 features. The map and notifications support the planning workflow. Comments stay lightweight. PDF export is the only optional item here. The [acceptance scenarios](acceptance.md) treat it separately.

## Later or outside this release

Weather integration, complaints and appeals, email invitations, recovery of cancelled trips, renewed date negotiation, real-time traffic, WebSocket collaboration and version rollback remain future options. Live chat, GPS navigation, external bookings, persistent travel profiles, autonomous actions and multiple agents are outside release 1. Email verification remains required. Travellers can describe weather in a prompt without a live weather feed.

**Desktop scope.** Use one Vue application with separate member and administrator layouts. Phone and tablet optimisation, PWA installation, offline plans, system push, a full-screen chat, multiple threads and group voting on alternative plans are outside this release. Resetting an expired candidate window before date selection is allowed. Dates already selected stay outside negotiation.

FR-15 includes a contextual sidebar, private history, cancellable jobs, shared snapshots, independent copies and an optional switch to a required Java fallback when the model fails. See the [architecture decisions](../design/architecture-decisions.md) and [remaining questions](review.md).
