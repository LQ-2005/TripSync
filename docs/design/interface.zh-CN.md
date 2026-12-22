# 2.8 · 电脑端页面与交互原型

[English](interface.md) · **简体中文**

**已通过 · 2026-12-23 · [详细设计总览](detailed-design.zh-CN.md)**

用电脑浏览器[打开双语离线原型](prototype.html)，默认中文，顶部切换英文。使用示例数据及固定规划回复演示部分交互。没有真实请求、持久化、正式认证或真实地图。刷新可重置。

![D16 电脑端导航](diagrams/16-navigation.zh-CN.svg)

[编辑 PlantUML 源文件](diagrams/16-navigation.zh-CN.puml)

## 1. 页面清单

| 路由 | 组件与主要操作 | 例外状态 |
| --- | --- | --- |
| /login, /register, /reset | AuthForm 验证邮箱，保留受邀上下文 | 验证码过期、发送失败、重发冷却 |
| /dashboard, /trips/new, /invite | TripList、TripWizard、JoinPreview | 无旅行、日期无效、重入受限 |
| /profile, /notifications | AccountPanel、Inbox | 被移除后链接不可访问 |
| /trips/:id, /members, /settings | TripHeader、MemberList、TransferDialog | 唯一组织者限制、取消前二次确认 |
| /dates | AvailabilityGrid 与匹配排名 | 未回复、不可用、候选范围过期 |
| /proposals, /proposals/:pid | ProposalEditor、VoteBar、CommentThread | 重复、重置选票、地点资料缺失 |
| /itinerary, /history | DayCalendar、MapPanel、ItemEditor、ChangeList | 表单过期、时间重叠、路线或地图故障 |
| /review | FeedbackPanel、PublishDialog | 新风险须重新确认 |
| 旅行侧栏 | AssistantPanel、TaskList、SnapshotPreview | 取消、重试、复制、过期及 Java 降级 |
| /admin/dashboard, /admin/users, /admin/trips, /admin/logs | AdminLayout、统计、筛选与管理 | 隐藏隐私字段。变更限制前确认并记录原因。 |

旅行子路由以上述 /trips/:id 为前缀。左侧固定导航，中央工作区，右侧可收起助手。较窄电脑窗口优先收起助手，保留主要操作。提醒包含文字及焦点目标。操作支持键盘，关闭弹层后焦点返回触发控件。

## 2. 原型评审路线

1. 打开活动投票并撤票，观察高分但参与率不足的状态。进入行程并模拟地图故障。
2. 生成示例后取消再试。预览出现后模拟队友修改第 2 天，旧版本不能应用。重新生成并分享。
3. 切为成员，打开共享方案，复制并确认应用。以成员身份查看审核，再切回组织者，查看风险后发布。检查独立的管理汇总视图。

原型集中演示上述路径。页面清单还定义了账号找回、创建旅行、评论、转让、后台管理表单等待开发页面。角色切换仅为模拟控件，正式应用不提供此入口。

**已确认界面行为。** 城市设置列出阻塞引用。重复时刻要求选择偏移，不存在的时刻提示改选。标明活跃旅行口径和验证码重发倒计时。清空或撤销前说明保留内容。规划超限时提供手动、Java 规划及重试。以上为实现验收条件，原型仅演示部分路径。
