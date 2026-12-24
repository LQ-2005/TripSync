# TripSync | Technology choices

**English** · [简体中文](technology-stack.zh-CN.md)

**Stage 2 · Design and planning · 2026-12-22**

The team approved four core engineering highlights and one stretch goal. It delegated the supporting technology choices to Codex. This design covers the first release. The application, service integrations and deployment still need to be built and tested.

[Requirements](../requirements/SRS.md) · [Business rules](../requirements/business-rules.md) · [Engineering highlights](engineering-highlights.md) · [AI4SE decisions](../../AI4SE/log.md)

## 1. How a change reaches the itinerary

A member opens the Vue client and asks for a quieter second day. Nginx forwards the request to the Jakarta EE application. Java reads the permitted trip data from MySQL and prepares a candidate through the planning agent. The client shows the differences. Only after the member confirms does Java recheck the latest schedule and save the change. Publication remains a separate organiser action.

| Layer | Responsibility | Boundary |
| --- | --- | --- |
| Browser | Vue renders the calendar, map, votes, preview and review screens. | No database access or server credentials. |
| Server | Nginx serves static files and forwards /api to one Open Liberty application. | Java owns identity, business rules and all shared writes. |
| Storage | MySQL holds business data and history. A private volume holds uploaded images. | Only authorised application operations expose private resources. |

## 2. Decisions and trade-offs

### TS-01 · Java platform

