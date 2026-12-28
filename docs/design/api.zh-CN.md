# 2.5 · REST 接口契约

[English](api.md) · **简体中文**

**已通过 · 2026-12-23 · [详细设计总览](detailed-design.zh-CN.md)**

[OpenAPI 3.0.3 JSON](openapi.json)描述 /api/v1 下 85 个操作、69 个数据结构和会话 Cookie。2026-12-28 [交付核查](../delivery/README.zh-CN.md)已与 MicroProfile 导出结果比对并同步路径和 HTTP 方法。下表为相对路径，@ 表示 /trips/{trip}。

## 1. 调用约定

先 GET /session 获取 CSRF 令牌，包括登录前。非 GET 操作一律携带当前 X-CSRF-Token，包括公开 POST。登录后使用新会话及令牌。身份由服务端确定。未知可选字段省略。时间戳含偏移。Point 使用当地 YYYY-MM-DDTHH:mm、IANA 时区及歧义时的偏移。文件用二进制传输，其余正文为 JSON。

| 标记 | 含义 |
| --- | --- |
| P / U / A | 公开、已登录、平台管理员 |
| M / O / E / S | 成员、组织者、作者或组织者、旅行内本人。均叠加状态及资源校验。 |
| V | If-Match 携带对应资源带引号的版本。日期用预览或匹配版本，移除成员用名单版本。 |
| K | Idempotency-Key 绑定操作者、操作、资源及请求指纹。重放前鉴权。同键异参报冲突。 |
| X / Q / F / D | 查询参数依次为 confirm=true、必填 q、可选 q、必填 day |

## 2. 冲突与示例

读取及更新通常返回 200，指定创建操作返回 201，规划排队返回 202 及 Job，无正文成功返回 204。400 为格式错误，401 未登录，403 禁止操作，404 资源不存在或不可见，409 业务冲突，412 为 If-Match 过期，422 语义校验失败，429 限频，503 外部服务不可用。Error 包含错误码、安全说明，可附当前版本、字段和提醒 ID。拒绝响应不得返回他人数据。

**示例 A · POST /trips/7/jobs → 202。** 成员调整一天，同时发起另一任务返回 409 JOB_ACTIVE。按返回的编号轮询，再读取候选。

~~~json
{"mode":"LOCAL","source":"AGENT","instruction":"Keep lunch and reduce walking","day":"2027-06-04","preserve":[42],"allowNew":false}
~~~
~~~json
{"id":81,"state":"PENDING","step":"QUEUED"}
~~~

**示例 B · POST /trips/7/candidates/33/apply。** 预览后确认。局部方案核对已存依赖，不能仅凭 planVersion 拒绝无关变化或放行过期写入。409 OUTDATED 需重新生成。出现新风险时返回 409 ACK_REQUIRED 及当前风险 ID，须重新确认。空 acknowledge 数组代表未确认任何风险。

~~~json
{"confirm":true,"planVersion":5,"acknowledge":["TRANSFER-42"]}
~~~
~~~json
{"code":"OUTDATED","message":"A selected activity changed","current":6}
~~~

**示例 C · POST /trips/7/publish。** 事务内检查 planVersion、reviewVersion、新意见和已确认风险 ID。仅人数变化则更新进度，新问题要求查看确认，排期过期须重新审核。普通成员无权代替组织者发布。

~~~json
{"planVersion":6,"reviewVersion":12,"acknowledge":["LOW_TURNOUT-9"],"confirm":true}
~~~

**已确认响应规则。** editTrip 返回 409 CITY_IN_USE，向组织者列出阻塞引用。无效或歧义当地时间返回 422，标明字段。metrics 按有效旅行去重。issueCode 遵守 60 秒间隔、10 分钟有效期及 5 次失败上限。clearThread 取消活动任务。revoke 仅关闭原链接。生成预算耗尽时任务变为 FAILED，提供恢复选项。

## 3. 操作目录

| 模块 | 方法及路径 | 操作 | 规则 | 输入 | 结果 |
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
