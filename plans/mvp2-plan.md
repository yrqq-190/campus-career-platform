# MVP2 任务计划（plans/mvp2-plan.md）· v0.13

> 版本：v0.12（2026-12-20 凌晨，D3 收尾：回填「分支名」列 12 行 → 真实 Issue 号 #209–#220 对应分支名；脚注同步）。v0.13（2026-12-29）：仅排版——范围写法 `1~4` 改为 `1–4`（单波浪号会被 GitHub 当成删除线渲染），任务、AC 与结论口径均未变
> 范围：仅 MVP2 四块 —— M4 投递、面经、M8 看板、前端页面；其余不动
> 颗粒度：一个任务 = 一个可评审 PR；共 12 个任务（8 个整号 T13/T14/T15/T16/T17/T19/T21/T22 + 子任务 T18a/T18b、T20a/T20b），落在 P20「8–12 个」上限内
> 主笔：贾小舒　审核：陈雪
> 编号：接续 MVP1 的 T1–T12（`plans/mvp1-plan.md` 第 12–23 行），**MVP2 从 T13 起**；课程 PPT 示例中的 T11 = 本项目 T13

## 一、编号规则

1. 连续继承：MVP1 已用 T1–T12，MVP2 用 **T13–T22**。
2. 子任务用字母后缀：**T18a / T18b、T20a / T20b**，各一条分支、各一个 PR；若只需一个 PR 就不拆，不加后缀。
3. MVP1 的 T1–T12 不改号。
4. AC 绑定：每任务 1–2 条、最多 3 条；超 3 条拆任务（P14「单任务超 3 条 AC 视为拆解不充分」）；无 AC 绑定的任务不收（P19 红线：无 AC 绑定总分上限 2.5）。
5. 分支名沿用 `docs/branch-plan.md`：`<前缀>/issue-<真实 Issue 号>-<动宾短语>`，**Issue 号不是任务号**（MVP1：T1 = issue-107）。Issue 建好后回填。
6. 状态四档：待开始 / 进行中 / 评审中 / 已完成。
7. 关键路径：`T13 → T17 → T18a → T18b → T22`。

## 二、任务表（8 列，沿用第 9 周格式）