Use a maintained JDK 17 build and Maven Wrapper 3.9.x to package one WAR. Run it on Open Liberty with [Jakarta EE 10](https://openliberty.io/docs/latest/reference/feature/jakartaee-10.0.html) and selected [MicroProfile 6.1](https://openliberty.io/docs/latest/reference/feature/microProfile-6.1.html) features for configuration, REST clients and OpenAPI. Use Jakarta REST, CDI, Validation, Persistence, Transactions, Security, Servlet and Mail.

The assignment explicitly names Jakarta EE. This choice lets the team demonstrate that platform directly. Spring Boot was considered for its tooling. Adding a second application framework would duplicate configuration and make ownership of transactions harder to explain.

### TS-02 · Modular monolith

Separate the client build from one deployable Java backend. Organise Java by account, trip membership, availability, proposals and votes, itinerary and publication, planning, notifications and administration. Each module exposes application services. Keep REST resources thin and put rules such as date ranking and conflict detection in independently testable Java classes.

Removing a member can revoke access, withdraw votes and update participation in one transaction. Microservices would split this operation across services. Defer distributed messaging, Redis and WebSocket infrastructure for the first release.

### TS-03 · Web client

Use Node.js 24 and npm for builds, Vue 3, TypeScript, Vite, Vue Router, Pinia and Axios for the client. Use Element Plus for forms and dialogs, FullCalendar standard views for the schedule, and Apache ECharts for vote comparisons and administrative charts. Use separate traveller and admin layouts in one desktop application. Pair the calendar with a list. Keep unsaved edits separate from the latest server response so a rejected edit can be compared and retried.

### TS-04 · Database, migrations and concurrent writes

Use MySQL 8.4 LTS with InnoDB, Connector/J, a Liberty-managed data source, Jakarta Persistence (JPA) and JTA. Membership and votes need relational constraints. Enforce uniqueness for each trip–member pair and proposal–voter pair. Run versioned SQL migrations with [Flyway and its MySQL module](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql) before application startup. Disable schema recreation by JPA.

Use item versions for edits. Two new overlapping items have no common item version. For schedule writes, first lock the trip row in a short transaction, then read the current schedule and check conflicts. Compare the aggregate version for full plans, date changes and publication. For local plans check affected items, neighbouring times and relevant inputs. Keep external calls outside the transaction. Save accepted changes, history and notifications atomically.

### TS-05 · Identity and permissions

Choose Jakarta Security and server-side HTTP sessions over the suggested JWT for the single same-origin browser client. Logout invalidates the session immediately. Rotate the session ID on login. Use Secure, HttpOnly and SameSite cookies over HTTPS and check a CSRF token on state-changing requests. Store salted password hashes with a maintained Argon2id library.

Check account status, trip restrictions, current membership, role, resource ownership and lifecycle on every protected operation. Administrator privileges alone never grant access to private itineraries. Follow OWASP guidance on [sessions](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html) and [CSRF](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html).

### TS-06 · Planning agent

Use [LangChain4j](https://docs.langchain4j.dev/get-started/) with its [OpenAI integration](https://docs.langchain4j.dev/integrations/language-models/open-ai/) and [GPT-5 mini](https://developers.openai.com/api/docs/models/gpt-5-mini) as the first integration target. Configure the model outside the code. Use a Java adapter so tests can supply deterministic responses without a paid call. Validate tool calls and structured output on the selected model before relying on them.

1. Java computes availability, vote scores and schedule constraints. Send only the permitted planning inputs, using activity identifiers and aggregate preferences. Keep names, emails, credentials and raw provider responses out of model requests.
2. Limit tools to authorised reads. Scope each conversation to its member and trip. Validate the proposed entries, scope and references. Resolve suggested places through the place provider and label missing facts. Show additions, moves, removals and retained items.
3. Require explicit confirmation. Regenerate after a critical dependency changes. A preference change alone prompts a review. Create accepted new proposals with zero votes in the same transaction as the schedule. A failed, discarded or stale preview leaves shared data intact. The agent cannot publish.

### TS-07 · Places, maps and routes

For the China-only demonstration use AMap (高德开放平台) Web Service APIs: POI Search 2.0 (`/v5/place/text`) for place lookup and driving directions (`/v3/direction/driving`) for route minutes, behind a backend adapter. The server key stays on the backend and is supplied by an environment variable. The map lens loads the AMap JS API 2.0 basemap and draws numbered stops and connecting lines when a browser key is configured, and falls back to the relative schematic when it is missing or fails to load; the browser JS API key and security code are injected at build time through `VITE_AMAP_JS_KEY` / `VITE_AMAP_JS_SECURITY`, separate from the backend Web Service key. Check network access, quotas, attribution and permitted data reuse before the live demonstration. Use synthetic data for repeatable tests.

Store user-entered content and provider place IDs separately. Coordinates returned by place search use GCJ-02 and are recorded separately from manual entries. Fetch provider details when needed and respect the AMap [terms of service](https://lbs.amap.com/home/terms) and quota limits. Keep manual entry and the ordered list available during outages. Unknown hours stay unknown. If a route between distinct places is unavailable, show labelled distance and city tiers when possible, and request manual review for unknown routes.

### TS-08 · Email and notifications

Use Jakarta Mail over SMTP, Mailpit for local capture and a configurable SMTP relay for real delivery. Use Jakarta Concurrency for managed mail tasks. Bind single-use codes to address and purpose, enforce expiry and rate limits, and offer a retry on failure. Never activate an account on a delivery error. Store in-app notifications in MySQL and refresh by polling. Recheck access on opening a link.

### TS-09 · Images

Store user avatars and trip or proposal covers on a private Docker volume, with generated file IDs and ownership metadata in MySQL. Limit size, decode and validate image content, and serve it through permission checks. Hide storage behind a Java interface so object storage can replace the volume if more instances are needed.

### TS-10 · API contract

Use versioned REST/JSON under /api/v1. Document operations, authentication, roles, parameters, examples and error bodies using [MicroProfile OpenAPI 3.1](https://openliberty.io/docs/latest/reference/feature/mpOpenAPI-3.1.html). Use Liberty’s /openapi and interactive /openapi/ui in development and demonstrations. Document how to obtain a session and CSRF token. Distinguish permission denial, stale versions and validation errors in the contract.

### TS-11 · Verification

Use JUnit 5 and Mockito for Java logic and provider failures, Testcontainers with MySQL for transactions and concurrent writers, JaCoCo for Java coverage, Vitest for client logic and Playwright for browser journeys. Trace results to the [75 required scenarios](../requirements/acceptance.md). Keep manual checks for visual quality and real providers. PDF export remains conditional.

### TS-12 · Build and deployment

Use Dockerfiles for Nginx with the compiled client and Open Liberty with the WAR. [Docker Compose](https://docs.docker.com/compose/how-tos/startup-order/) starts MySQL, runs migrations after database readiness and starts the application after migration success. Persist MySQL and uploads in separate volumes. Keep credentials outside Git and images. Pin exact tool, dependency and image versions in the first reproducible build.

GitHub Actions is the delivery target. Run checks on pull requests. For approved releases, publish versioned images to GitHub Container Registry, deploy the same images to an isolated test environment and record a smoke test. Registry and environment access remain unverified.

### TS-13 · Engineering highlights

Adopt EH-01 through EH-04 as core and EH-05 as the stretch goal. The [demonstration and evidence plan](engineering-highlights.md) defines what counts as completed. Using JTA for local transactions does not add a separate transaction coordination claim.

## 3. Which choices support each requirement

The [review index](../requirements/review.md) connects these requirements to business rules and acceptance cases. Shared runtime and delivery choices apply across features.

| Capability | Requirements | Key decisions |
| --- | --- | --- |
| Account and profile | FR-01, FR-02 | TS-05, TS-08, TS-09 |
| Trips, invitations and roles | FR-03, FR-04, NFR-01 | TS-02, TS-04, TS-05 |
| Availability, proposals and voting | FR-05, FR-06, FR-07 | TS-02, TS-03, TS-04, TS-06, TS-07 |
| Schedule, validation and publication | FR-08, FR-09, FR-12, NFR-02 | TS-04, TS-05, TS-07, TS-10, TS-11 |
| Comments and notifications | FR-10, FR-11 | TS-02, TS-05, TS-08 |
| Administration | FR-13 | TS-03, TS-05 |
| Daily map and planning agent | FR-14, FR-15 | TS-03, TS-06, TS-07 |
| Persistence and proposed usability and response targets | NFR-03, NFR-04, NFR-05 | TS-03, TS-04, TS-09, TS-11, TS-12 |

## 4. What still needs a decision or a trial

- **Technical trial.** Start Liberty with the selected features, migrate a clean MySQL database, authenticate a user and exercise a documented write. Then verify one real model request, one place and route lookup and one email using authorised test accounts. Check reachability and cost in the presentation environment before committing to live delivery.
- **Detailed design.** The [architecture decisions](architecture-decisions.md) define clocks, fallback estimates, job ownership and concurrent changes. The [review index](../requirements/review.md) records the approved refinements and remaining runtime checks.
