# TripSync | Detailed design review

**English** · [简体中文](detailed-design.zh-CN.md)

**Stages 2.3–2.9 · Draft awaiting team confirmation**

[Open the interactive desktop demo](prototype.html) · [Approved direction](architecture-decisions.md) · [Requirements v1.1](../requirements/README.md) · [AI4SE](../../AI4SE/log.md)

Start with the demo. Generate a candidate, simulate a teammate’s edit and regenerate. Share it, copy it as a member and review as organiser. The choices below are proposed additions to the existing baseline. Team approval and application testing remain outstanding.

## 1. Review decisions

| ID | Proposed behaviour | Why it matters |
| --- | --- | --- |
| Q1 | Block removal of a city referenced by an active proposal or transport endpoint. Show the references. Reassign or remove them under existing rules first. | Avoid orphaned routes and silent loss of votes. Preserve historical references. |
| Q2 | On a repeated local time ask the user to choose the offset. Reject a nonexistent time. Keep lifecycle dates on the trip clock. | Avoid changing a journey by an hour without warning. |
| Q3 | Count Collecting, Scheduling, Published and Ongoing as active. Exclude expired, suspended and deleted trips. Count each trip once. | Keep the dashboard stable across multi-city trips. |
| Q4 | Use a 10-minute email code lifetime, a 60-second resend interval and a maximum of 5 failed attempts per code. Invalidate the previous code on resend. | These are initial configuration proposals for testing. |
| Q5 | Revocation closes the original snapshot link. An already copied private version remains independent while the recipient is a member. Clearing chat removes messages and cancels active generation, preserving saved candidates and applied history. | Separate withdrawal of access from deletion of other members’ work. |
| Q6 | Start with 8 tool calls, 1 correction and 90 seconds per complex request. On failure offer manual action, Java planning or retry. | Bound waiting and cost. Tune after real provider tests. |

## 2. Deliverables

| Stage | Design | Artefact |
| --- | --- | --- |
| 2.3 | [Modules and components](components.md) | 12 service boundaries and 75 acceptance assignments |
| 2.4 | [Data model](database.md) | [25-table DDL](schema.sql) and four ER views |
| 2.5 | [API catalogue](api.md) | [82 operations and 67 schemas](openapi.json) |
| 2.6 | [Planning algorithms](algorithms.md) | Five algorithms, inputs, boundaries and examples |
| 2.7 | [Agent](agent.md) | Tools, orchestration, constraints and evaluation |
| 2.8 | [Screen inventory](interface.md) | [Bilingual browser prototype](prototype.html) |
| 2.9 | [Development conventions](development.md) | Target tree, review workflow and validation |

Each model is editable in PlantUML. D10 covers component contracts, D11–D14 cover data, D15 covers the agent and D16 covers navigation. Links appear next to each SVG preview. Existing D01–D09 remain in the [architecture index](architecture-review.md). SQL and OpenAPI are shared technical contracts. The bilingual prototype switches languages in the header.

## 3. Evidence boundaries

[Detailed checks](detail-results.txt) cover structural consistency. The prototype uses local data. No MySQL migration, live model call, deployed REST operation, production security assessment or full-system acceptance run is claimed. The [team log](../../AI4SE/log.md) retains the review status. Allocation and final stage sign-off follow separately.
