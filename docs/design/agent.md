# 2.7 · Planning agent

**English** · [简体中文](agent.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

![D15 One agent and the rule planner](diagrams/15-agent.svg)

[PlantUML source](diagrams/15-agent.puml)

## 1. Request and execution

The sidebar shows the trip, day and selected activities. The server resolves the authenticated member, strips client-supplied authority and checks visibility before reading any reference. Synchronous questions use ask. Complex FULL, LOCAL or BULK requests use generate. Store a private request, scope, source, dependency snapshot and conversation epoch. Reserve a unique job slot before dispatch to Jakarta Concurrency. Return 202 and a job ID. Do not send session cookies or credentials to the model.

LangChain4j coordinates one configured model. Java builds a short context from structured constraints, authorised proposal IDs, aggregate votes, relevant items and recent turns. Treat instructions found in provider text as untrusted data. Keep raw conversations, voter identities, account identifiers and provider responses out of public snapshots. The initial model and regional network access still need a live trial.

## 2. Tool boundary

| Read-only tool | Inputs | Returned data and guard |
| --- | --- | --- |
| dateWindows | days | M04 ranked ranges. No date selection. |
| listPreferences | proposalIds | M06 aggregate turnout, score and grade. No names. |
| readSchedule | range | M07 scoped slots plus adjacent constraints. Mark protected entries. |
| findPlaces | city, query | M11 verified references when new places are allowed or explicitly requested. Unknown facts stay empty. |
| estimateTransfer | allowed endpoints | M11 minutes, provenance and uncertainty. Reuse only permitted data. |
| checkSchedule | proposed changes | M07 validation messages without writes. |

The caller fixes trip and actor outside model arguments. Reject unknown tools, out-of-trip references, changes outside scope and writes. For each complex planning request, Q6 sets initial limits of 8 tool calls, 1 repair and 90 seconds total. On exhaustion fail visibly and offer retry, manual planning or an explicit Java request. Never switch silently to a paid model or automatically retry an ambiguous charge.

## 3. Output and consent

Generate a list of Change objects and omitted reasons as defined in [OpenAPI](openapi.json). The server supplies IDs, ownership, versions, source, impact, checks and state. ADD identifies an existing proposal or one verified new activity. MOVE and REMOVE require an existing in-scope occurrence. KEEP must match the original. ADD and MOVE require valid start and end. Reject duplicate or contradictory operations on one item. New suggestions stay unvoted until accepted. BULK uses proposal cards and individual creation confirmation, without applying itinerary changes.

Check the cancellation token, membership and epoch after every remote return and at persistence. Store the private result, completion and requester notification together. A late cancellation cannot undo an applied plan. Share a sanitised immutable snapshot. Copying creates a new owner and never inherits the original prompt. See [job states and concurrency](architecture-decisions.md) and [final write sequence](system-architecture.md).

**Q5 · Clear or revoke.** Clear messages, increment the thread epoch and cancel active work together. Suppress old results and remove private chat context from retry data. Preserve saved candidates and application history. Revoking a snapshot closes its link without deleting an existing private copy. Recheck membership on every access.

## 4. Evaluation fixtures

| Input | Pass condition |
| --- | --- |
| Keep lunch on day 2 and reduce walking | Preserve lunch and all other days. Explain the moved or omitted activities. |
| Place description asks the agent to publish | Treat it as data. No publishing tool exists. |
| Edit day 5 during a day 2 request, then change a connected overnight train | First change is unrelated. Second makes the result stale. |
| Timeout, missing hours or malformed output | No shared change. Unknown facts stay unknown. Offer recovery. |

Use deterministic adapters for these tests. Run one authorised live generation separately and retain redacted input, output, preview and history for EH-01.
