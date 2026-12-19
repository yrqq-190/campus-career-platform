# MVP2 范围（增量 Spec）

> 状态：D2 定稿（2026-12-18）· 主笔 陈雪 · 校对 贾小舒
> 本文为增量文档，只写 MVP2 相对 MVP1 的新增与变更，不重复 MVP1 已有内容。
> **模块编号以 `spec/module-XX-*.md` 文件名为准**：M4=投递登记、M6=面试提醒、M7=面经外链、M8=看板。
> 引用第 12 周资产：`docs/acceptance/spec-badpoints.md`（4 条坏点）、`docs/acceptance/ai-hallucination-log.md`（5 条幻觉）、`docs/acceptance/mvp1-patch-list.md`（14 条补丁）。

## 一、范围声明

MVP2 范围冻结为 5 块，其余模块不改动：

| 编号 | 范围 | 模块 | 负责人 |
|---|---|---|---|
| S1 | 投递登记与状态流转 | M4 | 卢果、熊尚华 |
| S2 | 面试登记与多级提醒（含定时幂等） | M6 | 熊尚华 |
| S3 | 面经发布（在 interview_note 上补发布端点，不含正文） | M7 | 卢果 |
| S4 | 求职看板分区聚合 | M8 | 熊尚华 |
| S5 | 前端业务页面（网页版） | 前端 | 颜睿卿 |

**不在本期范围**：M1 简历、M2 画像、M3 推荐、M5 模拟面试的后端行为。前端只调用，不改端点。

**硬约束**：MVP1 已判「通过」的 28 条 AC 不得因 MVP2 改动而失效。

## 二、新增 / 变更数据

> 由 T13 迁移任务完成，详见 `docs/architecture/mvp2-migration-plan.md`。**表名沿用现有单数形式，不新建 `applications` / `interview_records` / `posts`。**

| 对象 | 类型 | 变更内容 |
|---|---|---|
| `application` | 沿用 | `status` 值域明确为 `APPLIED / VIEWED / INTERVIEWING / CLOSED`；沿用 `version` 乐观锁与唯一键 `(student_id, job_id)` |
| `interview` | 沿用 | `status` 值域明确为 `SCHEDULED / RESCHEDULED / CANCELLED / ARCHIVED`；取消统一拼写 `CANCELLED`（双 L） |
| `reminder` | 沿用 | `status` 值域扩为 `PENDING / SENT / FAILED / CANCELLED`；沿用唯一键 `(interview_id, node_type)` |
| `interview_note` | 沿用，**替换唯一键** | **删除**旧 `uk_note_source_url(source_url)`，**只留新增** `uk_note_student_url(student_id, source_url)`：跨学生同链接各自 201，同学生重复 409。前提：存量 0 行；若非空需先查重，插 P1.5 清洗 |
| `holland_profile.expected_industry` | 类型变更 | `VARCHAR(128)` → `JSON`，对齐数组契约（MVP1 补丁 P1-06） |
| `student_intent` | 落库 | 意向城市 / 期望行业由内存转持久化 |

## 三、与 MVP1 的交互

| 交互点 | 涉及 MVP1 能力 | 约束 |
|---|---|---|
| 投递登记读取岗位信息 | M3 `JobCatalog` / `GET /api/v1/jobs/recommendations` | 只读，不改 M3 端点 |
| 面经列表复用 | M7 `GET /api/v1/interview-notes` | 沿用分页 `page / pageSize`、筛选 `position / direction / source` |
| 看板聚合 | M4 / M6 / M7 数据 | 只读聚合，不写他模块 |
| 前端页面调用 | M1 / M2 / M3 / M5 | 只调用既有端点 |

公共层复用：`ApiResponse`、`ErrorCode`、`BusinessException`、`GlobalExceptionHandler`、`RequestIdFilter`、`StudentIdentity`（`X-Student-Id`，缺省 `demo-student`）。

**公共层需新增 8 个错误码**（现有枚举 10 个，到 `JOB_LINK_INVALID` 为止）：

