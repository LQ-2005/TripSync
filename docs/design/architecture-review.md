# TripSync | Architecture review and models

**English** · [简体中文](architecture-review.zh-CN.md)

[Architecture](system-architecture.md) · [Decisions](architecture-decisions.md) · [Requirements v1.2](../requirements/README.md) · [Cases](../requirements/acceptance.md) · [AI4SE](../../AI4SE/log.md)

## 1. Architecture changes introduced in v1.1

Keep the original 25 business IDs and 15 required features. AC-25 now checks desktop windows. Add 20 scenarios for a total of 75 required cases. PDF export remains conditional. Use the [complete index](../requirements/review.md) for earlier mappings.

| ID | Decision | Rules | Key requirements | Cases | Models |
| --- | --- | --- | --- | --- | --- |
| AR-01 | Separate layouts | BR-01, BR-04 | FR-13, NFR-01 | AC-21, AC-56 | D01, D02 |
| AR-02 | Desktop scope | BR-21, BR-23 | NFR-04 | AC-25 | D02 |
| AR-03 | Polling and edits | BR-22 | NFR-02 | AC-22, AC-57 | D02, D06 |
| AR-04 | Context and cards | BR-19 | FR-15 | AC-42, AC-58 | D04, D06 |
| AR-05 | Background jobs | BR-19, BR-25 | FR-11, FR-15 | AC-59, AC-60, AC-61 | D06, D08 |
| AR-06 | Private and shared plans | BR-07, BR-19, BR-22, BR-25 | FR-15, NFR-01, NFR-03 | AC-62, AC-63, AC-64 | D01, D08 |
| AR-07 | Outages | BR-02, BR-14, BR-15, BR-17, BR-19, BR-21, BR-25 | FR-01, FR-06, FR-09, FR-14, FR-15 | AC-53, AC-65, AC-66, AC-67, AC-68 | D03, D05, D06 |
| AR-08 | Time and expiry | BR-05, BR-09, BR-21, BR-24 | FR-03, FR-09 | AC-69, AC-70, AC-71 | D09 |
| AR-09 | Concurrent changes | BR-17, BR-18, BR-19, BR-22, BR-23 | NFR-02, FR-12, FR-15 | AC-22, AC-23, AC-72, AC-73, AC-74, AC-75 | D06, D07, D08 |

## 2. PlantUML catalogue

| View | Editable source | Preview |
| --- | --- | --- |
| D01 System context | [01-context.puml](diagrams/01-context.puml) | [SVG](diagrams/01-context.svg) |
| D02 Application containers | [02-containers.puml](diagrams/02-containers.puml) | [SVG](diagrams/02-containers.svg) |
| D03 Backend layers | [03-layers.puml](diagrams/03-layers.puml) | [SVG](diagrams/03-layers.svg) |
| D04 Module dependencies | [04-modules.puml](diagrams/04-modules.puml) | [SVG](diagrams/04-modules.svg) |
| D05 Deployment topology | [05-deployment.puml](diagrams/05-deployment.puml) | [SVG](diagrams/05-deployment.svg) |
| D06 Plan, preview and commit | [06-planning.puml](diagrams/06-planning.puml) | [SVG](diagrams/06-planning.svg) |
| D07 Review under concurrent changes | [07-publication.puml](diagrams/07-publication.puml) | [SVG](diagrams/07-publication.svg) |
| D08 Job and candidate lifecycles | [08-planning-states.puml](diagrams/08-planning-states.puml) | [SVG](diagrams/08-planning-states.svg) |
| D09 Trip lifecycle | [09-trip-states.puml](diagrams/09-trip-states.puml) | [SVG](diagrams/09-trip-states.svg) |

Edit both .puml files for a view. SVG files are generated previews. From the repository root, set PLANTUML_JAR to a local PlantUML JAR. Rendering here used 1.2025.4, Java 17 and Microsoft YaHei.

~~~powershell
java -jar $env:PLANTUML_JAR -charset UTF-8 -failfast2 -nometadata -tsvg "docs/design/diagrams/*.puml"
python docs/design/check.py
python docs/requirements/check.py
python tools/check_bilingual.py
~~~

## 3. Review scope

The [design checks](check-results.txt) verify references, model pairs and structure. The [requirements checks](../requirements/check-results.txt) cover the rule matrix and example calculations. Test the actual tasks, transaction races, desktop views and integrations after implementation. The [2.11 review](design-review.md) covers the approved details and additions to v1.2.
