# TripSync | System context

**English** · [简体中文](system-context.zh-CN.md)

[Architecture](system-architecture.md) · [Access matrix](../requirements/SRS.md) · [Decision record](architecture-decisions.md)

![D01 System context](diagrams/01-context.svg)

[PlantUML source](diagrams/01-context.puml)

## 1. Who can see what

| Boundary | Allowed information | Enforcement |
| --- | --- | --- |
| Guest or invitee | Registration and minimum valid invitation details | Require sign-in and explicit joining before trip access. A reset invite never clears a removal restriction. |
| Current member | Group itinerary, named votes, shared snapshots and own conversation | Resolve the target’s trip on the server. Check membership on reads, writes, job results and notification links. |
| Organiser | Member rights plus dates, invitations, team, transfer and publication | Recheck current authority after a transfer. No access to others’ private threads. |
| Platform administrator | Summary metrics, account and trip restrictions, administrative audit | Restrict responses to management fields. No private itinerary, prompts or votes by proxy. |

## 2. Data leaving the application

- **Model.** Use relevant instructions, limited recent context, activity references and aggregate preferences. Omit identifiers for individual voters, credentials and unrelated conversation. Validate tool arguments against the requester’s trip. Candidate output has no authority to write, publish or invoke arbitrary actions.
- **Geography.** The browser renders permitted map information. The server sends only the location search or route inputs required by the request. Separate user-entered content from external place identifiers and observe the provider restrictions in [TS-07](technology-stack.md). Do not include raw provider payloads in transcripts or snapshots.
- **Email.** Send the address and verification message to the configured relay. Registration and reset codes have separate purposes. A failed send cannot authorise either action. In-app notifications stay in MySQL.

## 3. Snapshot example

Alice shares revision 2 and privately refines revision 3. Bob sees only the shared itinerary, differences, safe reasons and warnings. His copy has its own owner and history. Revocation closes the original share link. A shared copy carries no private chat or prompt. A member regenerating from it supplies their own instructions. Anyone who loses membership loses trip access immediately.
