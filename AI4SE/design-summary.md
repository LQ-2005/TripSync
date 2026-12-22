# 6.2 Design and planning

**English** · [简体中文](design-summary.zh-CN.md)

**Interim report · Technology selection**

We asked Codex to compare technologies with the Jakarta EE assignment and our approved collaboration rules. We retained the decision on engineering priorities and delegated the detailed stack. We chose four core highlights and one stretch goal after reviewing how each could be demonstrated. The four cover an integrated planning agent, comprehensive testing, containerization and API documentation. We will count CI/CD as complete once we have deployed a traceable build to a test environment and verified it there.

The design separates a Vue client, a modular Jakarta EE application on Open Liberty and a MySQL database. One transaction can check the latest itinerary, save the confirmed edits and record the actor. The agent can suggest changes. Members must preview and confirm them, and only the organiser can publish. We kept the product agent separate from our use of AI during development.

Codex compared the plan with the course categories and walked through concurrent inserts and stale previews. The first example exposed a gap in relying on item versions alone. The design now serialises the final check and write for each trip. Four document checks passed for 13 decisions, 15 features, 5 quality requirements, highlight priorities and bilingual references. Application tests and provider trials are pending. Further design work will address module interfaces, data structures and the remaining business boundaries.

| Evidence | Repository path |
| --- | --- |
| Exchanges and decisions | [AI4SE/log.md](log.md) |
| Technology choices | [docs/design/technology-stack.md](../docs/design/technology-stack.md) |
| Demonstration plan | [docs/design/engineering-highlights.md](../docs/design/engineering-highlights.md) |
| Checks and results | [docs/design/check.py](../docs/design/check.py) · [docs/design/check-results.txt](../docs/design/check-results.txt) |
| Technology selection commit | [850bd5db78a6a56edb7c5305255036d3ffcd942e](commits/850bd5db78a6a56edb7c5305255036d3ffcd942e.txt) |