| 任务 ID | 任务描述 | 对应 spec/AC（定稿） | 负责人 | 分支名 | 依赖 | 验收标准 | 状态 |
|---|---|---|---|---|---|---|---|
| T13 | 数据库增量迁移：**不新建** `applications`/`interview_records`/`posts`，沿用 `application`/`interview`/`reminder`/`interview_note`。按赵蔚 D2 交付（`T13-数据库增量变更清单` + `mvp2-migration-plan.md` §1/§2）落：M-1 `interview.status` 值域（`CANCELED→CANCELLED`、`DONE→ARCHIVED`、`NOT NULL`）；M-2 `reminder.status` 值域扩为 `PENDING/SENT/FAILED/CANCELLED`、`NOT NULL`；M-3 `holland_profile.expected_industry` `VARCHAR(128)→JSON`（旧列改名 `expected_industry_v1`，P5 才删）；A-1 新表 `student_intent`；A-2 `v_dashboard` 13→18 列（+`reminder` JOIN）；A-3/A-4/A-5 三组索引；**替换唯一键：删除旧 `uk_note_source_url(source_url)`，只留新增 `uk_note_student_url(student_id, source_url)`——跨学生同链接各自 201，同学生重复 409**（面经不加正文字段，D-7；前提存量 0 行，非空先查重、插 P1.5 清洗）。执行按 §2 分 P0–P5 六阶段，产出 `002_mvp2.sql` + `002_mvp2_rollback.sql` | D-4 / D-5 / D-6（落地无 DDL）；迁移类无业务 AC | 赵蔚 | docs/issue-209-db-migration-002 | 无（先于业务） | 迁移可执行；旧数据兼容；回滚可执行；迁移后 MVP1 回归通过（28 条通过项）。**D-6**：`student_intent` 为唯一写入源，同事务内刷新 `holland_profile` 的 `intent_cities` / `expected_industry` 快照，读路径不变。**闸门**：P3 八条校验全绿才放行 P4；**P5 删 `expected_industry_v1` 为不可逆点，需评审签字，§3 必须给 P5 可执行的回滚脚本名**（PPT「无回滚扣 0.5」硬扣项）；§3 回滚 / §4 兼容 / §5 回归由 D3 补齐 | 待开始（D1 清单 + D2 §1/§2 已交，DDL 未执行） |
| T14 | 投递创建接口（成功路径） | MVP2-M4-1 | 卢果 | feature/issue-210-application-create | T13 | 投递创建成功路径落库：`POST /api/v1/applications` 岗位存在且该学生未登记 → 201、`status = APPLIED`、返 `applicationId` 且库中新增 1 条；缺 `X-Student-Id` 头仍 201（身份回落 `demo-student`）；jobId 缺失 → 400 `INVALID_ARGUMENT` 不写库、jobId 无法解析 → 400 `INVALID_JOB_ID` 不写库（见 T16 的 `JobIdResolver`）；重复登记/并发重复走 409（T15） | 待开始 |
| T15 | 投递重复与状态非法校验（幂等） | MVP2-M4-2 / MVP2-M4-3 | 卢果 | feature/issue-211-application-duplicate-guard | T14 | 重复登记：同岗位再次登记（含并发）→ 409 `ALREADY_APPLIED`、库中仍 1 条（`(student_id, job_id)` 唯一约束 + `application.version` 乐观锁）；非法流转：`CLOSED` 改为 `APPLIED` → 409 `INVALID_STATUS_TRANSITION`、状态不变；状态值非法 → 400 `INVALID_ARGUMENT` 不写库 | 待开始 |
| T16 | 投递状态流转与自动过期（状态机）；**D-5** 加 `JobIdResolver`：启动按 job 表行序建 `J001→1/J002→2/J003→3` 静态映射，解析失败返 400 `INVALID_JOB_ID` 不写库（404 `RESOURCE_NOT_FOUND` 留给「application 不存在」）；启动时 job 行数与映射表长度不一致直接启动失败（不静默兜底） | MVP2-M4-4 | 熊尚华 | feature/issue-212-application-status-flow | T14 | 状态机：`APPLIED` → `INTERVIEWING` → `CLOSED` 均 200 且 `updatedAt` 变化；非法迁移（`CLOSED` 再改）→ 409 `INVALID_STATUS_TRANSITION` 状态不动；jobId 无法解析 → 400 `INVALID_JOB_ID`（非 404）；application 不存在或属他人 → 404 `RESOURCE_NOT_FOUND` 不暴露存在性；启动时 `job` 行数与 `J001→1/J002→2/J003→3` 映射表长度不一致 → 启动失败（不静默兜底） | 待开始 |
| T17 | 面经发布与列表：**MVP2-M7-1 为「发布外链 + 元信息，不含正文」**（不加正文字段，`isDemo=false`）；M7-3 幂等由 T13 的 `uk_note_student_url(student_id, source_url)` 保证（旧 `uk_note_source_url` 已删、只留新键；跨学生同链接各自 201，同学生重复 409 `DUPLICATE_RESOURCE`） | MVP2-M7-1 / MVP2-M7-2 / MVP2-M7-3 | 卢果 | feature/issue-213-interview-note-publish | T13 | 发布：合法 url + 元信息（公司/岗位/方向，**不含正文**）→ 201、`interview_note` 新增 1 条且 `isDemo = false`；列表：`GET /api/v1/interview-notes` 返回 `page/pageSize` 分页，`position/direction/source` 筛选生效，失效外链标 `INVALID` 并给 `retryUrl`；幂等：同学生重复同一 url → 409 `DUPLICATE_RESOURCE` 不新增，跨学生同链接 → 201 各自新增 1 条（由 `uk_note_student_url(student_id, source_url)` 保证，`student_id` 为空时应用层先查后插兜底）；异常：缺 url 或 url 非法 → 400 `INVALID_ARGUMENT` 不写库，`pageSize > 100` → 400 `INVALID_ARGUMENT` 不查询 | 待开始 |
| T18a | 面试提醒规则与幂等键设计（人工）；**D-4** 改期用 UPDATE 覆盖同一行：按 `(interview_id, node_type)` 更新 `remind_at`，`status` 回 `PENDING`，`retry_count` 归零，清空 `sent_at` / `fail_reason`；已过期未发送节点置 `CANCELLED`；取消面试五节点全置 `CANCELLED`，不删除不重插（依赖 M-2 的 `CANCELLED` 值域） | MVP2-M6-1 | 熊尚华 | feature/issue-214-reminder-rule-design | T13 | 登记面试（合法请求）→ 201 且生成 5 条提醒（D3/D1/H2_DEPARTURE/M30/POST_REVIEW），`departureTime` 缺失按 `startTime-2h` 倒推并返 `baselineFallback = true`；改期 → 按 `(interview_id, node_type)` UPDATE 覆盖同一行（`remind_at` 更新、`status` 回 `PENDING`、`retry_count` 归零、清空 `sent_at/fail_reason`），已过期未发送节点置 `CANCELLED`，不删除不重插；取消面试 → 五节点全置 `CANCELLED`；startTime 早于当前 → 400 `INVALID_ARGUMENT` 不写库、对已取消面试再 PATCH → 409 `INVALID_STATUS_TRANSITION`；interviewId 不存在或非本人 → 404 `RESOURCE_NOT_FOUND` 不暴露存在性 | 待开始 |
| T18b | 定时扫描与重复执行不重复提醒（按人工幂等键；依赖 A-5 `idx_reminder_due(status, remind_at)`） | MVP2-M6-2 / MVP2-M6-3 | 熊尚华 | feature/issue-215-reminder-scan-send | T18a | 提醒到期定时扫描 → 发送成功置 `SENT`；发送失败置 `FAILED` 并重试 ≤3 次（间隔 5 分钟），仍失败记 500 `REMINDER_SEND_FAILED` 只更新状态不新增行；同一 `(interview_id, node_type)` 已发送时再次扫描 → 不重复发送、提醒记录仍 1 条；`CANCELLED` 节点不再被扫到（依赖 A-5 `idx_reminder_due(status, remind_at)`） | 待开始 |
| T19 | 看板统计聚合（读 `v_dashboard` 18 列，A-2） | MVP2-M8-1 / MVP2-M8-2 | 熊尚华 | feature/issue-216-dashboard-aggregation | T14 / T17 | 看板四分区读 `v_dashboard`（18 列，A-2）按数据源分别 OK/EMPTY/FAILED：`OK` 带数据、`EMPTY` 返 `data = null`（200）、`FAILED` 带 `retryable = true`（200），单分区失败不影响其他分区；越权：显式查他人聚合（`/dashboard?studentId=他人`）→ 403 `DASHBOARD_FORBIDDEN` 不返回他人数据；分区名非法 → 400 `INVALID_ARGUMENT` 不查询不写库；对看板发起写请求 → 405（框架默认，不新增业务码） | 待开始 |
| T20a | 前端骨架与请求层（7 条路由 + `http.ts` 请求层 + 简历/画像/推荐三页真实数据；三页对应 M1/M2/M3，MVP1 端点已有） | MVP2-FE-1 / MVP2-FE-2 / MVP2-FE-3 | 颜睿卿 | feature/issue-217-frontend-shell | 无（D2 起可并行，只依赖自身 `http.ts`） | FE-1 干净环境 `npm run dev` 后 7 条路由（`/resume`、`/profile`、`/jobs`、`/interview`、`/applications`、`/posts`、`/dashboard`）全部可达且无白屏；FE-2 任意页面请求统一走 `src/api/http.ts`、自动带 `X-Student-Id`，网络错误 / 4xx / 5xx 三态均有可见提示；FE-3 简历 / 画像 / 推荐三页展示真实接口数据（简历技能列表、六维雷达图、岗位卡片含命中理由与失效外链降级） | 待开始 |
| T20b | mock 页兜底与可见标注（投递/面经/看板三页后端未实现） | MVP2-FE-4 | 颜睿卿 | feature/issue-218-frontend-mock-fallback | T20a | FE-4 投递 / 面经 / 看板三页后端未实现时页面可用但**必须显示「演示数据」角标**，且不得在文档中冒充实测截图 | 待开始 |
| T21 | 并发与幂等 spike（重复投递） | ADR-002 | 赵蔚 | spike/issue-219-idempotency-spike | T14 | 并发与幂等 spike：同一学生同一岗位并发重复登记只有 1 个 201、其余 409 `ALREADY_APPLIED`，库中仍 1 条；产出 ADR-002 结论（乐观锁 `application.version` + 唯一约束双保险是否够），结论可复核 | 待开始 |
| T22 | 单元测试 + MVP1 回归（28 条通过项） | MVP2-M4-1–4 / M6-1–3 / M7-1–3 / M8-1–2（12 条后端 AC；FE-1–4 由 T20a/T20b 自验） | 贾小舒 | test/issue-220-mvp2-tests | T14–T20b | 单元测试覆盖 12 条后端 AC（MVP2-M4-1–4 / M6-1–3 / M7-1–3 / M8-1–2）对应正常 / 边界 / 异常用例全绿；MVP1 回归：28 条已通过项（`docs/acceptance/mvp1-acceptance.md`）全部复跑通过、无回归；FE-1–4 由 T20a/T20b 自验，不在本任务 | 待开始 |

