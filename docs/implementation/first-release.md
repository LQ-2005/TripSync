# TripSync | Complete feature build

**English** · [简体中文](first-release.zh-CN.md)

**Implementation note · 2026-12-24** · Completes every planned module M01 to M12 and the later usability and reliability fixes. The [business rules](../requirements/business-rules.md), the [schema](../design/schema.sql) and the [API contract](../design/openapi.json) remain the source of truth.

## 1. Scope

All modules M01 to M12 are implemented: the first usable release, the agent, map, comments, notices, media and administration modules, the AMap adapters, direct account invitation and the later usability refinements. Image upload, browser printing of the itinerary, the five minute lifecycle sweep, suggestion level schedule checks and the restricted member list are included. Only section 2.10 team allocation remains deferred by the team's decision.

| Module | Implemented |
| --- | --- |
| M01 | Session bootstrap, verification codes, registration, password reset, sign in, sign out, profile and avatar, password change |
| M02 | Trip list with cover thumbnails, creation with optional cover, detail with cover banner, edit, versions, date preview, date shift, cancellation, deletion |
| M03 | Invitation rotation, invitation resolve, join, account search and direct invitation, roster, leave, member removal, restrict and unblock, restriction list, ownership transfer |
| M04 | Availability replies, own replies, matches with shorter-window suggestion, organiser date selection with custom range |
| M05 | Proposal list with place search and cover image, creation with cover upload, detail, edit, deletion |
| M06 | Vote list, vote, withdrawal |
| M07 | Itinerary, add item, edit item, remove item, slot validation (blocking, risk, suggestion), change history, printing |
| M08 | Assistant conversation, background planning jobs, enriched candidate preview and confirmed apply, shared snapshots and copy, Java fallback planner |
| M09 | Review, member feedback, publication, reopening |
| M10 | Proposal comments with avatar bubbles and counter, in-app notices and inbox, unread count |
| M11 | AMap place search, route estimates, AMap basemap daily map and stop details, cover and avatar upload |
| M12 | Admin metrics, user and trip search, restriction and lifting with a reason, audit log |

## 2. Backend

A Jakarta EE 10 WAR runs on Open Liberty with JPA over MySQL 8.4. Flyway migrations V001 to V007 create the 25 tables of the designed schema: V006 adds the account foreign key to a media asset and V007 adds opening hours to a proposal; JPA never creates or alters tables. Identity uses server side HTTP sessions: after sign-in `ApiFilter` reads the account and administrator flags from the session attributes, every mutation carries the CSRF token from GET /session, and passwords use Argon2id hashes. The container security mechanism used earlier was removed so switching accounts never inherits the previous account.

Every write that touches the constraints of one trip runs in one short transaction that locks the trip row, revalidates against the latest committed state, bumps the separated revision counters and records history. Material changes also bump `reviewRev` so polling clients notice stale reviews and conflicts promptly. Optimistic concurrency uses If-Match with 412, and the operations marked K in the contract use Idempotency-Key receipts. Notices are written in the same transaction as the rule change, revision bump and audit record.

The documented algorithms are plain classes: A1 continuous date matching with an actionable shorter-window suggestion, A2 preference score, A3 three level schedule validation including opening-hours warnings, A4 fallback transfer estimate, A5 Java fallback planning and the Q2 resolution of local times. Draft entries without an item id receive stable position-based warning keys (`new1`, `new2` and so on) so distinct risks stay independent; older `new` IDs stored on existing candidates remain accepted. The planning module constrains free model output to a JSON change draft, decodes explicit nulls tolerantly, evaluates the draft with the same A3 rules and turns it into a candidate plan. Applying a candidate needs member confirmation, each risk is acknowledged, and the result carries an `application_receipt` against duplicates. Missing new-activity fields are derived from the change or the start place, and localised period words are mapped to the enum with a safe fallback. Model calls, place lookups and route estimates run outside the trip lock; only references and versions are re-checked inside. Before a candidate is stored, `JobRunner.locate` fills missing coordinates, address, opening hours, description and an AMap link through the place service and downloads the first AMap photo as a media asset for the cover. When the model is unavailable the conversation returns a fixed message and the Java fallback planner stays available.