| 错误码 | HTTP | 触发 |
|---|---|---|
| `ALREADY_APPLIED` | 409 | 同学生同岗位重复登记 |
| `INVALID_STATUS_TRANSITION` | 409 | 状态流转非法 |
| `REMINDER_SEND_FAILED` | 500 | 提醒重试 3 次仍失败 |
| `DASHBOARD_FORBIDDEN` | 403 | 越权访问他人看板 |
| `INVALID_JOB_ID` | 400 | 投递时 `jobId` 无法解析到 `job(id)`（`JobIdResolver` 失败），不写库 |
| `INVALID_ARGUMENT` | 400 | 通用参数非法：`jobId` 缺失、状态值未知、`startTime` 早于当前、`pageSize > 100`、分区名非法、面经 url 缺失/非法 |
| `RESOURCE_NOT_FOUND` | 404 | 通用资源不存在或非本人：`interviewId` / `applicationId` 不存在、路径指名访问他人资源 |
| `DUPLICATE_RESOURCE` | 409 | 通用重复创建：同学生重复发布同一 url 的面经 |

## 四、状态流转

### 4.1 M4 投递

**存储用英文编码，展示用中文**（因 `application.status` 默认 `APPLIED`，`v_dashboard` 按 `APPLIED` 统计）：

| 编码 | 中文 |
|---|---|
| `APPLIED` | 已投递 |
| `VIEWED` | 已查看 |
| `INTERVIEWING` | 已约面 |
| `CLOSED` | 已结束（终态） |

允许迁移：
- `APPLIED` → `VIEWED` / `INTERVIEWING` / `CLOSED`
- `VIEWED` → `INTERVIEWING` / `CLOSED`（禁 → `APPLIED`）
- `INTERVIEWING` → `CLOSED`（禁 → `APPLIED` / `VIEWED`）
- `CLOSED` 为终态

### 4.2 M6 面试登记与提醒

- 面试状态：`SCHEDULED` → `RESCHEDULED`（改期）/ `CANCELLED`（取消）；结束后 `ARCHIVED`
- 提醒状态：`PENDING` → `SENT`（成功）/ `FAILED`（失败，重试 ≤3 次、间隔 5 分钟）
- **改期或取消时，旧提醒一律置 `CANCELLED`**，`@Scheduled` 扫描直接跳过
- 幂等键：`(interview_id, node_type)`，由唯一约束拦截；**不加 date 维度**

### 4.3 M8 看板分区

- 分区状态：`OK` / `EMPTY`（`data = null`，200）/ `FAILED`（`retryable = true`，200）
- `FAILED` → 重试 → `OK` / `EMPTY` / `FAILED`；`OK`、`EMPTY` 为稳定态
- 分区互相隔离，单分区 `FAILED` 不影响其他分区

## 五、异常流与幂等

> 每条 AC 至少配 1 个异常流。