> 「验收标准」列已于 D3（12-19 夜）按 `spec/mvp2-scope.md` 各 AC 与第五节异常流补齐（10 条，T13 原已有）；「分支名」列已于 12-20 凌晨回填：T13–T22 任务 Issue 已建（#209–#220，按 T13→T22 顺序一一对应），分支名 `前缀/issue-<号>-<动宾短语>` 与 `docs/branch-plan.md` 命名规则一致。
> 「对应 spec/AC」列已按陈雪 12-18 定稿回填：M4 4 + M6 3 + M7 3 + M8 2 + FE 4 = **16 条**；其中 T22 绑后端 12 条（M4/M6/M7/M8），FE-1–4 由 T20a/T20b 自验。
> T20 拆分（12-18 陈雪确认）：原 T20 一条绑 4 条 FE AC 超规则 4 上限 → 拆 T20a（FE-1–3，3 条）+ T20b（FE-4，1 条，依赖 T20a）；FE-4 是 mock 兜底与 FE-1–3 真实数据对接不同质，拆开验收更干净。拆后任务总数 **12 个**，在 PPT「8–12 个」上限内。
> 四条拍板（D-7 面经不加正文 / D-4 改期 UPDATE 同一行 / D-5 加 JobIdResolver / D-6 student_intent 唯一写入源）已挂到对应任务行，见验收标准列。
> T20a 依赖修正（12-18 晚陈雪）：FE-1/2/3 的简历 / 画像 / 推荐三页对应 MVP1 已有端点，**无后端前置**、D2 起即可并行（只依赖自身 `http.ts`）；T20b 仍依赖 T20a。T22 仍等 `T14–T20b`。
> T13 段已按赵蔚 D2 两份文档（12-18）对账：变更项 M-1–M-3 + A-1–A-5 + 替换唯一键（12-19 陈雪 fc3f51c：删 `uk_note_source_url`、只留 `uk_note_student_url`），D-4/D-5/D-6 无 DDL；三条既定口径（`v_dashboard` 放 P1 由 P3 校验；先收紧 `NOT NULL` 再回填，前提存量 0 行、否则插 P1.5 清洗；M-3 整串单元素转换，存量非空需先确认拆分规则）。