Media files are checked by magic number for PNG, JPEG, GIF and WebP, capped at 5 MiB and stored under random keys in `tripsync.media.dir`; only the owner or an active member of a trip using the asset may read it. Besides access time reconciliation, a scheduled task runs the lifecycle sweep every five minutes. External integrations come from environment variables: without a model key the assistant degrades, and without an AMap Web Service key place search answers 503 while route estimates fall back to A4. The browser map uses the AMap JS API 2.0 key and its paired security code, injected at build time.

## 3. Frontend

After sign-in or sign-out, other tabs receive a change notification without account details. Each tab checks `GET /session` on notification, on return to the tab and when opening Profile. An identity change cancels pending requests, clears the previous account's views and shows a notice. The sidebar shows the current avatar or the first character of the display name.

**My trips → Join trip** opens the invitation code form even when the list is empty. A full link opens the same preview after sign-in. Changing the code clears the preview and both confirmations. Joining requires explicit confirmation and, for fixed dates, acceptance of the displayed dates.

A Vue 3 client with TypeScript, Vite, Vue Router, Pinia, vue-i18n, Element Plus (icons registered on demand), FullCalendar and ECharts is organised as a living trip document: one page per trip with four sections, open items and the assistant in the right panel, members, settings, history and full lists in drawers, and document, calendar, map and table lenses. The document shows a 190 px rounded cover banner with a gradient overlay when a cover is set, and the trip list shows a 92x58 cover thumbnail with a gradient initial placeholder when absent. The right panel can be dragged between 280 and 680 px and remembers its width. The client polls the version endpoint every four seconds while the tab is visible, refreshes immediately on window focus, and reloads the active view when a revision changes; the inbox unread count refreshes every 30 seconds.

The ideas section shows a 176 px cover image on proposal cards; the form previews the chosen image with upload, replace, remove and hint messages, and place selection auto-locates on save. Comments use avatar bubbles, a focus-ring textarea, a 0/255 counter and a primary send button. Each section header carries a single primary action: the create action toggles the inline form with an explicit close control, while editing an existing proposal or item opens a centred dialog with a veil and internal scrolling. Add and create buttons stay beside the form on other primary actions. Schedule and assistant warnings are localised by warning ID prefix instead of showing raw server messages. The calendar loads the zh-CN locale, starts on Monday, uses 30-minute slots, rounded event cards and a legend.

The assistant panel drops the manual Java source selector and global task or candidate numbers; it always requests the server agent path, labels plans per member, and localises progress and failure text. Candidate cards show description, link and thumbnail, background job progress, warning checkboxes keyed by position plus warning ID, plans shared by members, and the private conversation; an exhausted or failed job offers manual scheduling, Java planning and retry. The map lens uses the AMap JS API 2.0 basemap with numbered markers, a dashed route in visit order, stop details and auto-fit; without a key or coordinates it falls back to a relative schematic with a short notice, and the separate list view was removed because the schedule table lens already lists items. For direct invitations, the members drawer searches after a short pause. One character matches only a complete display name. Two or more characters match part of a display name or email. The search returns up to eight accounts with masked emails. The admin console offers overview, users, trips and audit log tabs, and restriction actions require a reason. Chinese and English keys stay in one-to-one correspondence; a missing key is a type error.

## 4. Deployment

`deploy/compose.yaml` starts MySQL, Mailpit, the backend image and Nginx in the documented order and mounts a dedicated volume for media files. `backend/Dockerfile` builds the WAR and places the MySQL driver in the server library. `deploy/nginx.conf` serves the compiled client, forwards `/api`, allows request bodies up to 8 MiB for image uploads (`client_max_body_size 8m`) and marks `index.html` as no-cache so a rebuilt client is picked up. Secrets and optional integrations come from the environment; `deploy/.env.example` lists the database, mail including SMTP relay settings, public URL and model and AMap integration variables. The browser AMap JS API key and security code are injected at build time from `frontend/.env` (`VITE_AMAP_JS_KEY` / `VITE_AMAP_JS_SECURITY`), shown in `frontend/.env.example`. The local verification stack ran the same artifacts as containers: MySQL and Mailpit on their ports, the backend on 9081, and Nginx on 8081 serving `frontend/dist` and proxying `/api` to a backend network alias named `backend`.

