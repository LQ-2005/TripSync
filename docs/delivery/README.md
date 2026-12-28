# TripSync | Delivery verification

**English** · [简体中文](README.zh-CN.md)

**2026-12-28 · Local release candidate** · [Deployment guide](../implementation/deployment.md) · [Acceptance matrix](acceptance-matrix.md) · [AI4SE log](../../AI4SE/log.md)

## What was tested

The application came from a clean export of [545420c](../../AI4SE/commits/545420c3f08a6b265a06ecd475593091613c05f4.txt). The implementation history is in [575c11c](../../AI4SE/commits/575c11cc334b4684429f63b476a538e776d7aaf5.txt). Delivery added a second packaging option, port mapping corrections, an executable smoke test and documentation. Both stacks used separate MySQL and media volumes, test accounts, local Mailpit and loopback bindings. No live model, map keys or external SMTP credentials were used.

| Check | Observation | Evidence |
| --- | --- | --- |
| Clean build | Node 24.15.0, npm 11.12.1, JDK 17, Maven 3.9.16. Client dependency installation, type check and production build succeeded. Offline host Maven packaging passed 63 tests. | [Unit output](evidence/unit.txt) |
| Standard container build | Docker 29.6.1 and Compose 5.3.0. After an interrupted first attempt, the ordinary Dockerfile built successfully on retry. Nginx, Liberty, MySQL 8.4.13 and Mailpit ran with host ports 38081, 39081 and 38025 for web, API and inbox. | [15 checks passed](evidence/standard-smoke.txt) |
| Host-built WAR | The prebuilt Dockerfile used the host WAR and MySQL driver. The corresponding ports were 28081, 29081 and 28025. | [15 checks passed](evidence/smoke-final.txt) |
| Storage and UI | Flyway applied V001 through V008 on both fresh databases. Edge rendered the sign-in form on the prebuilt stack. | [Migration flags](evidence/migrations.txt) · [Browser](evidence/browser.txt) |
| API catalogue | Runtime JSON and UI returned HTTP 200. The design omitted GET /trips/{trip}/restrictions. The organiser received the empty list and the ordinary member received 403. After correction all 85 method/path pairs matched. Schema equivalence was outside this check. | [Runtime](evidence/openapi.txt) · [Comparison](evidence/comparison.json) · [Catalogue](../design/api.md) |

## Repeat and interpret the checks

Follow the deployment guide. Run [the smoke script](../../tools/smoke_delivery.py) only on a disposable local stack. It registers two members, checks the invitation, collects two votes, verifies explicit Java planning when the model is unavailable, checks preview and confirmed changes, then verifies publication permissions and logout. The two runs exercised the same 15 checks. Local port overrides were also checked with Compose configuration output, which showed only 8081 and 9081 for web and API.

## Submission status

- Source code and AI4SE evidence are ready for review. [The review summary](../implementation/acceptance-summary.md) records 13 targeted passes. The matrix separates them from the 62 cases requiring individual evidence review. All 75 still await team sign-off.
- Prepare an English report PDF in the prescribed order covering team particulars, implemented features, illustrated user and deployment instructions, architecture and storage, engineering highlights, AI4SE across five stages and additional technical details. Verify names, matriculation numbers and contact details with the team.
- Prepare English slides in PDF. Include the project name and all members’ names and numbers on slide one. Rehearse the live demonstration within 20 minutes before questions.
- Put the source and evidence under `source/` and both PDFs under `documents/` in one final ZIP. The source-only archive is an intermediate deliverable. Canvas submission remains pending.
