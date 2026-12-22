# TripSync | Engineering highlights

**English** · [简体中文](engineering-highlights.zh-CN.md)

**Team decision · 2026-12-22 · 4+1**

Assignment B requires at least three listed highlights, demonstration in the English presentation and coverage in report section 5. The category carries 15%. The team commits to four core items (P0) and prioritises a fifth (P1) if time permits. All five are planned. Replace plans with actual outcomes when preparing the report.

[Technology choices](technology-stack.md) · [Acceptance scenarios](../requirements/acceptance.md) · [AI4SE decisions](../../AI4SE/log.md)

## 1. What to demonstrate and retain

| ID | Priority | Assignment category | Technology |
| --- | --- | --- | --- |
| EH-01 | P0 | SE4AI with an LLM or agent | TS-06, TS-07 |
| EH-02 | P0 | Comprehensive software testing | TS-11 |
| EH-03 | P0 | Containerization | TS-04, TS-09, TS-12 |
| EH-04 | P0 | API documentation | TS-10 |
| EH-05 | P1 | CI/CD pipeline implementation | TS-12 |

### EH-01 · Show who controls the plan

Ask the integrated agent for a three-day trip using existing proposals and member votes. Request a quieter second day. Compare the preview with the saved plan. Have another member edit an affected activity. The old preview must fail to apply. Regenerate, confirm and check that only the intended day changed. Only the organiser may publish.

**Evidence** · Redacted model request and structured response, preview, stale rejection, final change history and a failure example. Identify any simulated providers. A mock alone cannot demonstrate live model integration. See AC-42, AC-43, AC-44 and AC-47.

### EH-02 · Test a decision and a race

Show four members with two votes worth 100 and 50. At 50% turnout, 75 merits a recommendation. Withdraw the second vote. A score of 100 at 25% turnout must still show waiting. In a database test race two overlapping inserts and allow at most one to succeed. Simulate a provider timeout and confirm manual edits still work.

**Evidence** · Reproducible commands, test reports, coverage, browser results, a case-to-test mapping and any failure with its retest. See AC-13, AC-22, AC-25 and AC-44. Report skipped cases explicitly.

### EH-03 · Restart without losing data

Using documented configuration, run `docker compose up -d --build` on a clean installation. Inspect service health and migration completion. Add a cover, vote and publish a trip. Recreate the containers while retaining the volumes. Sign in again and compare the image, votes, itinerary, status and history.

**Evidence** · Dockerfiles, Compose configuration, redacted example settings, startup output and before/after checks for AC-24. Include a fresh installation and a restart.

### EH-04 · Verify the published contract

Open /openapi/ui, inspect a vote operation and make a request using the documented session and CSRF flow. Repeat the same vote and check that it remains one vote. Attempt publication as an ordinary member. Compare the denial and unchanged trip with the documented response.

**Evidence** · Versioned OpenAPI export and redacted success and denial examples for AC-12 and AC-21. Check that all implemented public operations have documented input, output and error cases.

### EH-05 · Trace a release from commit to deployment

Show a failed test blocking delivery. For a passing revision, link the Git commit to the built image digests, deploy those images to the test environment and verify a login and trip read. If the workflow stops at build and test, record CI only. Claim the full fifth highlight after deployment and smoke testing succeed.

**Evidence** · Workflow file, failed and successful run records, image digests, deployment output and smoke-test results. Include sanitised copies in the submission so the assessor can review evidence without repository credentials.

## 2. Keep the two AI assessments separate

The product agent is one engineering highlight. Project-wide AI4SE carries a separate 15% and belongs in report section 6. Preserve instructions, decisions, checks and commit evidence through all five stages. Within the 20-minute presentation, reuse one trip across the demonstration and show delivery evidence for the same release.
