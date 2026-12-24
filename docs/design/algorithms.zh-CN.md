# 2.6 · 核心业务算法

[English](algorithms.md) · **简体中文**

**已通过 · 2026-12-23 · [详细设计总览](detailed-design.zh-CN.md)**

[业务规则](../requirements/business-rules.zh-CN.md) · [计算样例](../requirements/acceptance.zh-CN.md) · [Agent](agent.zh-CN.md)

## A1 · 连续日期匹配

R 名已回复成员、N 个候选日、时长 D。评分前拒绝无效范围。排除未提交，保留已提交的全部没空。为每人建立没空和可协调的前缀计数。枚举起点 0 至 N − D，用两端前缀差判定。任一天没空则此人全程不可用，否则有任一天可协调则需协调。每人只计一次。

~~~text
score = (100 × available + 50 × negotiable) / R
rank  = perfect → flexible → partial → unavailable
sort  = rank ASC, exact score DESC, start ASC
~~~

无人回复则不推荐，全员不可用禁选。部分匹配或有人未回复须二次确认。缩短建议取无人明确没空的最长连续区间，按同一评分与排序给出最佳较短窗口并附天数，供组织者直接采用；仍可建议扩大范围，不自动改期。时间 O(RN + N log N)，空间 O(RN)。AC-07 首选 6 月 3–5 日，3 人有空、2 人可协调，得 80 分。

## A2 · 投票评分与参与率

每名有效成员至多一票。V 为票数，M 为当前成员数，含组织者。V = 0 无评分。若 2V < M，即使高分也等待。否则按分子与各阈值乘 V 比较，仅展示时舍入。单提案汇总 O(V)，重试覆盖同一票。

~~~text
numerator = 100 × interested + 50 × neutral
score = numerator / V
80…100 HIGH     60…<80 RECOMMENDED     40…<60 DISCUSS     <40 LOW
~~~

AC-13 中四人一票想去、一票无所谓，得 75 分。撤销无所谓后得 100 分，但参与率仅 25%，仍等待。改票本身不移动活动。

## A3 · 排期校验

1. 按地区解析两个端点。不存在的当地时间拒绝，重复的当地时间要求明确偏移。交通终点使用到达城市。核对两端日期在旅行范围内且实际时长为正。仅住宿、交通、其他类允许跨夜。
2. 在候选集合替换被编辑的 ID。非住宿条目按 UTC 开始排序，记录目前最晚结束时刻及条目。下一项早于该时刻即硬冲突，首尾相接允许。住宿仍校验范围和时长。排序 O(N log N)。
3. 单独检查同日重复、已知营业区间及交通。风险须确认，未知营业状态保持未知。过密或空白日仅作建议。保存、应用及发布都要依据最新数据复核。AC-69 跨时区耗时 7 小时。

## A4 · 交通估算

不同地点优先路线估算。故障时取上项终点和下项起点，允许使用的坐标转为弧度，使用半正矢公式。将 a 限制在 [0,1]，按未舍入距离分级。直线距离不能代替真实路线。每次计算 O(1)。

~~~text
a = sin²(Δlat/2) + cos(lat1) × cos(lat2) × sin²(Δlon/2)
km = 2 × 6371 × asin(√a)
same place → 0
same city → ≤1 km 15 min / ≤5 km 30 min / ≤15 km 60 min / farther 90 min
same city without coordinates → 30 min
different cities → screen at 120 min and request manual review
unknown relationship → no numeric estimate, manual review
~~~

## A5 · Java 基础自动规划

输入为允许日期、已有提案、固定项、用餐和休息时间、每日时间范围和数量上限。固定约束互相矛盾时先提示。预留固定区间，优先按分数降序尝试达到参与门槛的提案，再考虑暂定提案。同分优先匹配建议时段，再按较短交通及提案 ID 排序。不自动删除或引入新地点。该启发式方案便于复现，无法保证全局最优。

~~~text
draft ← copy(fixed and out-of-scope items)
for proposal in ranked remaining proposals:
    gaps ← eligible free intervals within requested days and daily limits
    options ← fit duration after inbound and before outbound transfers
    discard hard conflicts and known closed slots
    if no option: record omission and reason
    else: insert best option and update adjacent gaps
validate draft, attach warnings, omissions, source JAVA and baseline versions
return preview without applying
~~~

P 项提案与 G 个维护中的空档，交通数据已备好时扫描成本 O(P log P + PG)，另加最终校验。示例窗口 09:00–12:00，11:30 起保留午餐，博物馆 90 分钟、咖啡馆 60 分钟、不同地点缓冲 30 分钟。博物馆排 09:00–10:30，咖啡馆最早 12:00 结束，故列为未安排。用户可复核并确认交通风险。AC-65 验证降级行为。
