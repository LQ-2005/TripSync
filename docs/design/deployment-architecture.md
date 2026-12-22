# TripSync | Deployment architecture

**English** · [简体中文](deployment-architecture.zh-CN.md)

[Architecture](system-architecture.md) · [Stack](technology-stack.md) · [Demonstration criteria](engineering-highlights.md)

![D05 Deployment topology](diagrams/05-deployment.svg)

[PlantUML source](diagrams/05-deployment.puml)

## 1. Planned release topology

One Compose project runs one backend instance. Build Vue with Node.js and the Java WAR with Maven. Nginx serves the compiled assets, supports direct navigation to both layouts and forwards /api to Open Liberty. Serve the interactive API contract only in authorised demonstration and development environments. Bind the database and uploaded files to private storage. No separate queue, Redis or model server is required.

| Order | Component | Ready when | Failure behaviour |
| --- | --- | --- | --- |
| 1 | MySQL | Accepts connections on the internal network | Wait, preserve the data volume |
| 2 | Flyway | Versioned migrations succeed | Stop startup and report the failing migration |
| 3 | Open Liberty | Application and data source respond | Reject traffic until ready. Reconcile interrupted work |
| 4 | Nginx | Client loads and a proxied request succeeds | Check paths, upstream health and session forwarding |

## 2. Recovery and environment boundaries

Use Mailpit with synthetic accounts in local demonstrations and a configured SMTP relay for live mail. Keep provider keys and credentials out of source, logs and images. Use a restricted browser map key. Inject backend secrets at runtime. Bound remote calls with timeouts, limited safe retries, rate limits and a circuit breaker. Avoid automatically repeating a chargeable request with an unknown outcome.

A managed executor processes persisted jobs after reservation commits. On restart reconcile unfinished work and release abandoned reservations. Mark work FAILED if it cannot safely resume. Keep retry inputs and prevent a cancelled task from storing a late result. Reconcile trip dates on startup, periodically and on requests. Background tasks use stored identities and current permissions, independent of a browser session.

## 3. Deployment checks to perform

Run AC-24 with the same volumes after container recreation. Test an interrupted task, a failed migration, a model outage, a missing route and failed mail delivery. Capture redacted evidence. For EH-05 record the commit, image digests, test deployment and smoke test. The architecture review covers documents and diagrams only. No running environment or delivery pipeline is claimed.