## 三、依赖顺序与关键路径

```
T13 ─┬─ T14 ─┬─ T15
     │       ├─ T16
     │       ├─ T21
     │       └─ T19
     └─ T17 ─── T18a → T18b

T20a → T20b        （无后端前置，D2 起可并行）

T22 ← 等 T14–T20b 全部（含 T20a/T20b）
```

- **关键路径（最长链）**：`T13 → T17 → T18a → T18b → T22`（5 个任务、4 跳）；T20a/T20b 不在关键路径上
- 次长：`T13 → T14 → T19 → T22`（4 个任务、3 跳）
- 并行面：T20a（→T20b）无后端前置，D2 起即可并行；T15、T16、T21 在 T14 之后可并行；T17 只等 T13，可与 T14 同时开。
- 按负责人串行建议：
  - 赵蔚：T13 → T21
  - 卢果：T14 → T15 → T17
  - 熊尚华：T16 → T18a → T18b → T19
  - 颜睿卿：T20a → T20b（D2 起可并行，不等后端）
  - 贾小舒：T22
- T19 同时等 T14、T17；T20a 无后端前置（三页对应 M1/M2/M3 已有端点，只依赖自身 `http.ts`）；T20b 等 T20a；T22 等 T14–T20b 全部。

## 四、12-18 晚 / 12-19 口径更新（已定稿）

