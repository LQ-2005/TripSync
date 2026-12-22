# 2.9 · Repository layout and development conventions

**English** · [简体中文](development.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

## 1. Proposed tree

The current repository holds documentation, design artefacts, evidence and checks. The following is the target layout for implementation. Do not assume application builds already exist.

~~~text
TripSync/
  AGENTS.md
  AI4SE/                  log, summaries, commits/
  docs/
    requirements/
    design/               diagrams/, schema.sql, openapi.json, prototype.html
  backend/
    pom.xml
    mvnw, mvnw.cmd, .mvn/
    src/main/java/edu/cst3492/tripsync/
      account/ trip/ membership/ availability/ proposal/ voting/
      itinerary/ planning/ review/ collaboration/ geography/ admin/
      shared/             errors, clock, request context
    src/main/resources/   META-INF/, db/migration/
    src/main/liberty/config/server.xml
    src/test/java/edu/cst3492/tripsync/
  frontend/
    package.json, package-lock.json, vite.config.ts
    src/
      app/                router, layouts, startup
      features/           routes, components, stores, api
      shared/             forms, errors, http, dates
    tests/                unit/, e2e/
  deploy/                 compose.yaml, nginx/, env.example
  tools/                  check_bilingual.py
  .github/workflows/      checks.yml, delivery.yml
~~~

## 2. Implementation rules

- Under each Java feature use api, application, domain and persistence packages as needed. Keep domain calculations independent of HTTP, SQL, wall-clock globals and live providers. Inject Clock and provider interfaces. Cross-module calls go through application contracts. Scope shared utilities to genuine reuse.
- Java classes use PascalCase, methods camelCase and constants UPPER_SNAKE_CASE. Use Resource, Service and Repository suffixes. Use snake_case for SQL, camelCase JSON, PascalCase Vue components and useXxx composables. Keep enums consistent across contract, Java and TypeScript. Use UTF-8 and LF.
- Keep route guards for navigation and enforce access again in Java. One HTTP client sends session credentials, CSRF, revisions and request keys. Keep form state separate from polled data. Show errors at the affected field and keep unsaved input. Use no production secrets or private trip data in tests, screenshots, prompts or logs.
- Map instants and local endpoint values explicitly. Add migrations as V001__identity.sql, V002__trips.sql and subsequent unique versions. Never modify a migration already applied to shared data. Generate the OpenAPI export from the application and compare with the approved contract before changing public fields.

## 3. Change and review flow

1. Identify the requirement, business rule and acceptance case. Use a short-lived branch such as codex/m07-conflict-check for Codex changes. Keep commits focused, for example `feat(itinerary): reject overlapping visits`. Link the design change if the contract moves.
2. Add positive and denial paths. Prefer JUnit and Mockito for rules, MySQL Testcontainers for transactions, Vitest for state and Playwright for journeys. Use fixed clocks and synthetic provider inputs. Keep actual runs separate from draft checks. Document any skipped cases.
3. Review changes to data ownership, error codes, stale versions, timing, accessibility and rollback. Record material AI exchanges, team decisions, test evidence and the work commit using the [AI4SE guide](../../AI4SE/README.md). Keep English and Chinese docs paired. Preserve PUML as the editable source and regenerate matching SVG previews.

## 4. Local checks

~~~powershell
python tools/check_bilingual.py
python docs/requirements/check.py
python docs/design/check.py
python docs/design/check_detail.py
git diff --check
~~~

Once the build exists, run the Maven wrapper verify goal from backend and npm ci, type checking, tests and the production build from frontend. Deployment is a separate authorised step. Claim full CI/CD only after deployment and a successful smoke test.
