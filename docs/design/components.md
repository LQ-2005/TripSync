# 2.3 · Components and service contracts

**English** · [简体中文](components.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

![D10 Service contracts and write ownership](diagrams/10-components.svg)

[PlantUML source](diagrams/10-components.puml)

## 1. Contracts inside the WAR

Each REST resource calls its module’s application service. The signatures below are design names. A caller supplies its authenticated context separately. Use immutable inputs and return views without persistence entities. The [operation catalogue](api.md) defines the external boundary.

| Module | Representative service | Calls and guarantees |
| --- | --- | --- |
| M01 | AccountService.verify(email, purpose, code) → Account | Consume once, persist identity, rotate session. Mail failure leaves verification pending. |
| M02 | TripService.shift(Range, revision) → Impact | Preview with M04 and M07. On confirmation update dates, items and history atomically. |
| M03 | MembershipService.transfer(memberId) → Trip | Confirm membership in this trip. Replace the sole organiser reference. |
| M04 | MatchingService.rank(days, replies) → Matches | M03 supplies active members. M02 commits a choice only after recomputing. |
| M05 | ProposalService.change(input, version) → Proposal | Check M07 references, use M11 for lookup, reset M06 ballots on confirmed core edits. |
| M06 | VotingService.cast(proposalId, choice) → Votes | M03 and M05 supply membership and proposal. Replace only the caller’s ballot. |
| M07 | ItineraryService.apply(candidate, version) → Itinerary | Resolve immutable input through an application coordinator. Recheck M03, M05 and M11 inputs. Write through TripWriteGuard. |
| M08 | PlanningService.submit(Plan) → Job | Read M04–M07 and M11 through scoped queries. Save private output, notify via M10. |
| M09 | PublicationService.publish(Publish) → Trip | Combine M06 risks and M07 checks. Only M02 changes trip state. |
| M10 | CollaborationService.notify(event) → recipients | Resolve eligible accounts and save notices in the originating transaction. Recheck access on open. |
| M11 | GeographyService.estimate(Route) → Estimate | Isolate provider calls and return provenance, uncertainty and manual review flags. |
| M12 | AdminService.restrict(target, reason) → Audit | Route changes through M01 or M02. Record the actor. Read summary projections only. |

## 2. Coordinated writes

TripWriteGuard starts a short JTA transaction, locks the trip first and reads the latest state. Acquire related membership, proposal and item rows in stable ID order. Commands sharing a trip invariant follow this protocol, including votes, feedback and membership changes. Domain checks, changes, revision increments, audit and notices succeed together. Build route estimates before locking and recheck their input references afterward. On mismatch release and refresh. Keep provider calls outside the lock.

Avoid cyclic writes. A use-case coordinator asks the owning modules for checks and commands. For example, on departure M03 removes access, M04 deletes availability, M06 deletes votes and M08 closes access to outstanding work. Retain M05 proposals and M07 history. Recompute scores on read. Account and trip restrictions are checked even for delayed jobs.

## 3. Primary test ownership

Assign each existing [case](../requirements/acceptance.md) once for tracking. Cross-module fixtures exercise every participating service. This mapping covers module responsibilities only. Stage 2.10 is deferred.

| Module | Primary requirement | Cases |
| --- | --- | --- |
| M01 | FR-01, FR-02, NFR-01 | AC-01, AC-02, AC-21, AC-27, AC-28, AC-56, AC-64, AC-68 |
| M02 | FR-03, NFR-05 | AC-03, AC-04, AC-26, AC-33, AC-34, AC-35, AC-52, AC-70, AC-71 |
| M03 | FR-04 | AC-05, AC-06, AC-30, AC-31, AC-32 |
| M04 | FR-05 | AC-07, AC-08, AC-09, AC-10, AC-36 |
| M05 | FR-06 | AC-11, AC-38, AC-39, AC-67 |
| M06 | FR-07 | AC-12, AC-13, AC-40, AC-41 |
| M07 | FR-08, FR-09, NFR-02, NFR-03 | AC-14, AC-15, AC-16, AC-17, AC-18, AC-22, AC-23, AC-24, AC-45, AC-46, AC-47, AC-57, AC-66, AC-69, AC-75 |
| M08 | FR-15, NFR-03 | AC-37, AC-42, AC-43, AC-44, AC-58, AC-59, AC-61, AC-62, AC-63, AC-65, AC-72, AC-73 |
| M09 | FR-12, NFR-04 | AC-19, AC-20, AC-25, AC-48, AC-49, AC-50, AC-51, AC-74 |
| M10 | FR-10, FR-11 | AC-54, AC-55, AC-60 |
| M11 | FR-14 | AC-53 |
| M12 | FR-13 | AC-29 |