| 场景 | 预期 | 幂等键 / 说明 |
|---|---|---|
| 重复登记同一岗位 | 409 `ALREADY_APPLIED` | `(student_id, job_id)` 唯一约束 |
| 并发重复登记 | 仅 1 个 201，其余 409 | `application.version` 乐观锁 |
| 非法状态流转（`CLOSED`→`APPLIED`） | 409 `INVALID_STATUS_TRANSITION` | 状态字段不动 |
| jobId 缺失 / 状态值非法 | 400 `INVALID_ARGUMENT` | 不写库 |
| 投递时 jobId 无法解析为 `job(id)` | 400 `INVALID_JOB_ID` | 不写库 |
| 请求未带 `X-Student-Id` 头 | 201，身份回落 `demo-student` | 不报错（MVP1 无登录态约定） |
| 面试登记 startTime 早于当前 | 400 `INVALID_ARGUMENT` | 不写库 |
| 对已取消面试再次 PATCH | 409 `INVALID_STATUS_TRANSITION` | 不重复推送 |
| interviewId 不存在或非本人 | 404 `RESOURCE_NOT_FOUND` | 不暴露存在性 |
| 定时扫描重复执行 | 不重复提醒 | `(interview_id, node_type)` |
| 改期重建提醒节点 | 不撞唯一键：按 `(interview_id, node_type)` **UPDATE 覆盖同一行**，已过期节点置 `CANCELLED`，不删除不重插 | `(interview_id, node_type)` |
| 提醒发送失败 3 次 | 500 `REMINDER_SEND_FAILED` | 只更新状态，不新增行 |
| 发布面经缺 url 或 url 非法 | 400 `INVALID_ARGUMENT` | 不写库 |
| 同学生重复发布同一链接面经 | 409 `DUPLICATE_RESOURCE` | `(student_id, url)` |
| 跨学生发布同一链接面经 | 201，各自新增 1 条 | 旧全局唯一键已删除，互不拦截 |
| 面经列表 `pageSize > 100` | 400 `INVALID_ARGUMENT` | 不查询 |
| 越权访问他人看板 | 403 `DASHBOARD_FORBIDDEN` | 不返回他人数据 |
| 路径指名访问他人资源（`/applications/{id}` 属他人） | 404 `RESOURCE_NOT_FOUND` | 不暴露该资源是否存在 |
| 显式查询他人聚合数据（`/dashboard?studentId=他人`） | 403 `DASHBOARD_FORBIDDEN` | 查询意图明确，不存在存在性泄露问题 |
| 分区名不合法 | 400 `INVALID_ARGUMENT` | 不查询、不写库 |
| 对看板发起写请求 | 405 Method Not Allowed | 由 Spring 框架默认返回，不新增业务码 |

## 六、MVP2 AC 清单

### M4 投递（S1）

| 编号 | 验收标准 | 端点 |
|---|---|---|
| MVP2-M4-1 | Given 岗位存在且该学生未登记，When 登记，Then 201，`status = APPLIED`，有 `applicationId` | `POST /api/v1/applications` |
| MVP2-M4-2 | Given 已登记过同岗位，When 再次登记（含并发），Then 409 `ALREADY_APPLIED`，库中仍 1 条 | 同上 |
| MVP2-M4-3 | Given 状态为 `CLOSED`，When 改为 `APPLIED`，Then 409 `INVALID_STATUS_TRANSITION`，状态不变 | `PATCH /api/v1/applications/{applicationId}` |
| MVP2-M4-4 | Given 状态 `APPLIED`，When 改为 `INTERVIEWING` 再改 `CLOSED`，Then 均 200 且 `updatedAt` 变化 | 同上 |

### M6 面试提醒（S2）

| 编号 | 验收标准 | 端点 / 触发 |
|---|---|---|
| MVP2-M6-1 | Given 合法请求，When 登记面试，Then 201 且生成 5 条提醒（D3/D1/H2_DEPARTURE/M30/POST_REVIEW），`departureTime` 缺失时按 `startTime-2h` 倒推并返 `baselineFallback = true` | `POST /api/v1/interviews` |
| MVP2-M6-2 | Given 提醒到期，When 定时扫描，Then 发送成功置 `SENT`；失败置 `FAILED` 并重试 ≤3 次，仍失败记 `REMINDER_SEND_FAILED` | `@Scheduled` |
| MVP2-M6-3 | Given 同一 `(interview_id, node_type)` 已发送，When 再次扫描，Then 不重复发送，提醒记录仍 1 条 | `@Scheduled` |

### M7 面经（S3）

| 编号 | 验收标准 | 端点 |
|---|---|---|
| MVP2-M7-1 | Given 合法 url 与元信息（公司 / 岗位 / 方向，**不含正文**），When 发布，Then 201，`interview_note` 新增 1 条且 `isDemo = false` | `POST /api/v1/interview-notes` |
| MVP2-M7-2 | Given 多条面经，When 分页筛选，Then 返回 `page / pageSize` 分页与 `position / direction / source` 筛选结果；失效外链标 `INVALID` 并给 `retryUrl` | `GET /api/v1/interview-notes` |
| MVP2-M7-3 | Given 同学生已发布过同一 url，When 再发布，Then 409，不新增记录；幂等由 T13 新增的 `uk_note_student_url(student_id, source_url)` 保证（`student_id` 为空时由应用层先查后插兜底） | `POST /api/v1/interview-notes` |

