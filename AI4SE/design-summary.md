# 6.2 Design and planning

**English** · [简体中文](design-summary.zh-CN.md)

**Interim report · 2.1–2.9**

We asked Codex to compare technologies with the Jakarta EE assignment and our approved collaboration rules. We retained the decision on engineering priorities and delegated the detailed stack. We chose four core highlights and one stretch goal after reviewing how each could be demonstrated. The four cover an integrated planning agent, comprehensive testing, containerization and API documentation. We will count CI/CD as complete once we have deployed a traceable build to a test environment and verified it there.

The design separates a Vue client, a modular Jakarta EE application on Open Liberty and a MySQL database. One transaction can check the latest itinerary, save the confirmed edits and record the actor. The agent can suggest changes. Members must preview and confirm them, and only the organiser can publish. We kept the product agent separate from our use of AI during development.

Codex compared the plan with the course categories and walked through concurrent inserts and stale previews. The first example exposed a gap in relying on item versions alone. The design now serialises the final check and write for each trip. Four document checks passed for 13 decisions, 15 features, 5 quality requirements, highlight priorities and bilingual references. Application tests and provider trials are pending. Further design work will address module interfaces, data structures and the remaining business boundaries.

We reviewed nine architecture decisions and narrowed the first release to desktop browsers. We asked for one private assistant thread per traveller and trip. A member shares a fixed snapshot and others can refine their own copies. We chose a Java planner and distance-based travel estimates to keep basic planning available when providers fail. The same schedule checks apply to both paths.

Codex traced concurrent changes through application and publication, updated the requirements to 75 cases and rendered nine PlantUML views in both languages. All 7 design checks and 19 requirements checks passed. These cover references, example arithmetic and model structure. We still need to exercise concurrent operations and provider failures in the application.

We asked Codex to draft the detailed designs together for a single team review. It documented the module contracts, relational schema, REST operations, algorithms, planning tools, desktop flows and repository conventions. The design checks linked 75 cases to 12 modules and compared the SQL, API and model references. The local prototype demonstrated a stale plan, sharing and publication with synthetic data. Six proposed choices still await our review.

| Evidence | Repository path |
| --- | --- |
| Exchanges and decisions | [AI4SE/log.md](log.md) |
| Technology choices | [docs/design/technology-stack.md](../docs/design/technology-stack.md) |
| Demonstration plan | [docs/design/engineering-highlights.md](../docs/design/engineering-highlights.md) |
| Checks and results | [docs/design/check.py](../docs/design/check.py) · [docs/design/check-results.txt](../docs/design/check-results.txt) |
| Technology selection commit | [850bd5db78a6a56edb7c5305255036d3ffcd942e](commits/850bd5db78a6a56edb7c5305255036d3ffcd942e.txt) |
| Architecture and decisions | [Overview](../docs/design/system-architecture.md) · [Decisions](../docs/design/architecture-decisions.md) · [Models and review](../docs/design/architecture-review.md) |
| Architecture commit | [963a27fe3e062578093b86fcf7dc4b29afea3571](commits/963a27fe3e062578093b86fcf7dc4b29afea3571.txt) |
| Detailed design | [Review](../docs/design/detailed-design.md) · [Results](../docs/design/detail-results.txt) · [be3c5a7b4df2b831c4901cd7c160926ffc74a660](commits/be3c5a7b4df2b831c4901cd7c160926ffc74a660.txt) |
