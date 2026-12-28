# 2.5 · REST API contract

**English** · [简体中文](api.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

[OpenAPI 3.0.3 JSON](openapi.json) describes 85 operations, 69 schemas and the session cookie for /api/v1. The 2026-12-28 [delivery check](../delivery/README.md) reconciled paths and HTTP methods with the MicroProfile export. All paths below are relative to this base. Expand @ to /trips/{trip}.

## 1. Calling rules

Start with GET /session to obtain the CSRF token, even before sign-in. Send the current X-CSRF-Token on every mutation, including public POST requests. After sign-in use the renewed session and token. The server determines identity. JSON omits unknown optional fields. Timestamps include offsets. A Point carries local YYYY-MM-DDTHH:mm, an IANA zone and an offset when ambiguous. Files use binary bodies. All other bodies are JSON.

| Code | Meaning |
| --- | --- |
| P / U / A | Public, signed-in user, platform administrator |
| M / O / E / S | Member, organiser, author or organiser, self within trip. Always enforce state and resource access. |
| V | If-Match with quoted revision from the matching resource. For dates use the preview or match revision. Member removal uses the roster revision. |
| K | Idempotency-Key bound to actor, operation, resource and request fingerprint. Replay the prior result only after authorisation. A different payload on the same key conflicts. |
| X / Q / F / D | Query parameters confirm=true, required q, optional q, required day respectively |

## 2. Conflicts and examples

Successful reads and updates use 200. Selected creations use 201, queued planning returns 202 with a Job and empty success uses 204. A 400 response indicates malformed input, 401 a missing session, 403 denied action, 404 inaccessible or missing resource, 409 a business conflict, 412 a stale If-Match, 422 invalid semantics, 429 throttling and 503 a dependency outage. The Error schema includes code, safe message and optional current revision, field and warning IDs. No denial returns another member’s data.

**Example A · POST /trips/7/jobs → 202.** A member requests an adjustment to one day. A competing job returns 409 JOB_ACTIVE. Poll the returned ID and inspect the resulting candidate.

~~~json
{"mode":"LOCAL","source":"AGENT","instruction":"Keep lunch and reduce walking","day":"2027-06-04","preserve":[42],"allowNew":false}
~~~
~~~json
{"id":81,"state":"PENDING","step":"QUEUED"}
~~~

**Example B · POST /trips/7/candidates/33/apply.** Confirm only after preview. Compare the stored dependency set for a local plan. The supplied planVersion alone must never invalidate an unrelated local change or authorise a stale write. On 409 OUTDATED regenerate. For new risks return 409 ACK_REQUIRED with current warning IDs and require a new acknowledgement. An empty acknowledge array confirms no warnings.

~~~json
{"confirm":true,"planVersion":5,"acknowledge":["TRANSFER-42"]}
~~~
~~~json
{"code":"OUTDATED","message":"A selected activity changed","current":6}
~~~

**Example C · POST /trips/7/publish.** Check planVersion, reviewVersion, pending concerns and acknowledged warning IDs in one transaction. A changed count alone refreshes the count. New concerns require acknowledgement. A stale schedule requires another review. No member can publish on behalf of the organiser.

~~~json
{"planVersion":6,"reviewVersion":12,"acknowledge":["LOW_TURNOUT-9"],"confirm":true}
~~~

**Approved response rules.** editTrip reports 409 CITY_IN_USE with blocking references available to the organiser. Invalid or ambiguous local times return 422 with the affected field. metrics counts distinct eligible trips. issueCode enforces the 60-second interval, 10-minute lifetime and 5-failure limit. clearThread cancels active planning. revoke closes only the original link. An exhausted generation budget returns a FAILED job with recovery choices.

## 3. Operation catalogue

| Module | Method and path | Operation | Rules | Input | Result |
| --- | --- | --- | --- | --- | --- |
| M01 | `GET /session` | bootstrap | P | - | Session |
| M01 | `POST /codes` | issueCode | P | Code | 204 |
| M01 | `POST /accounts` | register | P | Signup | Account |
| M01 | `POST /resets` | resetPassword | P | Reset | 204 |
| M01 | `POST /session` | signIn | P | Login | Session |
| M01 | `DELETE /session` | signOut | U | - | 204 |
| M01 | `GET /me` | getProfile | U | - | Account |
| M01 | `PUT /me` | updateProfile | U | Profile | Account |
| M01 | `PUT /me/password` | changePassword | U | Password | 204 |
| M01 | `POST /media` | upload | U | File | Id |
| M01 | `GET /media/{asset}` | getImage | U | - | File |
| M02 | `GET /trips` | listTrips | U | - | Trip[] |
| M02 | `POST /trips` | createTrip | U K | CreateTrip | Trip |
| M02 | `GET @` | trip | M | - | Trip |
| M02 | `PATCH @` | editTrip | O V | EditTrip | Trip |
| M02 | `DELETE @` | deleteTrip | O VX | - | 204 |
| M02 | `GET @/versions` | pollVersions | M | - | Revisions |
| M02 | `POST @/dates/preview` | previewShift | O | Range | Impact |
| M02 | `PUT @/dates` | shiftDates | O VK | DateDecision | Trip |
| M02 | `POST @/cancel` | cancelTrip | O VK | Confirm | Trip |
| M03 | `POST @/invitation` | rotateInvite | O K | - | Invite |
| M03 | `GET @/invite-suggestions` | suggestAccounts | O | - | AccountSuggestion[] |
| M03 | `POST @/invitations/direct` | inviteDirect | O K | DirectInvite | Member |
| M03 | `POST /invitations/resolve` | resolveInvite | U | Resolve | Invitation |
| M03 | `POST /invitations/join` | join | U K | Join | Trip |
| M03 | `GET @/members` | roster | M | - | Member[] |
| M03 | `DELETE @/members/me` | leave | M | - | 204 |
| M03 | `DELETE @/members/{member}` | removeMember | O V | - | 204 |
| M03 | `GET @/restrictions` | blockedMembers | O | - | Member[] |
| M03 | `DELETE @/restrictions/{member}` | unblock | O | - | 204 |
| M03 | `POST @/transfer` | transfer | O VK | Transfer | Trip |
| M04 | `PUT @/availability/me` | submitDates | M | Reply | Matches |
| M04 | `GET @/availability/me` | ownDates | M | - | Reply |
| M04 | `GET @/matches` | matchDates | M | - | Matches |
| M04 | `POST @/selection` | chooseDates | O VK | DateDecision | Trip |
| M05 | `GET @/proposals` | proposals | M | - | Proposal[] |
| M05 | `POST @/proposals` | createProposal | M K | ProposalInput | Proposal |
| M05 | `GET @/proposals/{proposal}` | proposal | M | - | Proposal |
| M05 | `PUT @/proposals/{proposal}` | editProposal | E V | ProposalInput | Proposal |
| M05 | `DELETE @/proposals/{proposal}` | deleteProposal | E VX | - | 204 |
| M06 | `GET @/proposals/{proposal}/votes` | votes | M | - | Votes |
| M06 | `PUT @/proposals/{proposal}/votes/me` | vote | M | Vote | Votes |
| M06 | `DELETE @/proposals/{proposal}/votes/me` | withdraw | M | - | Votes |
| M07 | `GET @/itinerary` | schedule | M | - | Itinerary |
| M07 | `POST @/items` | addItem | M K | Slot | Item |
| M07 | `PUT @/items/{item}` | editItem | M V | Slot | Item |
| M07 | `DELETE @/items/{item}` | removeItem | M V | - | 204 |
| M07 | `POST @/validation` | validateSlot | M | Slot | Check |
| M07 | `GET @/history` | history | M | - | History[] |
| M08 | `GET @/thread` | thread | S | - | Message[] |
| M08 | `DELETE @/thread` | clearThread | S | - | 204 |
| M08 | `POST @/thread` | ask | S | Chat | Message |
| M08 | `POST @/jobs` | generate | S K | Plan | Job |
| M08 | `GET @/jobs` | jobs | S | - | Job[] |
| M08 | `GET @/jobs/{job}` | job | S | - | Job |
| M08 | `DELETE @/jobs/{job}` | cancelJob | S | - | Job |
| M08 | `GET @/candidates` | candidates | S | - | Candidate[] |
| M08 | `GET @/candidates/{candidate}` | preview | S | - | Candidate |
| M08 | `DELETE @/candidates/{candidate}` | discard | S | - | 204 |
| M08 | `POST @/candidates/{candidate}/share` | share | S K | - | Snapshot |
| M08 | `POST @/candidates/{candidate}/apply` | apply | S K | Apply | Itinerary |
| M08 | `GET @/shares` | shares | M | - | Snapshot[] |
| M08 | `GET @/shares/{share}` | snapshot | M | - | Snapshot |
| M08 | `DELETE @/shares/{share}` | revoke | S | - | 204 |
| M08 | `POST @/shares/{share}/copy` | copy | M K | - | Candidate |
| M08 | `POST @/shares/{share}/apply` | applyShared | M K | Apply | Itinerary |
| M09 | `GET @/review` | review | M | - | Review |
| M09 | `PUT @/feedback/me` | feedback | M | Feedback | Review |
| M09 | `POST @/publish` | publish | O K | Publish | Trip |
| M09 | `POST @/reopen` | reopen | O VK | Confirm | Trip |
| M10 | `GET @/proposals/{proposal}/comments` | comments | M | - | Comment[] |
| M10 | `POST @/proposals/{proposal}/comments` | comment | M K | Text | Comment |
| M10 | `DELETE @/proposals/{proposal}/comments/{comment}` | removeComment | E | - | 204 |
| M10 | `GET /notifications` | inbox | U | - | Inbox |
| M10 | `PUT /notifications/read` | readAll | U | - | 204 |
| M10 | `PUT /notifications/{notice}/read` | readNotice | U | - | 204 |
| M11 | `GET @/places` | searchPlaces | M Q | - | Place[] |
| M11 | `POST @/routes` | estimate | M | Route | Estimate |
| M11 | `GET @/map` | dailyMap | M D | - | MapStop[] |
| M12 | `GET /admin/metrics` | metrics | A | - | Metrics |
| M12 | `GET /admin/users` | users | A F | - | AdminUser[] |
| M12 | `GET /admin/trips` | adminTrips | A F | - | AdminTrip[] |
| M12 | `PUT /admin/users/{user}/restriction` | restrictAccount | A | Restriction | AdminUser |
| M12 | `PUT /admin/trips/{trip}/restriction` | suspendTrip | A | Restriction | AdminTrip |
| M12 | `GET /admin/logs` | audit | A | - | Audit[] |
