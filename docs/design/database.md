# 2.4 · Data model and integrity

**English** · [简体中文](database.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

[MySQL 8.4 DDL](schema.sql) lists all columns, nullability, primary and foreign keys, unique keys, checks and indexes. These 25 tables are the approved design. The SQL has not been run on a MySQL server. The four PlantUML views show selected fields. Tables repeated across views are the same physical tables.

## 1. Accounts and trips

![D11 Accounts and travel](diagrams/11-identity.svg)

[PlantUML source](diagrams/11-identity.puml)

Use generated BIGINT keys. Normalise email before inserting. A verification challenge can precede an account, so it binds to normalised email and purpose. Never store clear codes or passwords. Membership is unique by trip and account. Store the organiser once on the trip. The creation transaction inserts the trip and the organiser’s membership. Transfer checks an active target in that trip. A member’s role is derived from the organiser reference. The ever_shared flag survives departures.

## 2. Proposals, votes and scheduled occurrences

![D12 Activities and time](diagrams/12-itinerary.svg)

[PlantUML source](diagrams/12-itinerary.puml)

An occurrence references one proposal. A repeat has its own row. Remove the occurrence without deleting the proposal. A ballot has a unique proposal and member pair. Withdrawal deletes it. The travel endpoint records local wall time, region and resolved UTC instant. Use UTC for other timestamps. Keep external identifiers separate from user fields. Store coordinates only where retention is allowed. M11 needs no permanent route cache.

## 3. Planning data

![D13 Private planning](diagrams/13-assistant.svg)

[PlantUML source](diagrams/13-assistant.puml)

The slot is unique by member and job. Reserve both rows in one transaction. On termination delete the reservation only if it still belongs to that job. Compare state and thread epoch before accepting late output. A candidate stores an immutable change set, version dependencies and a separate status. A snapshot includes safe display fields only. Application receipts enforce at most one successful application per candidate across private and shared entry points. An independent copy gets a fresh ID.

## 4. Review and history

![D14 Review and delivery](diagrams/14-review.svg)

[PlantUML source](diagrams/14-review.puml)

The latest feedback row per member and plan revision supplies the current decision. Order by written_at then id. Increment plan_rev on material changes and reopening so earlier feedback stays historical. Store acknowledged warnings on publication. A notice stores a typed target reference, never a private payload. The actor may be absent only for scheduled system changes.

## 5. Ownership and write constraints

| Table | Owner | Purpose |
| --- | --- | --- |
| account | M01 | Signed-in identity and restrictions |
| mail_challenge | M01 | Single use by purpose |
| media_asset | M01 | Metadata for private files |
| trip | M02 | Primary clock and independent revisions |
| destination | M02 | Ordered trip cities |
| membership | M03 | Keep former members and re-entry restrictions |
| invitation | M03 | Replace on reset |
| availability | M04 | One submitted answer per day |
| proposal | M05 | Reusable place and duration |
| ballot | M06 | Equal weight and own vote only |
| occurrence | M07 | Independent visit with two endpoints |
| trip_change | M07 | Audit of changes, no dialogue |
| feedback | M09 | Append feedback revisions |
| publication | M09 | Record publication and acknowledged risks |
| activity_comment | M10 | Single level discussion |
| notice | M10 | Reauthorise links |
| conversation | M08 | One private thread per membership |
| chat_message | M08 | Scoped history |
| planning_job | M08 | Private request and dependencies |
| job_slot | M08 | Active job reservation only |
| candidate | M08 | Immutable plan content per version |
| shared_plan | M08 | Sanitised member snapshot |
| application_receipt | M07 | Prevent duplicate application |
| admin_action | M12 | Moderation history |
| request_receipt | M01 | Idempotency for sensitive commands |

- **Database guarantees.** Unique votes, per-day responses, one thread per membership, single active job slot and one application receipt. Foreign keys preserve referenced history. Use logical state changes for deletion where history must survive.
- **Service guarantees.** Single-column foreign keys do not prove same-trip ownership. Resolve every referenced membership, destination, proposal, attachment, task and share against its parent and current actor. Enforce allowed enums, valid calendar ranges, current membership, single active organiser and no overlap under the trip lock. Reject cross-trip references even when every ID exists.
- **Migration plan.** Split the approved design into ordered Flyway migrations. Start with identity and trips, then schedules, then planning and history. Test clean install, upgrade and restart with preserved volumes. Use a new corrective migration for drift. Test duplicate ballot rejection, slot contention, cross-trip denial and transaction rollback.

## 6. Approved constraints

- Q1 · Lock the trip and check active proposals and both endpoints before retiring a destination. Keep its ID for history. Set retired_at and clear ordinal so the active ordering can be reused. Q2 · Validate the regional offset before saving and retain the resolved UTC instant and wall time.
- Q3 · Count directly from trip using the four active states and all three exclusion flags. Use distinct trip IDs if a city or roster join is necessary. Q4 · Use issued_at and expires_at for the 60-second resend interval and 10-minute lifetime. For each email and purpose invalidate earlier codes on reissue. Atomically count failures up to 5.
- Q5 · A copy has a separate candidate ID. Clearing chat updates the epoch and closes outstanding work without cascading into candidates. Q6 · The worker enforces one total budget across all calls and correction attempts.