## 5. Deviations and open items

- Replaying an invitation rotation cannot return a one time secret, so it answers 409 INVITATION_ALREADY_ROTATED.
- Printing uses the browser print of the current document; no server side PDF is generated.
- The slot check accepts an optional `item` query parameter so that an edit is not compared with itself.
- The designed OpenAPI document is not served; MicroProfile OpenAPI serves the generated document of the application.
- The contract has no per-member availability endpoint, so the dates section shows only the own row and aggregate windows; members carry no account identifier, so votes and comments are matched by display name or member id.
- `PUT /me` does not accept If-Match, so the profile page has no conflict comparison.
- The assistant panel only requests the AGENT source; the manual Java planner choice was removed from the panel, while the Java planner remains available through the API and as the model failure fallback.
- Opening hours come from AMap regular weekday descriptions, so one-off public holidays remain unknown; the zone boundary preview is computed in the browser; saved coordinates use GCJ-02; routes between different cities use the A4 tiers with manual review when AMap cannot answer.
- The offline prototype in the design documents was not redrawn for the refinements after PLAN-009 and remains an earlier demonstration.
- No commit export exists under AI4SE/commits for this stage because the workspace has not been committed.

## 6. Verification status

From `frontend`, run `npm ci`, `npx playwright install chromium` and `npm run test:e2e` to check session changes across tabs and invitation flows with mocked API responses. To use an installed Edge browser, set `PLAYWRIGHT_CHANNEL=msedge` instead of installing Chromium.

45 unit tests pass, covering A1, A2, A3, A4, A5 and Q2, the AC-07, AC-13 and AC-66 fixtures, the Java fallback planner, candidate draft evaluation and tolerant codec decoding, the AMap response parser, and the distinct warning IDs for draft entries. The backend compiles and packages (`mvn package`), and the client passes `vue-tsc --noEmit` and `vite build`.

Runtime checks on the local MySQL 8.4, Open Liberty, Nginx and Mailpit containers confirmed Flyway V001 to V007 applied, sign in and account switching, trip creation with cover, invitation flow, direct invitation search and addition, availability matching with a shorter-window suggestion and confirmed partial selection, proposals with cover and opening hours, voting, scheduling and confirmation, publication and reopening, comments, notices and inbox, change history, the daily map, route estimates, assistant fallback, a Java planner job with confirmed apply, candidate apply from the assistant panel and a shared plan, share and copy, media upload and restricted read access, avatar and cover settings, admin 403 for a non-admin, real DeepSeek responses and real AMap place search, routing and browser basemap loading after the security code was configured.

A headless Edge browser run exercised sign-up with a Mailpit code, the trip wizard, invitation and joining, availability replies with a partial-window confirmation, proposal creation, voting, scheduling, both-member confirmation, publication, the calendar, map and table lenses, drawers, the command palette, inbox, profile and language switch, and the admin overview without page errors or server 5xx responses. Defects found during verification and fixed include the setup-order crash in the proposal and schedule sections, empty configuration injection, the missing transaction when marking notices read, explicit JSON nulls in drafts, missing new-activity defaults and a localised period word on apply, duplicate warning IDs linking checkboxes, the collapsed score chart, and silent 204 delete handling. The later UI-only refinements were verified by type check, production build and API probes, without another screenshot run.

Not verified yet: the concurrency cases AC-22 and AC-75 and an automated Testcontainers integration suite, real external SMTP delivery beyond Mailpit, browser flows for admin write actions and media upload, the periodic five-minute sweep observed in operation, performance and system acceptance testing, report chapters 4 and 5, and section 2.10 team allocation.