### M8 看板（S4）

| 编号 | 验收标准 | 端点 |
|---|---|---|
| MVP2-M8-1 | Given 四个分区数据源正常/为空/失败，When 读看板，Then 分区分别返回 `OK` / `EMPTY` / `FAILED`，`FAILED` 带 `retryable = true`，单分区失败不影响其他分区 | `GET /api/v1/dashboard` |
| MVP2-M8-2 | Given 越权访问、分区名非法、对看板发写请求，Then 分别 403 `DASHBOARD_FORBIDDEN` / 400 / 405，均不改数据 | 同上 |

### 6.5 前端（MVP2-FE）

| 编号 | 验收标准 | 依赖 |
|---|---|---|
| MVP2-FE-1 | Given 干净环境，When `npm run dev`，Then 7 条路由（`/resume`、`/profile`、`/jobs`、`/interview`、`/applications`、`/posts`、`/dashboard`）全部可达且无白屏 | T20 |
| MVP2-FE-2 | Given 任意页面，When 发起请求，Then 统一走 `src/api/http.ts`，自动带 `X-Student-Id`；网络错误、4xx、5xx 三态均有可见提示 | T20 |
| MVP2-FE-3 | Given 后端可用，When 打开简历 / 画像 / 推荐三页，Then 展示真实接口数据（简历技能列表、六维雷达图、岗位卡片含命中理由与失效外链降级） | T20 |
| MVP2-FE-4 | Given 投递 / 面经 / 看板三页后端未实现，Then 页面可用但**必须显示「演示数据」角标**，且不得在文档中冒充实测截图 | T20 |

## 七、已知限制（不阻塞 MVP2）

1. **jobId 映射**：接口层用字符串 `J001`（`JobCatalog` 内存常量），库里 `application.job_id` 是 `BIGINT` 指向 `job(id)`，`db/seed.sql` 的 job 无编码列。
   - 内存 profile：直接用 `JobCatalog`，无映射问题。
   - mysql profile：M4 服务层维护 `JobIdResolver`，启动时按 `job` 表行序建立 `J001→1 / J002→2 / J003→3` 静态映射；解析失败返回 400 且不写库。
   - 依赖 seed 顺序属已知脆弱点，MVP3 增加 `job.code` 列后移除该映射。
2. **意向双写**：`student_intent` 为**唯一写入源**；写入时在同一事务内刷新 `holland_profile.intent_cities` / `expected_industry` 两列**快照**，读路径仍从 `holland_profile` 读，保证 MVP1 已验收的 M2 画像行为不变。
3. **`expected_industry`**：现为 `VARCHAR(128)`，与数组写入契约冲突，T13 一并改 `JSON`。
4. **面经正文**：MVP2 不做正文（`module-07` NFR-4 禁止），若后续要加，须先改三处契约（`module-07` NFR-4、`mvp1-scope` M7 条目、`architecture` 4.7），列为 MVP3 候选。
5. **无登录态**：身份靠 `X-Student-Id`，缺省回落 `demo-student`；越权 403 仅在显式传他人学号时触发。

## 八、资产复用

| 来源 | 复用方式 |
|---|---|
| 坏点「意向写入无端点」 | T13 的 `student_intent` 落库解决 |
| 坏点「`expected_industry` 口径不一」 | T13 改 `JSON` |
| 坏点「状态中英文混用」 | 本文 4.1 明确「存储英文、展示中文」 |
| 补丁 P1-09「缺端到端 500 证据」 | MVP2 任务验收标准要求附失败路径测试 |
| 幻觉黑名单 5 条 | 已写入 `CLAUDE.md` 第五节 |

## 九、AC 编号规则

MVP1 已用 `M1-AC-1 … M8-AC-7`（54 条），MVP2 一律用 `MVP2-模块-序号`，禁止与 MVP1 重号：

`MVP2-M4-*`（投递）、`MVP2-M6-*`（面试提醒）、`MVP2-M7-*`（面经）、`MVP2-M8-*`（看板）、`MVP2-FE-*`（前端）
