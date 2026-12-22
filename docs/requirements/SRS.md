# TripSync | Software requirements specification

**English** · [简体中文](SRS.zh-CN.md)

**Version 1.2 · Stage 1** · A Jakarta EE multi-tier web application with a client interface, server-side services and persistent data. One group shares an itinerary. The AI assistant proposes options, members choose what to apply and the organiser controls publication.

The [business rules](business-rules.md) define the required behaviours. Use the [scope](scope.md) for exclusions, the [review matrix](review.md) for traceability and the [cases](acceptance.md) to derive tests.

## 1. Goals by feature

| ID | Feature | What I can do |
| --- | --- | --- |
| FR-01 | Accounts | Register and recover access by email code, then sign in and out. |
| FR-02 | Personal centre | Manage profile details and see my trip counts. |
| FR-03 | Trips | Create a fixed or flexible multi-city trip and adjust it as plans change. |
| FR-04 | Membership | Invite friends, control access, transfer ownership and manage departures. |
| FR-05 | Date matching | Compare consecutive windows even while some replies are pending. |
| FR-06 | Proposals | Suggest activities manually or with assistance and protect existing votes. |
| FR-07 | Voting | See named preferences and change or withdraw my own vote. |
| FR-08 | Shared itinerary | Edit repeat visits safely and adjust future plans during travel. |
| FR-09 | Schedule checks | Resolve conflicts and assess transfers and opening hours. |
| FR-10 | Proposal comments | Discuss an activity with the group in a short text thread. |
| FR-11 | In-app notifications | Review important changes and open the relevant trip. |
| FR-12 | Review and release | Give feedback, check the latest plan, publish and reopen before travel. |
| FR-13 | Administration | Manage users and trips, see trends and audit management actions. |
| FR-14 | Daily map | See each day's stops, details and available routes in order. |
| FR-15 | Planning assistant | Use the trip sidebar, cancel tasks, compare private or shared plans, copy, refine and confirm changes. Choose rule-based planning if the model fails. |

## 2. Roles and access

Guests register or sign in. An authenticated outsider may review a valid invitation and join but cannot browse the trip. Check membership and the target trip on every server operation, including linked records. The organiser retains ordinary member rights. A platform administrator has a separate role.

| Action within the current state | Participant | Organiser | Admin role alone |
| --- | --- | --- | --- |
| Read private plan, map and trip history | Yes | Yes | No |
| Manage invites, remove or unblock members, transfer ownership | No | Yes | No |
| Leave | Yes | Transfer first | — |
| Edit trip details, select or shift dates, cancel or delete | No | Yes | No |
| Submit availability, vote and review | Own only | Own only | No |
| Submit proposals, comment and manage submissions | Own only | Own and moderate others | No |
| Edit any itinerary item, preview and apply AI changes | Yes | Yes | No |
| Publish or reopen | No | Yes | No |
| Platform dashboard, account restrictions and trip suspension | No | No | Yes |
| Read or clear a private planning conversation and manage tasks | Own only | Own only | No |
| Share a snapshot or revoke its sharing | Own only | Own only | No |
| View, copy and apply a valid shared plan after preview | Yes | Yes | No |

## 3. Lifecycle and allowed operations

| State | Entry | Allowed actions and next step |
| --- | --- | --- |
| Collecting | Create flexible trip | Manage group and candidate range, respond, propose, vote and discuss. Organiser selects dates → Scheduling. |
| Scheduling | Create fixed trip, choose dates or reopen | Membership, proposals, voting, comments, date shifts, draft edits, AI plans and member feedback. Organiser publishes → Published or Ongoing if already travelling. |
| Published | Publish before departure | Members read. Organiser can reopen before departure or cancel. Start date → Ongoing. |
| Ongoing | Reach departure after publication or publish during travel | Adjust future activities only. Allow proposals needed for future slots, keep votes closed. No republishing. After end date → Completed. |
| Completed | Published trip ends | Read-only history. |
| Cancelled | Organiser cancels while Collecting, Scheduling or Published | Read-only history. |

Membership changes close at publication. Reopening returns the trip to Scheduling. Expiry, suspension and soft deletion are separate flags. An unpublished trip with selected dates past its end keeps its history and is marked Expired. It never becomes Completed automatically.

The first destination supplies the initial trip time zone. It controls lifecycle dates. Each activity uses local time at its location. Transport can span zones. If a flexible trip remains Collecting beyond its candidate end, mark it Expired, stop responses and let the organiser replace the range. Keep all six states.

## 4. Data and safeguards

- Associate memberships and restrictions with the trip and account. Keep invitation validity distinct from re-entry restrictions. Separate platform restrictions from the business lifecycle.
- Store each member’s daily availability and current ballot separately from calculated scores. A proposal owns its location details and votes. Its scheduled occurrences have independent times and notes.
- Tie comments to proposals and confirmations to plan versions. Distinguish saved edits from candidate changes. Preserve change history and the person authorising an AI update. Check permissions again when opening a notification.
- External dependencies include email, language models, place data, routes and maps. Do not invent missing provider data. Keep manual planning usable when AI or maps fail. Never bypass verification because an email failed.
- Keep task status, private conversation, candidate revision, sharing and applied history separate. A preview may persist privately. Only confirmation can change the shared itinerary. Poll for changes, preserve drafts and check server versions on save.

**Approved refinements.** See [Q1–Q6](../design/design-review.md) for protected destinations, offset selection, active counts, code limits, copy and chat behaviour, and the planning budget. These refine existing features.

## 5. Quality and evaluation

| ID | Requirement | Acceptance target |
| --- | --- | --- |
| NFR-01 | Access control | Enforce the permission matrix on the server. A denied operation must return no private data and change nothing. |
| NFR-02 | Concurrency | Reject competing saves of the same item revision. Permit compatible independent changes. Protect the aggregate on batch application and publication. |
| NFR-03 | Persistence | Keep members, restrictions, dates, votes, itinerary, confirmations and history across application restarts with storage retained. |
| NFR-04 | Desktop usability | Check 1366 × 768 and 1920 × 1080 as proposed desktop sizes. Vote, correct conflicts and publish without page-wide horizontal scroll. Locate errors at the affected field or item. |
| NFR-05 | Proposed local response target | For 10 members, 30 proposals and 7 days, at least 95 of 100 sequential trip reads succeed within 2 seconds after 5 warm-ups. Record machine details and timings. External generation is outside this measure. |

See the [system architecture](../design/system-architecture.md) for the client, business components and storage. The [4+1 plan](../design/engineering-highlights.md) covers four core engineering highlights and a CI/CD stretch goal. AI4SE records the development process separately.
