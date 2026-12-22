# 6.1 Requirements

**English** · [简体中文](requirements-summary.zh-CN.md)

Our group explored a planning assistant for friends who need to agree on a trip. We asked AI to develop the idea, compare alternatives and turn our decisions into rules and acceptance scenarios. We removed expenses and settlement to concentrate on coordination. We also separated shared editing from the organiser’s authority to publish.

We reviewed 25 business decisions. We rejected the initial requirement to wait for every response. Members can mark a day as negotiable and the organiser can confirm a provisional date after reviewing outstanding replies. A member who has yet to respond carries no weight. Someone who explicitly cannot attend counts in the result.

We promoted the planning agent into the first release. Members can request places in natural language, use group votes to guide an itinerary and refine a day without replacing the rest. Each change requires preview and human confirmation. We asked for stale proposals to be regenerated using the original instructions so that a member’s edit cannot be silently lost. The daily map, notifications and comments are included. PDF export is conditional and weather integration is deferred.

We checked the proposed rules through follow-up decisions on missing replies, vote withdrawals and edits made during AI preview. Codex mapped the outcomes to 15 required features, 5 quality requirements and 55 required acceptance scenarios. All 16 document and example checks passed, including a five-person date calculation, the 50% participation boundary and overnight conflict examples. These results concern the specification. Application tests will follow implementation.

| Evidence | Repository path |
| --- | --- |
| Exchanges and decisions | [AI4SE/log.md](log.md) |
| Scope | [docs/requirements/scope.md](../docs/requirements/scope.md) |
| Specification | [docs/requirements/SRS.md](../docs/requirements/SRS.md) |
| Rules | [docs/requirements/business-rules.md](../docs/requirements/business-rules.md) |
| Criteria | [docs/requirements/acceptance.md](../docs/requirements/acceptance.md) |
| Review | [docs/requirements/review.md](../docs/requirements/review.md) |
| Check and results | [docs/requirements/check.py](../docs/requirements/check.py) · [docs/requirements/check-results.txt](../docs/requirements/check-results.txt) |
| Initial draft commit | [d373375ff746b89e9747f4bf845438c6e558be59](commits/d373375ff746b89e9747f4bf845438c6e558be59.txt) |
| Reviewed baseline commit | [2a9830b739281c5b4f50bed418a19ae7951ce7ee](commits/2a9830b739281c5b4f50bed418a19ae7951ce7ee.txt) |

**Subsequent revision.** The counts above describe the original baseline. During [architecture review](../docs/design/architecture-review.md) we revised desktop scope and added AC-56 through AC-75. See [section 6.2](design-summary.md) for the revision and its evidence.

**v1.2.** The [design review](../docs/design/design-review.md) refined six existing cases without renumbering the 75 cases. See PLAN-008 in the [log](log.md).