1. **T17 幂等键已定**：M7-3 按 spec 走——**T13 替换唯一键：删旧 `uk_note_source_url(source_url)`、只留新增 `uk_note_student_url(student_id, source_url)`**（12-19 陈雪 fc3f51c 修正，原「旧 UK 保留」作废）；跨学生同链接各自 201，同学生重复 409；存量 0 行前提，非空先查重、插 P1.5 清洗。T17 验收标准写「幂等由新唯一键保证，`student_id` 为空时应用层先查后插兜底」。原「按现有 UK、留 MVP3」被否决，L-3 关闭。
2. **T16 业务码已定**：`INVALID_JOB_ID`（HTTP 400；jobId 在 body 里非路径资源，404 留给「application 不存在」）。MVP2 新增错误码 12-18 定 5 个，12-19 `f692d18` 扩为 **8 个**（见第 10 条）；T-9 关闭。
3. **P5 回滚**：D3 补 §3 回滚脚本必须给 P5 可执行的回滚脚本名（PPT「T11/T13 无回滚扣 0.5」硬扣项），已写进 T13 验收标准；T-10 陈雪同意，D3 在 `architecture.md` §4.6 补一句「改期/取消按 `(interview_id, node_type)` UPDATE 覆盖同一行，已过期节点置 `CANCELLED`，不删除不重插」。
4. **迁移计划归属确认**：赵蔚主笔、陈雪 D4 校对，贾小舒不代写；三条既定口径（`v_dashboard` 放 P1 由 P3 校验、先收紧 `NOT NULL` 再回填、M-3 整串单元素转换）陈雪已认可，由赵蔚写进 migration-plan 正文。
5. **T20 拆分已确认**（12-18 晚陈雪）：拆 `T20a`（MVP2-FE-1 / FE-2 / FE-3，3 条）+ `T20b`（MVP2-FE-4，1 条，依赖 T20a）。原 4 条并一任务超规则 4 上限（P14「单任务超 3 条 AC 视为拆解不充分」）；拆后共 **12 个任务**，在 PPT「8–12 个」上限内。T22 依赖改 `T14–T20b`。
6. **T20a 依赖修正**（12-18 晚陈雪）：FE-1/2/3 三页对应 M1 简历 / M2 画像 / M3 推荐，MVP1 端点已有 → **无后端前置**，D2 起即可并行（只依赖自身 `http.ts`）；T20b 仍等 T20a，T22 仍等 T14–T20b。关键路径回落到 `T13 → T17 → T18a → T18b → T22`（5 任务 4 跳）。
7. **AC 回填对齐**（12-18 卢果）：卢果的旧任务表 T11–T20 对照定稿 T13–T22（旧 T11→T13、T12→T14、T13→T15、T14→T16、T15→T17、T16a→T18a、T16b→T18b、T17→T19、T18→T20a/T20b、T20→T22）。AC 绑定按定稿编号落表：T14=M4-1、T15=M4-2/M4-3、T16=M4-4、T17=M7-1/M7-2/M7-3（原表写 M6 是串号）、T18a=M6-1、T18b=M6-2/M6-3、T19=M8-1/M8-2、T20a=FE-1–3、T20b=FE-4、T13 不绑业务 AC、T22 绑 12 条后端 AC（M4 4 + M6 3 + M7 3 + M8 2，FE 4 条由 T20a/T20b 自验，见第 8 条）。T13 迁移清单复核：`interview_note` **不加 `body` 列**（陈雪 12-17 定稿「面经不加正文」、spec 写「沿用，只补唯一键」），`interview.status` 注释 `CANCELED→CANCELLED` 并补 `DONE→ARCHIVED`，`reminder.status` 值域扩为 `PENDING/SENT/FAILED/CANCELLED`，不新建 `applications`/`interview_records`/`posts`——后两项与「不新建」同现有 T13，一致。
8. **陈雪 12-18 晚收口（5 条）**：① 任务编号统一用定稿 T13–T22（旧 T11–T20 作废，含旧 T19→T21、旧 T20→T22）；② T13 不加 `interview_note.body`（D-7 面经不加正文，只加 `uk_note_student_url`，面经正文留 MVP3；旧键处置见第 9 条）；③ jobId 解析失败返 **400 `INVALID_JOB_ID`**（非 404，404 留给「application 不存在」），MVP2 新增错误码 12-18 定 5 个（12-19 f692d18 扩为 8 个，见第 10 条）；④ 越权不另编 MVP2-M4-5，保留在 M4-2/M4-3 异常流：路径指名他人资源（`/applications/{id}` 属他人）→ 404 不暴露存在性，显式查询他人聚合数据（`/dashboard?studentId=他人`）→ 403 `DASHBOARD_FORBIDDEN`（陈雪 D4 补进 `mvp2-scope.md` 第五节）；⑤ **T22 只绑 12 条后端 AC**（M4×4 + M6×3 + M7×3 + M8×2），FE-1–4 由 T20a/T20b 自验，不并进 T22（撤回 v0.7 的「全部 16 条」）。
9. **唯一键最终口径（12-19 陈雪 fc3f51c 修正）**：`interview_note` 由「只补新键、旧键保留」改为「**替换唯一键**」——`002_mvp2.sql` **删除旧 `uk_note_source_url(source_url)`，只留新增 `uk_note_student_url(student_id, source_url)`**；效果：**跨学生同链接各自 201，同学生重复 409**（`student_id` 为空时应用层先查后插兜底）；前提存量 0 行，非空须先查重、插 P1.5 清洗。`spec/mvp2-scope.md` 同步修正：错误码计数改 5 个（12-19 f692d18 再扩为 8 个，见第 10 条）、补越权两行口径（路径指名他人资源 404，码名见第 10 条 / 显式查询他人聚合数据 403 `DASHBOARD_FORBIDDEN`）。T13/T17 及脚注已同步。
10. **错误码最终口径（12-19 陈雪 f692d18，06:32Z）**：公共层新增 **8 个**错误码——12-18 定的 5 个（`ALREADY_APPLIED` 409、`INVALID_STATUS_TRANSITION` 409、`REMINDER_SEND_FAILED` 500、`DASHBOARD_FORBIDDEN` 403、`INVALID_JOB_ID` 400）+ 3 个通用码：`INVALID_ARGUMENT` 400（jobId 缺失、状态值未知、startTime 早于当前、pageSize>100、分区名非法、面经 url 缺失/非法）、`RESOURCE_NOT_FOUND` 404（interviewId/applicationId 不存在或非本人、路径指名他人资源）、`DUPLICATE_RESOURCE` 409（同学生重复发布同一 url 面经）。异常流表消除 7 处「无业务码」；跨学生发布同一链接各自 201、旧全局唯一键已删除；越权路径指名 404 `RESOURCE_NOT_FOUND`、显式查他人聚合 403 `DASHBOARD_FORBIDDEN`；看板写请求 405 由框架默认返回、不新增业务码。T14/T15/T16/T17 实现与验收按此对齐。

