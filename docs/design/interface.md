# 2.8 · Desktop journeys and prototype

**English** · [简体中文](interface.zh-CN.md)

**Approved · 2026-12-23 · [Design index](detailed-design.md)**

[Open the bilingual offline prototype](prototype.html) in a desktop browser. It starts in Chinese. Use English in the header to switch languages. It demonstrates selected interactions with synthetic data and a fixed planning response. No live calls, persistence, real authentication or production map are included. Reload to start over.

![D16 Desktop navigation](diagrams/16-navigation.svg)

[PlantUML source](diagrams/16-navigation.puml)

## 1. Screen inventory

| Routes | Component and primary action | Exceptional state |
| --- | --- | --- |
| /login, /register, /reset | AuthForm verifies email and restores invitation context | Expired code, failed send, retry cooldown |
| /dashboard, /trips/new, /invite | TripList, TripWizard, JoinPreview | Empty list, invalid dates, restricted re-entry |
| /profile, /notifications | AccountPanel and Inbox | Denied target after removal |
| /trips/:id, /members, /settings | TripHeader, MemberList, TransferDialog | Last organiser, confirmation before cancellation |
| /dates | AvailabilityGrid and ranked windows | Missing replies, unavailable windows, expired range |
| /proposals, /proposals/:pid | ProposalEditor, VoteBar, CommentThread | Duplicates, vote reset, missing place data |
| /itinerary, /history | DayCalendar, MapPanel, ItemEditor, ChangeList | Stale form, overlap, route or map failure |
| /review | FeedbackPanel and PublishDialog | New concerns require a fresh acknowledgement |
| Trip sidebar | AssistantPanel, TaskList, SnapshotPreview | Cancel, retry, copy, stale result and Java fallback |
| /admin/dashboard, /admin/users, /admin/trips, /admin/logs | AdminLayout, metrics, filters and moderation | Hide private fields. Confirm restrictions and capture reason. |

Trip subroutes above are relative to /trips/:id. Use a persistent left menu, a central working area and a collapsible assistant. At the proposed smaller desktop size, collapse the helper before compressing essential controls. All warnings include text and a focus target. Keyboard users can reach each action and return to the triggering control on dismissal.

## 2. Suggested walkthrough

1. Open votes and withdraw. Observe the high provisional score with a low turnout. Switch to the itinerary and simulate map failure.
2. Generate a sample, cancel and retry. After a preview appears, simulate a teammate’s day 2 edit. The old revision cannot apply. Regenerate and share.
3. Switch to member, open Shared, copy and confirm. Review as a member, switch back to organiser, acknowledge the risk and publish. Inspect the separate summary-only admin view.

The prototype concentrates on these paths. The inventory also specifies screens for implementation, such as account recovery, trip creation, comments, transfer and management forms. The role switch is a simulation control. It is excluded from the actual application.

**Approved UI behaviour.** Show blocking references in city settings. Require an offset on repeated times and reject invalid local times. Label the active-trip metric and code resend countdown. Explain what survives clearing or revoking. On a planning limit offer manual scheduling, Java planning and retry. These are implementation criteria beyond the example prototype.
