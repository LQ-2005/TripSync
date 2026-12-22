# TripSync | System architecture

**English** · [简体中文](system-architecture.zh-CN.md)

**Stage 2.2 · Design baseline · 2026-12-22**

One desktop client and one Jakarta EE application serve a shared itinerary. Java enforces the same rules on manual edits, agent suggestions and fallback plans. Members choose what to apply. Only the organiser may publish. The diagrams describe the intended system. Implementation and runtime testing follow separately.

| Start here | What to look for |
| --- | --- |
| [Context](system-context.md) | Actors, access and provider boundaries |
| [Decisions](architecture-decisions.md) | AR-01 to AR-09, trade-offs and defaults |
| [Deployment](deployment-architecture.md) | Startup, storage, failure and recovery |
| [Review and model index](architecture-review.md) | Changes to requirements, cases and all nine PlantUML models |
| [Technology](technology-stack.md) · [Highlights](engineering-highlights.md) | Platform and demonstration evidence |

## 1. Running components

![D02 Application containers](diagrams/02-containers.svg)

[PlantUML source](diagrams/02-containers.puml)

Nginx serves the Vue build and proxies same-origin REST calls. Open Liberty runs the WAR, timers and background jobs. MySQL stores business state. Private images use a separate volume. Only map rendering requires browser access to a map provider. Planning, routes and email use backend adapters.

## 2. Inside the Java application

![D03 Backend layers](diagrams/03-layers.svg)

[PlantUML source](diagrams/03-layers.puml)

REST resources validate input and session context. Application services check the current user, trip and target, then coordinate domain rules and short transactions. The same services handle background work with an explicit requesting member or a narrowly scoped timer. Domain classes calculate matches, rankings and conflicts. Adapters implement storage and provider interfaces. No database lock spans a model call, polling interval or user decision.

## 3. Module boundaries

![D04 Module dependencies](diagrams/04-modules.svg)

[PlantUML source](diagrams/04-modules.puml)

These are logical modules inside one deployment. Each owns changes to its data. Cross-module operations call application services within a shared transaction when consistency requires it. The diagram shows the main dependencies. See [component contracts](components.md) and the [2.11 review](design-review.md).

| Module | Owns | Requirements |
| --- | --- | --- |
| M01 · Accounts | Profile, credentials, email verification and session | FR-01, FR-02 |
| M02 · Trips | Destinations, primary zone, dates, lifecycle and expiry flags | FR-03 |
| M03 · Membership | Invitations, restrictions, transfer and access checks | FR-04 |
| M04 · Availability | Responses, contiguous windows and rankings | FR-05 |
| M05 · Proposals | Activity details, duplicates and core changes | FR-06 |
| M06 · Voting | Named ballots, turnout and preference scores | FR-07 |
| M07 · Itinerary | Occurrences, conflicts, revisions and history | FR-08, FR-09 |
| M08 · Planning | Private threads, tasks, candidate snapshots, agent and Java fallback | FR-15 |
| M09 · Review | Confirmations, suggestions, warnings and publication command | FR-12 |
| M10 · Collaboration | Flat comments, notification recipients and read state | FR-10, FR-11 |
| M11 · Geography | Lookup, map data, route estimates and fallback buffers | FR-14, FR-09 |
| M12 · Administration | Aggregate metrics, moderation and audit history | FR-13 |

For example, removing a member updates membership, removes votes and availability, revokes access and preserves proposals and trip history. The organiser assumes management of orphaned proposals. A late job result must not reopen access. Each change either commits with its related updates or leaves the previous state intact.

## 4. Applying a private or shared plan

![D06 Plan, preview and commit](diagrams/06-planning.svg)

[PlantUML source](diagrams/06-planning.puml)

A member requests a quieter second day. The service stores the requested scope and dependency versions. The model can read authorised planning inputs through tools. If the service fails, the member can select the Java planner. Both produce a candidate with its source and a difference view. Saving a private result or sharing a snapshot leaves the shared schedule untouched.

On confirmation, resolve the stored candidate and its exact revision. Recheck access, lifecycle, current inputs, acknowledgement and conflicts. Commit accepted proposals with zero votes, changed items, revised confirmations, history and notices together. A duplicate submission cannot apply the same revision twice. If validation changes the candidate, present the difference again.

## 5. Publishing while others edit

![D07 Review under concurrent changes](diagrams/07-publication.svg)

[PlantUML source](diagrams/07-publication.puml)

Schedule edits, changes to review inputs and publication coordinate on the same trip during the final write. Lock the trip first, then read current records. Compare the schedule revision separately from the set of acknowledged risks and suggestions. Release the lock before requesting acknowledgement. A retry compares again. If publication wins, a delayed draft edit must pass the new state rules. Only future items may change during travel.