**仍待办（5 条，不在 T13–T22 编号内）**

| 编号 | 待办 | 责任人 |
|---|---|---|
| T-6 | 补 `architecture.md` §4.4 状态中英文映射表 | 赵蔚 |
| T-7 | `DONE→ARCHIVED` 语义确认（阻塞 M8 待办判定） | 熊尚华 |
| T-8 | D-8 编号口径（M6 提醒 / M7 面经）自校 | 赵蔚 |
| T-10 | `architecture.md` §4.6 补改期/取消 UPDATE 覆盖描述（D3） | 赵蔚 |
| T-11 | `student_intent` 写入后 `holland_profile` 两列快照注释 | 赵蔚 |

> T-9 已关闭（`INVALID_JOB_ID` 400 定稿；补进 `architecture.md` §4.4 随 T-6 一并做）。
> 陈雪 12-18 晚：五条已记；T-7 等熊尚华，T-10 已让赵蔚 D3 补，其余三条陈雪 D4 校对迁移计划时一起清。

**已知限制（3 条仍有效）**

- L-1 面经正文（`body`）不在 MVP2 范围，MVP3 候选。
- L-2 `JobIdResolver` 依赖 `seed.sql` 行序（job.id = 1/2/3），seed 调整必须同步改映射。
- L-4 `v_dashboard` 扩到 18 列并新增 `reminder` JOIN，大表下会变慢；`note_published_count` 按有 `source_url` 计数，不区分验证状态。
- （L-3 面经幂等键口径已按第 1 条定稿关闭。）

