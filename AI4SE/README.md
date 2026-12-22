# TripSync | AI4SE recording guide

**English** · [简体中文](README.zh-CN.md)

The team shares one [log](log.md) with a heading for each of the five stages. Append entries in chronological order. Use the template at the end for each task where AI materially influenced requirements, design, code, testing or delivery. Keep related follow-ups in one entry in their original order.

Keep exchanges that explain a requirement, design choice or verification result. Omit routine questions, progress checks and repeated confirmations. Summarise group discussions as background and use direct quotations only for verifiable excerpts.

## Requirements archive

The [baseline](../docs/requirements/README.md) reflects 25 decisions. REQ-001 through REQ-002 cover the initial draft. REQ-003 through REQ-009 cover this review. Both work commits have saved diffs. See the [review matrix](../docs/requirements/review.md) and [section 6.1](requirements-summary.md). Record actual participants, dates and outcomes when the group tests the application.

## Design review completed · 2.10 deferred

PLAN-001 and PLAN-002 cover the [technology choices](../docs/design/technology-stack.md) and [4+1 plan](../docs/design/engineering-highlights.md). See the [section 6.2 draft](design-summary.md). Run `python docs/design/check.py` and `python tools/check_bilingual.py` to check references and language pairs. Use `python docs/design/check_detail.py` for detailed design references.

PLAN-003 to PLAN-006 record the [architecture review and PlantUML catalogue](../docs/design/architecture-review.md). Requirements v1.1 preserves the original case IDs and adds 20 cases. Rerun `python docs/requirements/check.py` when checking the revised baseline.

PLAN-007 records preparation of the [detailed design](../docs/design/detailed-design.md). PLAN-008 records approval of Q1–Q6 and the [2.11 review](../docs/design/design-review.md). Stage 2.10 remains deferred. See [section 6.2](design-summary.md) for the evidence trail.

## Saving evidence

1. Commit the work and verification results. Check which files the commit contains.
2. Check that HEAD points to the work commit to be cited. If newer commits exist, substitute the actual ID for HEAD. Run the following commands in PowerShell at the repository root.

~~~powershell
$commit = git rev-parse HEAD
New-Item -ItemType Directory -Force -Path AI4SE/commits | Out-Null
git show --format="commit %H%n%s" --patch --output="AI4SE/commits/$commit.txt" $commit
Write-Output $commit
~~~

3. Inspect the export. Redact credentials and personal information from evidence and excerpts. Identify any redactions. Add the actual commit ID and export path to the log in a later commit. Leave the original work commit intact. Cite the work commit once for that task and keep the subsequent archive commit separate.

## Examples by stage

| Stage | Output | Team check |
| --- | --- | --- |
| Requirements | Scope and acceptance criteria | Compare each item with team decisions and user scenarios. |
| Design and planning | Tables, APIs and permission matrix | Walk through two members voting and one changing their vote. |
| Implementation | Voting endpoint | Record before and after data and API responses. |
| Testing and review | Conflict tests and fixes | Save test output and the retest after a fix. |
| Delivery | Deployment guide and sample configuration | Start from a clean environment, complete a core task and record the outcome. |

## Before submission

Write a subsection for each of the five stages in section 6 of the English report. Include the objective, steps requested of AI, outputs, checks and observed results, evidence paths and at least one relevant commit ID per stage. Connect each concise summary to the log and evidence. Include the changes from every cited commit in the source folder. Reference existing files by path. Extract the final ZIP and verify that every reference resolves.

## Bilingual maintenance

The English submission draft and Chinese review copy share a folder. Use the link at the top to switch languages. Create or edit both together, run `python tools/check_bilingual.py` at the repository root and compare their meaning.

## Reusable entry template

### [Entry ID] | [Short task name]

**Date / recorder / AI tool** — [...]
**Goal** — [...]
**Related requirement or issue** — [...]

#### Key exchanges in order

1. **User prompt** — [Redacted original excerpt]

   **AI reply** — [Relevant original excerpt]

2. **Follow-up instruction** — [...]

   **AI reply** — [...]

#### Team decision and rationale

- Accepted / revised / rejected — [Which suggestion, why, and what changed?]

#### Output and verification

- Output — [Repository-relative file path or link]
- Check — [Reviewer, steps or command, inputs and expected outcome]
- Actual result — [Observed outcome, remaining issues and any retest]
- Evidence — [Link to review notes, test output or other evidence]
- Relevant work commit — [Actual Git commit ID]
- Saved changes — [Link to exported changes]
