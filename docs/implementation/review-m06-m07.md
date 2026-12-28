# M06/M07 Code Review Record (Chen Haozong 2453197)

[简体中文](review-m06-m07.zh-CN.md) · **English**

Review scope: M06 voting (`backend/.../voting/`), M07 schedule editing · time and conflict · concurrent versioning (`backend/.../itinerary/`, `shared/TripWriteGuard`, `shared/Idempotency`, `shared/Fingerprints`).
Acceptance scenarios: AC-12, 13, 40, 41 (M06); AC-14~18, 22~24, 45~47, 57, 66, 69, 75 (M07), 19 items in total.
Review method: AI-assisted static review (class-by-class reading + verification against acceptance scenarios) + human review + API dynamic testing (Docker Compose deployment).

## 1. Acceptance Scenario Checklist

The table records the original code review. A check mark indicates implementation evidence. Sections 4 and 6 identify the checks actually run.

| AC | Checkpoint | Implementation Location | Static review |
|---|---|---|---|
| AC-12 | Re-voting and repeated submissions do not double-count; the unvoted list and progress are visible | `VotingService.vote()` upsert; `build()` aggregates missing | ✅ |
| AC-13 | 50%→75 points recommended; 25%→100 points still waiting; zero votes means no score | `VoteScorer.score()` (arithmetic re-checked: 150/2=75, 100, null) | ✅ with unit tests |
| AC-40 | Four tiers of 80/60/40/30 points; none forces scheduling | `VoteScorer` thresholds 80/60/40; voting does not write the itinerary | ✅ |
| AC-41 | Vote changes and withdrawals update vote counts and tiers; activities are not auto-moved or deleted | `VotingService` writes only the ballot; no deadline field | ✅ |
| AC-14 | Add/edit/remove succeed, vote counts are preserved; the day view is ordered and includes blank days | `ItineraryService.add/edit/remove`; `items()` sorted by startUtc | ✅ |
| AC-15 | Cross-day allowed, same-day requires confirmation, time notes are independent, cross-trip rejected | `ScheduleValidator.duplicates()` same-day WARNING; `requireProposal()` validates tripId | ✅ |
| AC-16 | All three museum-overlap cases are blocked and the conflicting item is identified | `ScheduleValidator` sweep-line OVERLAP (algorithm completeness verified) | ✅ |
| AC-17 | Back-to-back allowed, self-edit allowed, overlap rejected | `entries(tripId, excludeItemId)` excludes self; `isBefore` strict comparison | ✅ |
| AC-18 | Zero-duration / inverted / out-of-range / overnight violations blocked | `DURATION`/`RANGE`/`CROSS_NIGHT` checks + DB `CHECK (end_utc > start_utc)` | ✅ dual safeguard |
| AC-22 | For the same item only one side succeeds; independent edits all succeed; conflicting adds at most one | `entity.rev != expectedVersion` + `TripWriteGuard` pessimistic row lock | ✅ |
| AC-23 | Stale publications are rejected; conversely late edits are rejected | `PublicationService` planRev/reviewRev dual-version OUTDATED | ✅ |
| AC-24 | All state kinds remain consistent after restart | Flyway migration + MySQL persistence | ✅ (dynamic retest pending) |
| AC-45 | Accommodation is exempt from overlap; transport/other may span midnight; none may exceed the range | `exemptFromOverlap()`/`allowsMidnight()`/RANGE | ✅ |
| AC-46 | Insufficient transfer time / confirmed closure notices may continue; missing route uses tiered estimate; unknown does not declare closure | TRANSFER/HOURS at WARNING level; `covers()` returns null for unknown without alert | ✅ |
| AC-47 | History includes actor/time/target/change summary/source; no rollback | `TripChangeEntity` (actor/happenedAt/target/before/after/source) | ✅ |
| AC-57 | Differences are shown after refresh; re-edit must re-validate | ETag=planRev; `edit()` re-runs `validate()` each time | ✅ |
| AC-66 | 1/5/15/16km→15/30/60/90; missing coordinates 30; same place 0; cross-city 120 manual confirmation; unknown remains unknown | `TransferEstimator.estimate()` (tier arithmetic re-checked) | ✅ with unit tests |
| AC-69 | Non-existent times rejected; duplicate times forced offset; cross-timezone overlaps blocked | `TimePointResolver.resolve()` Q2 rules; UTC overlap check | ✅ with unit tests |
| AC-75 | At most one success for competing applications; a failure rolls back entirely | `TripWriteGuard` REQUIRES_NEW transaction + version check | ✅ |

## 2. Issues Found

### BUG-1 | Idempotent replay of a deleted entry causes NPE 500 (fix recommended)

- **Location**: `ItineraryService.add()` lines 134–137 + `ItineraryViews.item()` line 23
- **Reproduction**: `POST /items` (with Idempotency-Key) succeeds → `DELETE /items/{id}` deletes the entry → client times out and retries with the same Idempotency-Key
- **Actual**: `idempotency.replay()` returns the original entry id, `em.find()` queries the deleted row and returns null, `ItineraryViews.item(null)` dereferences null → NPE → 500. The idempotency receipt for that key is retained permanently, so subsequent retries keep returning 500
- **Expected**: Return 404/410 or an explicit business error instead of 500
- **Impact**: Concurrency/retry boundary (AC-22/75 semantics), low probability but genuinely triggerable

### BUG-2 | DUPLICATE warning ID collision, linking checkboxes (IMP-023 residual)

