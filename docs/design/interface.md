# 2.8 · Desktop journeys and prototype

**English** · [简体中文](interface.zh-CN.md)

**Approved · 2026-12-23 · Revised 2026-12-24 · [Design index](detailed-design.md)**

[Open the bilingual offline prototype](prototype.html) in a desktop browser. It starts in Chinese. Use English in the header to switch languages. It demonstrates selected interactions with synthetic data and a fixed planning response. No live calls, persistence, real authentication or production map are included. Reload to start over.

![D16 Desktop navigation](diagrams/16-navigation.svg)

[PlantUML source](diagrams/16-navigation.puml)

The diagram shows the first navigation model, one page per planning step. The revision below keeps the same screens inside one trip document; the diagram stays as the record of the earlier model. The revision is recorded as PLAN-009 in the [AI4SE log](../../AI4SE/log.md).

The current build has been corrected against the running version: the assistant panel and map lens are wired, the trip document shows a cover banner and the trip list shows cover thumbnails, proposal cards show a cover image and a redesigned comment composer, each section header carries a single create action, the right panel can be dragged between 280 and 680 px, polling runs every four seconds and refreshes on focus, editing an existing proposal or item opens a centred dialog, warnings are localised by warning ID, and the members drawer searches accounts for direct invitation.

## 1. Screen inventory

| Routes | Component and primary action | Exceptional state |
| --- | --- | --- |
| /auth | AuthView signs in, registers and resets a password with an email code | Expired code, resend cooldown, missing CSRF token |
| /trips, /trips/new | TripsView groups trips by what needs the member and shows cover thumbnails; NewTripView is a two-step wizard with an optional cover and a per-city time zone | Empty list, invalid dates, repeated submit |
| /invite | InviteView resolves the invitation, then joins the trip | Not signed in, restricted re-entry, dates already chosen |
| /trips/:id | DocumentView: one living document with four sections (dates, ideas, plan, review), a cover banner when set; each section header carries at most one primary action | Stale revision, read-only state, expired or suspended trip |
| /trips/:id lenses | Calendar, map and table lenses over the same itinerary | Item time zones, missing AMap key or coordinates, empty plan |
| /trips/:id panel | OpenItemsPanel links to the element that resolves an item; AssistantPanel runs planning jobs and shows candidates, shared plans and the private thread | Nothing open, planning limit or provider outage |
| /trips/:id drawers | Members and invitation (including account search for direct invitation), trip settings, change history, full lists | Last organiser, confirmation before cancel or delete, one-time invite code, restricted re-entry |
| /inbox, /profile | InboxView, ProfileView, inbox unread count and avatar | Upload rejected |
| /admin | AdminView | Aggregates only, reason required for a restriction |
| Shell | Rail, command palette and toasts are generated from the module registry | Planned modules stay visible but disabled, narrow screens |

The trip is one page. The four sections read from top to bottom as the planning conversation, and a finished section collapses to its summary line, so the open section is always the next decision. Everything else is a drawer, a lens or the right panel, which keeps the working area free for the current step. A section never shows progress the server did not report: status, summary and the primary action are derived from the loaded data. At the proposed smaller desktop size the right panel becomes an overlay with its own button instead of disappearing. All warnings include text and a focus target. Keyboard users can reach each action and return to the triggering control on dismissal.

## 2. Suggested walkthrough

1. Open the dates section, click a day to change your answer and submit. Choose the recommended window as organiser; the section collapses and the ideas section opens.
2. Vote on a proposal, withdraw the vote and schedule the high-score proposal from the pool. Switch to the calendar, map and table lenses.
3. Fix the overlapping activity on day 2, acknowledge the transfer risk, send your opinion and publish. Reopen the trip and read the change history.

The prototype concentrates on these paths. The inventory also specifies screens for implementation, such as account recovery, trip creation, comments, transfer and management forms. The role switch is a simulation control. It is excluded from the actual application.

**Approved UI behaviour.** Show blocking references in city settings. Require an offset on repeated times and reject invalid local times. Label the active-trip metric and code resend countdown. Explain what survives clearing or revoking. On a planning limit offer manual scheduling, Java planning and retry. Keep a rejected edit on screen when the revision moved on and show the server value beside it. A deep link opens the section that resolves an open item. When no window works for everyone, the dates section is titled no window works for everyone and explains that the listed windows are fallbacks; a shorter-trip suggestion carries a clickable window and duration that re-match after organiser confirmation; the organiser can also pick any valid start and end dates and see that range's score and hints before choosing. Direct invitation during Collecting and Scheduling searches active accounts with masked emails and adds one directly; a direct invitation admitted during Scheduling notifies the member with the selected dates. These are implementation criteria beyond the example prototype.