## 五、变更记录

| 日期 | 内容 | 人 |
|---|---|---|
| 2026-12-17 | v0.1 骨架：编号从 T13 起（接 MVP1 T1–T12）；10 个任务位置、负责人、依赖、关键路径 | 贾小舒 |
| 2026-12-18 | v0.2 按 `mvp2-scope.md` 定稿回填 AC 列（12 条）；T13 范围改为「沿用 application/interview/reminder/interview_note，不新建表」；T17 描述改「发布外链+元信息不含正文」、M7-3 幂等键 `(student_id, url)`；D-4/D-5/D-6 挂行；删两条待确认 | 贾小舒 |
| 2026-12-18 | v0.3 按赵蔚 D2 两份文档对账：T13 补齐 M-1/M-2 值域与 NOT NULL、M-3 旧列改名、A-2 13→18 列、P0–P5 阶段与 P5 不可逆点、`interview_note` 零 DDL；T17 记幂等键口径冲突待陈雪定；T16 补 JobIdResolver 启动期失败条件与 400 码名待定；T18a 补 D-4 改期字段复位与取消置 CANCELLED；新增第四节（T-6–T-11、L-1–L-4） | 贾小舒 |
| 2026-12-18 | v0.4 按陈雪 12-18 晚定稿：T20 AC 回填 MVP2-FE-1–FE-4（4 条，超规则上限待陈雪确认是否拆 T20a/T20b）；T13 加唯一键 `uk_note_student_url(student_id, source_url)`（旧 `uk_note_source_url` 保留）；T17 验收标准写幂等由新唯一键保证 + `student_id` 空时先查后插；T16 400 定为 `INVALID_JOB_ID`（MVP2 新码 5 个）；T13 验收加 P5 可执行回滚脚本名；T-9、L-3 关闭，删 T17 口径冲突 | 贾小舒 |
| 2026-12-18 | v0.5 陈雪确认拆 T20：T20 → T20a（FE-1/2/3，3 条）+ T20b（FE-4，1 条，依赖 T20a）；T22 依赖改 T14–T20b；任务总数 12 个（在 PPT 8–12 内）；关键路径改 7 任务 6 跳；第四节第 5 条改「已确认拆分」 | 贾小舒 |
| 2026-12-18 | v0.6 陈雪修正 T20a 依赖：FE-1–3 三页对应 M1/M2/M3 已有端点 → 无后端前置，D2 起可并行（只依赖自身 http.ts）；T20a 依赖列改「无」，T20b 仍依赖 T20a、T22 仍等 T14–T20b；关键路径回落 `T13 → T17 → T18a → T18b → T22`（5 任务 4 跳），次长 `T13 → T14 → T19 → T22`（3 跳）；第四节加第 6 条 | 贾小舒 |
| 2026-12-18 | v0.7 按卢果 AC 回填对齐：T18a 对应 AC 收口为 `MVP2-M6-1`（去掉 M6-2）、T22 写明「全部 MVP2 AC（16 条）」；T13 的 M-2 写明 `reminder.status` 值域 `PENDING/SENT/FAILED/CANCELLED`；第四节加第 7 条（旧 T11–T20 → 定稿 T13–T22 对照；`interview_note` 加 `body` 列不做） | 贾小舒 |
| 2026-12-18 | v0.8 按陈雪 21:49 收口：T22 对应 AC 改为「12 条后端 AC：M4-1–4 / M6-1–3 / M7-1–3 / M8-1–2；FE-1–4 由 T20a/T20b 自验」（撤回 v0.7 的「全部 16 条」）；脚注同步；第 7 条同步；第四节加第 8 条（编号/不加 body/jobId 400/越权不另编 M4-5/T22 绑 12 条） | 贾小舒 |
| 2026-12-19 | v0.9 按陈雪 fc3f51c 修正：`interview_note` 唯一键改「删旧建新」——删 `uk_note_source_url(source_url)`、只留 `uk_note_student_url(student_id, source_url)`；跨学生同链接各自 201、同学生重复 409；存量 0 行前提、非空先查重插 P1.5 清洗；T13/T17/脚注/第 1、8 条同步，第四节加第 9 条；错误码 5 个、越权两行口径已入 spec | 贾小舒 |
| 2026-12-19 | v0.10 按陈雪 f692d18 同步：公共层新增 3 个通用码、MVP2 错误码共 8 个（`INVALID_ARGUMENT` 400 / `RESOURCE_NOT_FOUND` 404 / `DUPLICATE_RESOURCE` 409）；异常流表消除 7 处无业务码；T16 补 404 码名 `RESOURCE_NOT_FOUND`、T17 补 409 码名 `DUPLICATE_RESOURCE`；第 2、8③、9 条补注，第四节加第 10 条 | 贾小舒 |
| 2026-12-19 | v0.11（D3）补验收标准列 10 条「待 D3」：T14–T22 各按 `spec/mvp2-scope.md` 对应 AC 与第五节异常流写全（含正常 / 边界 / 异常与错误码 8 个），T20a/T20b 删「待 D3；」前缀；脚注「待 D3」说明同步为已补齐、仅分支名待回填；T13 验收标准未动 | 贾小舒 |
| 2026-12-20 | v0.12（D3 收尾）回填「分支名」列 12 行：`docs/issue-209-db-migration-002`（T13）/ `feature/issue-210-application-create`（T14）/ `feature/issue-211-application-duplicate-guard`（T15）/ `feature/issue-212-application-status-flow`（T16）/ `feature/issue-213-interview-note-publish`（T17）/ `feature/issue-214-reminder-rule-design`（T18a）/ `feature/issue-215-reminder-scan-send`（T18b）/ `feature/issue-216-dashboard-aggregation`（T19）/ `feature/issue-217-frontend-shell`（T20a）/ `feature/issue-218-frontend-mock-fallback`（T20b）/ `spike/issue-219-idempotency-spike`（T21）/ `test/issue-220-mvp2-tests`（T22）；脚注同步（Issue #209–#220 已建） | 贾小舒 |
| 2026-12-29 | v0.13 排版修正：表格与脚注中的范围写法 `M4-1~4`、`M6-1~3`、`M7-1~3`、`M8-1~2`、`FE-1~4`、`M-1~M-3`、`A-1~A-5`、`T-6~T-11`、`L-1~L-4` 统一改为 `–`（单波浪号被 GitHub GFM 渲染为删除线，导致表格/脚注大面积看似被划掉）；内容与口径无误 | 贾小舒 |