- **Location**: `ScheduleValidator.duplicates()` line 140, id is `"DUPLICATE-" + proposalId`
- **Reproduction**: The same proposal is scheduled 3 times on the same day → 3 DUPLICATE warnings share the same id → checking one in the panel checks all
- **Actual**: Same defect pattern as `TRANSFER-new` before the IMP-023 fix; that fix only covered draft new-entry keys (`new1`/`new2`), not the DUPLICATE class
- **Evidence**: `ScheduleValidatorTest.sameDayRepeatIsAWarning` only tests 2 repeats (1 warning), does not cover 3 or more
- **Recommendation**: Add a sequence number to the id (e.g. `DUPLICATE-<proposalId>-<n>`) or use a composite key of itemIds

### Minor Observations (do not block delivery)

1. `ItineraryService.history()` `setMaxResults(200)`: the history view is truncated when changes exceed 200 entries (the DB still retains them). AC-24's "history consistency" has a boundary case on very large itineraries
2. `VotingResource.vote/withdraw` does not call `lifecycle.refresh()` (`GET votes` does): date-driven state transitions may take up to 5 minutes (sweep cycle) to take effect
3. `BallotEntity` JPA layer does not declare `@UniqueConstraint(proposal_id, member_id)` (already present at the DB layer; Flyway manages the schema, so this is safe in practice); declaring it is recommended to guard against future JPA table creation

## 3. Unit Test Evidence

`mvn test` (backend directory, JDK 25 / `-release 17`, Maven 3.9.16): **Tests run: 45, Failures: 0, Errors: 0, Skipped: 0**, BUILD SUCCESS.

| Test Class | Cases | Result | Coverage |
|---|---|---|---|
| VoteScorerTest | 5 | ✅ | AC-13 thresholds and waiting state |
| ScheduleValidatorTest | 11 | ✅ | AC-16/17/18/45/46 conflicts and warning severity levels |
| TimePointResolverTest | 5 | ✅ | AC-69 non-existent times / duplicate times |
| TransferEstimatorTest | 5 | ✅ | AC-66 tiered estimates |
| DateMatcherTest | 5 | ✅ | Date matching (M04 cross) |
| PlacesServiceTest / JavaPlannerTest / PlanCodecTest / PlanEvaluatorTest | 14 | ✅ | Cross-module regression for remaining modules |

## 4. Original API run (15/16)

Docker Compose deployment (MySQL 8.4 + Open Liberty + Nginx + Mailpit), with a Python script invoking the REST APIs for live testing:

| Test Item | Scenario | Result |
|---|---|---|
| Registration / login | 3 accounts registered, verification codes, sessions | ✅ |
| Trip and invitations | Create a fixed trip and invite two members | ✅ |
| Proposal | Create the museum proposal | ✅ |
| AC-12 | Re-voting does not double-count (3 people: Ada votes, Ben changes vote, Chen does not vote) | ✅ want=2 unvoted=1 |
| AC-13 | Low participation waiting (1 vote / 3 people) | ✅ WAITING |
| AC-13 | Zero votes means no score | ✅ score=None |
| AC-41 | Voting leaves an empty itinerary empty | ✅ items=0 |
| AC-14 | Add activity | ✅ id=1 rev=1 |
| AC-14 | Edit activity (change time) | ✅ rev=2 |
| AC-16 | Overlapping insertion blocked | ✅ 409 |
| AC-17 | Back-to-back triggers DUPLICATE requiring confirmation (AC-15 same-day confirmation mechanism) | ❌ Expected 201, received 409 ACK_REQUIRED |
| AC-18 | Zero duration blocked | ✅ 409 |
| AC-18 | Inverted time blocked | ✅ 409 |
| AC-22 | Stale version edit rejected | ✅ 412 |
| AC-47 | History contains actor and action | ✅ 3 records |
| AC-14 | Remove activity | ✅ 204 |

**Test script**: `50625fb:test_m06_m07.py` (original version).

## 5. Manual Review Notes

The conclusions above were generated with AI assistance; key arithmetic (VoteScorer thresholds, TransferEstimator tiers), concurrency semantics (pessimistic lock + REQUIRES_NEW) and edge conditions (zero duration / overnight / daylight saving time) have been manually verified. Unit tests 45/45 all pass; API dynamic tests 15/16 pass (AC-17 failed because the script omitted the same-day confirmation required by AC-15). Final conclusions are subject to human review.

## 6. Pre-merge retest · 2026-12-28

The isolated integration of #1, #11 and #12 used a JDK 17 WAR and a dedicated Docker Compose stack. The original script reproduced 15/16. The [revised API script](../../test_m06_m07.py) passed 16/16 including setup. AC-17 scheduled the same proposal in adjacent slots at the same place, checked the single duplicate warning, acknowledged it and verified HTTP 201. AC-41 changed and withdrew a vote on a scheduled low-scoring proposal and checked both the score changes and unchanged item. AC-47 checked actor, action, time, source, object and changes.

The combined backend passed 60 unit tests. Separate live API checks verified HTTP 404 for replay after deletion (#7). Three same-day occurrences produced three distinct warning IDs (#8). Acknowledging one was insufficient and acknowledging all allowed the save.

The 19 scenarios still require individual acceptance. AC-22 only verified HTTP 412 for a stale version. Concurrent edits, publication races, full state verification across restart, competing applications and rollback under injected failure (AC-22, 23, 24, 75) and Testcontainers integration tests remain pending.
