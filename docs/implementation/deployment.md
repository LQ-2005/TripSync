# TripSync | Local deployment and reproduction guide

[简体中文](deployment.zh-CN.md) · **English**

This guide explains how to reproduce the complete TripSync stack on a local machine: MySQL, Mailpit, the Open Liberty backend and the Nginx frontend. It contains no real account, password or key; all sensitive settings live only in a local `.env` that is never committed.

## 1. Requirements

| Component | Version | Purpose |
|---|---|---|
| Docker Desktop or Docker Engine + Compose | Compose v2+ | Runs the database, mail, backend and gateway containers |
| Node.js | 20 or newer | Builds the Vue 3 client |
| JDK and Maven | JDK 17, Maven 3.9 or newer | Needed only to run the backend directly or run unit tests locally |
| Git | Any recent version | Clones the repository |

The backend image is built inside its container with Maven through `backend/Dockerfile`, so a container-only run needs neither JDK nor Maven on the host.

## 2. Get the code

```bash
git clone https://github.com/LQ-2005/TripSync.git
cd TripSync
```

## 3. Configure environment variables

Copy the examples and fill in local values:

```bash
cp deploy/.env.example deploy/.env
cp frontend/.env.example frontend/.env
```

`deploy/.env` configures the database and backend. At minimum check these variables:

| Variable | Meaning |
|---|---|
| `TRIPSYNC_DB_NAME`, `TRIPSYNC_DB_USER`, `TRIPSYNC_DB_PASSWORD`, `TRIPSYNC_DB_ROOT_PASSWORD` | Database name and credentials for the bundled MySQL; replace the example `change-me` values with local ones |
| `TRIPSYNC_PUBLIC_URL` | Address the browser uses for the frontend, used to build invitation links; default `http://localhost:8080`, change it when overriding local ports |
| `TRIPSYNC_MAIL_*` | Point at bundled Mailpit by default (host `mail`, port `1025`, no auth). For real delivery switch to an SMTP relay and never commit its authorisation code |
| `TRIPSYNC_LLM_BASE_URL`, `TRIPSYNC_LLM_API_KEY`, `TRIPSYNC_LLM_MODEL` | Optional OpenAI-compatible model endpoint. Without a model, users can schedule manually or request the Java planner via the API |
| `TRIPSYNC_AMAP_KEY` | Optional AMap Web Service key for place search and driving minutes; when empty place search answers 503 and route estimates fall back to A4 rules |

`frontend/.env` injects browser map settings at build time:

| Variable | Meaning |
|---|---|
| `VITE_AMAP_JS_KEY` | Optional AMap JS API 2.0 key; when empty or failing to load the map lens falls back to the relative schematic |
| `VITE_AMAP_JS_SECURITY` | Security code paired with the browser key |

`.env` is excluded by `.gitignore`; do not commit it, screenshot it or copy real values into documents.

## 4. Build and start

Build the client output first, because Nginx mounts `frontend/dist` directly:

```bash
cd frontend
npm ci
npm run build
cd ../deploy
docker compose -f compose.yaml up -d --build
```

The backend waits for MySQL and the one-time `media-init` service. This service sets ownership and permissions on the media volume root for Open Liberty without modifying existing files. Flyway runs during application startup. Nginx starts after the backend. Check status and logs with the following commands.

```bash
docker compose -f compose.yaml ps
docker compose -f compose.yaml logs -f backend
```

Default addresses:

| Service | Address |
|---|---|
| Frontend | `http://localhost:8080` |
| Backend API | `http://localhost:9080/api/v1` |
| Mailpit inbox | `http://localhost:8025` |
| MySQL | `db:3306` inside the container network |

If local ports are taken, use the local override:

```bash
docker compose -f compose.yaml -f compose.local.yaml up -d --build
```

The frontend is then `http://localhost:8081` and the backend `http://localhost:9081`; set `TRIPSYNC_PUBLIC_URL` in `deploy/.env` to `http://localhost:8081` and restart the backend.

The local override uses `!override` to replace port mappings. Run `docker compose -f compose.yaml -f compose.local.yaml config --quiet` first. If the installed Compose does not support this tag, use the base file on free ports or update Compose.

### Alternative build and smoke check

If Maven dependencies are cached on the host, use the same client build and package the backend on the host. From the repository root, with JDK 17 and Maven 3.9 available, run the following. This path uses the local WAR and JDBC driver plus the usual Open Liberty runtime image.

```bash
cd backend
mvn package
cd ../deploy
docker compose -f compose.yaml -f compose.prebuilt.yaml up -d --build
```

For an isolated installation using bundled Mailpit, leave the model and AMap settings empty. Wait for the backend to be ready. From the repository root run `python tools/smoke_delivery.py` (Python 3.10+). Pass `--web-port 8081` for the local override. The script creates two test accounts and a published trip on each run. Use disposable data. It checks the Java planner via an explicit API request. [Delivery evidence](../delivery/README.md)

## 5. First use and checks

1. Open the frontend and register with any email address; verification and password reset emails appear in Mailpit at `http://localhost:8025`.
2. After signing in you can create a trip, share an invitation link or search accounts for direct invitation, submit dates, create proposals, vote, schedule items and publish as organiser. The system ships no preset accounts.
3. Check health and migrations: `docker compose -f compose.yaml logs backend` should show Flyway success and Open Liberty startup.
4. With optional keys empty, verify that manual entry still works when place lookup is unavailable. Check for the model warning and request the Java planner explicitly via the API.

## 6. Update and reset

- After backend source changes run `mvn clean package` before restarting; in containers run `docker compose -f compose.yaml up -d --build backend`.
- After frontend source or `frontend/.env` changes run `npm run build` again; Nginx serves the new `dist` directly.
- Reset data with `docker compose -f compose.yaml down -v`, which removes the database and media volumes so the next start migrates from scratch; use `down` or `stop` to only stop containers.

## 7. Troubleshooting

- Cover upload returns 413: make sure the repository `deploy/nginx.conf` is used (`client_max_body_size` is set to 8m).
- Blank map or schematic only: check that the browser key and security code are paired and rebuild after editing `frontend/.env`.
- API returns 401 after sign in: sessions use a server-side cookie, so a backend restart requires signing in again.
- Port conflict: use the `compose.local.yaml` override or change `deploy/.env` and the port mappings.

- [Implementation note](first-release.md) · [Bilingual check](../../tools/check_bilingual.py)
