# TripSync | Requirements review

**English** · [简体中文](review.zh-CN.md)

## Decision history

The user selected TripSync and removed accounting and settlement. During this review the user confirmed all three feature options and chose shared editing with organiser-only publication. These answers resolve the feature and permission questions in the initial scope draft. See [the AI4SE record](../../AI4SE/log.md).

## Desk review by Codex

| Question | Finding and resulting specification |
| --- | --- |
| Can three people complete the trip without a financial operation? | Yes in the [walkthrough](acceptance.md). All steps use only dates, preferences, places, membership and times. FR-17 and FR-18 are excluded. |
| Can a participant edit an item added by someone else? | The early organiser-only proposal conflicted with the user's decision. FR-08 and AC-14 now explicitly permit cross-member edits. AC-19 reserves publication for the organiser. |
| What if the organiser publishes an old preview? | The latest edit could otherwise be missed. FR-12 and AC-23 require fresh confirmation after another change. |
| Can the system confuse a missing response with no matching dates? | FR-05 separates pending responses from explicit empty sets. AC-08 checks both outcomes. |
| Can membership or dates change underneath a draft? | The proposed transition freezes both once the organiser selects dates. AC-06 checks closed invitations. |

## Proposed rules for team review

The user confirmed D1–D3. The following choices have not been separately approved. The team can record changes here without losing the original decisions.

| Topic | Working rule | Trade-off |
| --- | --- | --- |
| Date selection | All members must respond. Require a shared consecutive window. | A single non-response can delay planning. |
| Voting | Votes guide the group. A ranking never forces an item onto the schedule. | An unpopular proposal can still be added. |
| Publication | A published trip is read-only. Membership and dates freeze earlier, at date selection. | Changing dates later or reopening a trip would require more rules. |
| Scope and quality | Keep the deferred features outside the first release and validate the proposed device widths and response-time target. | Fewer integrations leave time to test the shared workflow. |

To review as a group, follow the fixture as Ada and Ben, walk through AC-08, AC-14 and AC-23, then record who participated, the date and any agreed changes. A team walkthrough has not been recorded. No application tests have run.

## Reproduce the document checks

From the repository root, run `python docs/requirements/check.py`. The script checks the scope and case identifiers, local links and selected calculations using independent example inputs. It cannot verify a running application or team approval.

The [recorded run](check-results.txt) passed all 13 checks. The calculations cover selected parts of AC-07 to AC-10, AC-12, AC-13, AC-16 and AC-17. The remaining behaviours are specified for later implementation and testing.
