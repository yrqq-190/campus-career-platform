# MVP2 数据库迁移计划（M4 / M6 / M7 / M8）

> 主笔：赵蔚 · 第 13 周 D2（2026-12-18）
> 锚点：`main` @ `d35c059142f4be021c99e714a9a2d8e389d11a28`（2026-12-17 15:42:38 +0000）
> 上游依据：`docs/architecture/T13-数据库增量变更清单-赵蔚.md` + `spec/mvp2-scope.md` + 陈雪 2026-12-18 裁定（D-4 / D-5 / D-6 / D-7）与最终定稿（`interview_note` 唯一键替换），错误码数量按 `spec/mvp2-scope.md` @ `e6d62c8` 校准为 8 个
> 本文范围：**§1 变更项、§2 迁移步骤（D2 交付）+ §3 回滚脚本、§4 旧数据兼容、§5 MVP1 回归清单（D3 补齐）**。
> 本文只写计划，**不执行任何 DDL，不改 `db/schema.sql`，不改 `src/`**。

## 目录

| 章节 | 内容 | 状态 |
|---|---|---|
| §1 | 变更项（M-1～M-4、A-1～A-5、D-4～D-6 落地、8 个错误码） | 本次交付 |
| §2 | 迁移步骤（P0～P5 分阶段） | 本次交付 |
| §3 | 回滚脚本（8 个脚本正文 + 执行顺序 + P5 专用回滚） | D3 交付 |
| §4 | 旧数据兼容（存量核实 + 查重 / P1.5 清洗 SOP） | D3 交付 |
| §5 | MVP1 回归清单（28 条 AC 逐条命令） | D3 交付 |

---

## §1 变更项

### 1.1 变更总览

| 编号 | 对象 | 变更类型 | 目标状态 | 可逆性 | 执行阶段 |
|---|---|---|---|---|---|
| M-1 | `interview.status` | 列定义 + 数据回填 | 值域 `SCHEDULED / RESCHEDULED / CANCELLED / ARCHIVED`，`NOT NULL DEFAULT 'SCHEDULED'` | 可逆（需反向映射脚本） | P1 改列 / P2 回填 |
| M-2 | `reminder.status` | 列定义 | 值域 `PENDING / SENT / FAILED / CANCELLED`，`NOT NULL DEFAULT 'PENDING'` | 可逆 | P1 |
| M-3 | `holland_profile.expected_industry` | 列增删 + 数据转换 | `VARCHAR(128)` → `JSON NULL` | 分阶段可逆，P5 后不可逆 | P1 / P2 / P5 |
| M-4 | `interview_note` 唯一键 | 删旧 UK + 加新 UK | 删 `uk_note_source_url`，只留 `uk_note_student_url (student_id, source_url)`；跨学生同链接各自 201，同学生重复同链接 409 | 可逆（反向重建旧 UK） | P1 |
| A-1 | 新表 `student_intent` | 建表（含 UK + FK） | 意向城市 / 期望行业落库 | 可逆（`DROP TABLE`） | P1 |
| A-2 | 视图 `v_dashboard` | 整段替换（13 列 → 18 列） | 补 5 个聚合列 + 1 个 `reminder` JOIN | 可逆（用原定义覆盖） | P1 |
| A-3 | `application` 索引 | 加索引 | `idx_app_status (status)` | 可逆 | P1 |
| A-4 | `interview` 索引 | 加索引 | `idx_interview_status (status)` | 可逆 | P1 |
| A-5 | `reminder` 索引 | 加索引 | `idx_reminder_due (status, remind_at)` | 可逆 | P1 |
| D-4 | 提醒改期语义 | 无 DDL，代码侧 `UPDATE` 覆盖 | 同键行就地更新，过期节点置 `CANCELLED` | 不涉及结构 | P4 |
| D-5 | 岗位编码映射 | 无 DDL，新增 `JobIdResolver` | `J001→1 / J002→2 / J003→3` 静态映射，解析失败返 400 不写库 | 不涉及结构 | P4 |
| D-6 | 意向写入源 | 无 DDL（依赖 A-1 + M-3） | `student_intent` 唯一写入源，同事务刷新画像两列快照 | 不涉及结构 | P4 |

**本次迁移不涉及的表**：`student`、`resume`、`job`、`mock_interview`、`holland_question`、`holland_answer` 等其余表均无任何 DDL。`job` 表不加 `job_code` 列、`db/seed.sql` 一行不改，该约束由 D-5 裁定确立，并与 `spec/mvp2-scope.md` §二第 26 行「不新建表」同向。

### 1.2 M-1 `interview.status` 值域收敛

| 项 | 内容 |
|---|---|
| 现状 | 列注释为 `CANCELED`（单 L）+ `DONE`；`status VARCHAR(16) DEFAULT 'SCHEDULED'`，**可空** |
| 目标 | `CANCELLED`（双 L）；`DONE` 并入 `ARCHIVED`；值域 `SCHEDULED / RESCHEDULED / CANCELLED / ARCHIVED`；改 `NOT NULL` |
| 依据 | `spec/mvp2-scope.md` §二第 31 行、§4.2 第 82 行 |
| 变更动作 | P1 改列定义（`MODIFY COLUMN`）；P2 两条反向 `UPDATE` 回填存量 |
| 存量影响 | MVP1 无任何代码写该表、`seed.sql` 无插入行 → 生产与演示环境预期 0 行；手工造数环境由 P2 覆盖 |

```sql
-- P1
ALTER TABLE interview
  MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED'
  COMMENT 'SCHEDULED/RESCHEDULED/CANCELLED/ARCHIVED（MVP2 统一双 L；DONE 并入 ARCHIVED）';
```

> 注意：`schema.sql` 内部自相矛盾——`interview.status` 用单 L，`mock_interview.status` 用双 L（代码 `MockInterviewSession.STATUS_CANCELLED` 也是双 L）。本次只改 `interview`，`mock_interview` 不动。
> 遗留：`DONE → ARCHIVED` 的语义等价性仍待熊尚华确认（T13 清单 T-7），**不阻塞 P1/P2**（存量 0 行），但阻塞 M8 待办判定口径。

### 1.3 M-2 `reminder.status` 值域扩展

| 项 | 内容 |
|---|---|
| 现状 | 值域 `PENDING / SENT / FAILED`，`status VARCHAR(16) DEFAULT 'PENDING'`，**可空** |
| 目标 | 追加 `CANCELLED`；改 `NOT NULL`；供 D-4 的「过期节点置 `CANCELLED`」使用 |
| 依据 | `spec/mvp2-scope.md` §二第 32 行、§4.2 第 84 行 |
| 变更动作 | P1 改列定义；**P2 无数据回填**（现有三个值均落在目标值域内，属于纯扩展） |

```sql
-- P1
ALTER TABLE reminder
  MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
  COMMENT 'PENDING/SENT/FAILED/CANCELLED（改期或取消时旧节点置 CANCELLED）';
```

> 与 D-4 的耦合：`CANCELLED` 是 D-4「不删行、不重插」的前提。若值域不加这个值，改期只能走删行重插，会丢 `retry_count` 与失败历史。

### 1.4 M-3 `expected_industry` 由 `VARCHAR(128)` 改为 `JSON`

四步走，跨三个阶段，**旧列全程保留到最后一步**：

| 步骤 | 阶段 | 动作 | 说明 |
|---|---|---|---|
| 1 | P1 | `RENAME COLUMN expected_industry TO expected_industry_v1` | 先把旧列挪开名，避免与新列同名冲突 |
| 2 | P1 | `ADD COLUMN expected_industry JSON NULL ... AFTER intent_cities` | 新列可空、无默认值（MySQL 8.0 JSON 不支持字面量默认） |
| 3 | P2 | `UPDATE ... SET expected_industry = JSON_ARRAY(...)` | 由 `expected_industry_v1` 转数组 |
| 4 | P5 | `DROP COLUMN expected_industry_v1` | **不可逆点**，单独评审后执行 |

```sql
-- P1（步骤 1、2）
ALTER TABLE holland_profile RENAME COLUMN expected_industry TO expected_industry_v1;
ALTER TABLE holland_profile ADD COLUMN expected_industry JSON NULL
  COMMENT '期望行业（数组，与 intent_cities 同构；快照列，唯一写入源为 student_intent）'
  AFTER intent_cities;
```

| 项 | 内容 |
|---|---|
| 依据 | `spec/mvp2-scope.md` §二第 34 行、§七第 171 行；`docs/architecture.md` 第 449 行；补丁 P1-06 / Issue #175 |
| 动机 | 与 `intent_cities` / `recommend_dirs` / `skill_gaps` 三列同构；D-6 的快照写入必须是数组，`VARCHAR(128)` 会截断 |
| 存量影响 | MVP1 画像由内存仓储生成，库内预期 0 行；手工造数环境按 §2.4 转换 |
| 不可逆性 | JSON → VARCHAR 只能留首段，数组信息丢失。故 P5 删旧列必须排在最后，且需观察窗口 |
| 连带动作 | 列注释写入「快照、非实时、唯一写入源为 `student_intent`」（T13 清单 T-11），随 P1 一并生效 |

### 1.5 A-1 新表 `student_intent`

| 项 | 内容 |
|---|---|
| 目的 | 意向城市 / 期望行业从内存 `InMemoryStudentIntentRepository` 落库 |
| 依据 | `spec/mvp2-scope.md` §二第 35 行；`docs/architecture.md` 第 448 行「意向表留到 MVP2（Issue #142）」 |
| 约束 | `uk_student_intent_student (student_id)` 保证一人一行；FK → `student(id)`；两列 JSON 可空 |

```sql
-- P1
CREATE TABLE IF NOT EXISTS student_intent (
  id          BIGINT   NOT NULL AUTO_INCREMENT,
  student_id  BIGINT   NOT NULL,
  cities      JSON     NULL COMMENT '意向城市数组，原样保存（FR-6 不归一化）',
  industries  JSON     NULL COMMENT '期望行业数组，原样保存',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_intent_student (student_id),
  CONSTRAINT fk_student_intent_student FOREIGN KEY (student_id) REFERENCES student (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生求职意向（M2 4.2.7 落库）';
```

> 写入约定（供 P4 使用，本期不写代码）：`INSERT ... ON DUPLICATE KEY UPDATE` 依赖 `uk_student_intent_student` 做 UPSERT；空数组写 `[]` 不写 `NULL`（MySQL JSON 无默认值）。
> 建表顺序：必须排在 `student` 之后（FK 依赖），P1 内部步骤顺序见 §2.3。

### 1.6 A-2 `v_dashboard` 扩列（13 列 → 18 列）

| 项 | 内容 |
|---|---|
| 变更方式 | `CREATE OR REPLACE VIEW` 整段替换，保留 MVP1 原有 13 列的名称与顺序 |
| 新增列 | `application_viewed_count` / `application_interviewing_count` / `application_closed_count` / `reminder_pending_count` / `note_published_count` |
| 新增 JOIN | `LEFT JOIN reminder rm ON rm.interview_id = i.id` |
| 依据 | `spec/mvp2-scope.md` §4.3；MVP2-M8-1 |
| 防扇出 | 全部沿用 `COUNT(DISTINCT ...)`，新增的 `reminder` JOIN 不改变既有计数 |

```sql
-- P1（整段替换，可重复执行）
CREATE OR REPLACE VIEW v_dashboard AS
SELECT
  s.id                                                                AS student_id,
  s.student_no,
  s.name,
  r.confirm_status                                                    AS resume_status,
  r.parsed_at                                                         AS resume_parsed_at,
  h.top_dimension                                                     AS holland_top,
  h.skill_missing                                                     AS holland_skill_missing,
  h.generated_at                                                      AS profile_generated_at,
  COUNT(DISTINCT a.id)                                                AS application_count,
  COUNT(DISTINCT CASE WHEN a.status = 'APPLIED' THEN a.id END)        AS application_applied_count,
  COUNT(DISTINCT CASE WHEN a.status = 'VIEWED' THEN a.id END)         AS application_viewed_count,
  COUNT(DISTINCT CASE WHEN a.status = 'INTERVIEWING' THEN a.id END)   AS application_interviewing_count,
  COUNT(DISTINCT CASE WHEN a.status = 'CLOSED' THEN a.id END)         AS application_closed_count,
  COUNT(DISTINCT i.id)                                                AS interview_count,
  COUNT(DISTINCT CASE WHEN i.status = 'SCHEDULED' THEN i.id END)      AS interview_upcoming_count,
  COUNT(DISTINCT CASE WHEN rm.status = 'PENDING' THEN rm.id END)      AS reminder_pending_count,
  COUNT(DISTINCT n.id)                                                AS note_count,
  COUNT(DISTINCT CASE WHEN n.source_url IS NOT NULL THEN n.id END)    AS note_published_count
FROM student s
LEFT JOIN resume          r ON r.student_id = s.id
LEFT JOIN holland_profile h ON h.student_id = s.id
LEFT JOIN application     a ON a.student_id = s.id
LEFT JOIN interview       i ON i.student_id = s.id
LEFT JOIN reminder        rm ON rm.interview_id = i.id
LEFT JOIN interview_note  n ON n.student_id = s.id
GROUP BY s.id, s.student_no, s.name,
         r.confirm_status, r.parsed_at,
         h.top_dimension, h.skill_missing, h.generated_at;
```

> 为什么放在 P1 而不是 P4（已确认）：视图替换完全不碰数据、可逆（用原定义覆盖即可），且提前换掉才能让 P3 校验覆盖到视图列数。新增的 5 个计数在 M4/M6 数据写入前恒为 0，不影响任何现有读者（MVP1 无代码读该视图）。
> `CREATE OR REPLACE VIEW` 本身幂等，不需要守卫。

### 1.7 A-3 / A-4 / A-5 三组索引

| 编号 | 表 | 索引 | 列 | 服务的查询 |
|---|---|---|---|---|
| A-3 | `application` | `idx_app_status` | `(status)` | S4 按状态分区统计；现有索引只有 `idx_app_job` |
| A-4 | `interview` | `idx_interview_status` | `(status)` | S2 取消/归档后的扫描过滤、S4 待办判定 |
| A-5 | `reminder` | `idx_reminder_due` | `(status, remind_at)` | S2 `@Scheduled` 扫描到期节点；现有 UK `(interview_id, node_type)` 不覆盖按时间扫描 |

```sql
-- P1（三条，均需守卫，见 §2.3）
ALTER TABLE application ADD KEY idx_app_status (status);
ALTER TABLE interview   ADD KEY idx_interview_status (status);
ALTER TABLE reminder    ADD KEY idx_reminder_due (status, remind_at);
```

> 本次只把这些索引编进计划，**D2 不执行**；真正落地在 D3 评审后的迁移窗口。

### 1.8 D-4 / D-5 / D-6 落地（均无 DDL）

| 编号 | 落地内容 | 对迁移的依赖 | 生效阶段 |
|---|---|---|---|
| D-4 | 改期按 `(interview_id, node_type)` 就地 `UPDATE`：更新 `remind_at`、`status` 回 `PENDING`、`retry_count` 归零、清空 `sent_at` 与 `fail_reason`；已过期未发送节点置 `CANCELLED`；取消面试时五节点全置 `CANCELLED`，**不删行、不重插** | 依赖 M-2 的 `CANCELLED` 值域；UK `uk_reminder_interview_node` 不变 | P4 |
| D-5 | 新增 `JobIdResolver`：启动时按 `job` 表行序建 `J001→1 / J002→2 / J003→3` 静态映射，运行期只读；解析失败返 `400`（`INVALID_JOB_ID`）且 `application` 不落行 | 不依赖任何 DDL；`job` 表零改动，不加 `job_code` 列、不改 seed | P4 |
| D-6 | `student_intent` 为唯一写入源；写入时同一事务内 `UPSERT student_intent` → `UPDATE holland_profile` 两列快照 → 提交；读路径 4.2.4 仍读 `holland_profile`，不变 | 依赖 A-1（表存在）+ M-3（快照必须是 JSON 数组） | P4 |

**D-5 的启动期约束（写进实现口径，不在本文实现）**：`job` 表行数与映射表长度不一致时**启动失败**，不做静默兜底——快速失败优于把投递记到错误岗位。该依赖已登记为 T13 清单 L-2。

**D-6 的迁移含义**：M-3 不是可选优化项。若 `expected_industry` 仍是 `VARCHAR(128)`，D-6 的快照写入会被截断或直接报错，因此 **M-3 与 A-1 必须在 P4 之前完成**（P1/P2 已覆盖）。

> D-5 的「岗位不存在」业务码已定为 `INVALID_JOB_ID`（400），见 §1.10 错误码清单（T13 清单 T-9 随之关闭）。

### 1.9 M-4 `interview_note` 唯一键替换（陈雪定稿）

陈雪 2026-12-18 最终定稿（截图确认）：**删旧键 `uk_note_source_url`，只留新键 `uk_note_student_url (student_id, source_url)`**。`interview_note` 由 D1 的「零结构变更」改为「替换唯一键」。

| 项 | 内容 |
|---|---|
| 变更动作 | `DROP INDEX uk_note_source_url` + `ADD UNIQUE KEY uk_note_student_url (student_id, source_url)`，两步 |
| 判重口径 | 跨学生同链接各自 `201`；同学生重复同链接 `409 DUPLICATE_RESOURCE`（spec `e6d62c8` 新增通用码，§五异常流同步） |
| 前提 | 存量 0 行，删旧键无风险；**非空需先查重，否则插 P1.5 清洗** |
| `student_id` 非空保障 | 由 `X-Student-Id` 头兜底为 `demo-student`，恒非空，新键 `(student_id, source_url)` 有效 |

不加 `body` 列的结论不变：MVP2 面经只做「发布外链」，正文能力列入 MVP3。M7 端点 `POST /api/v1/interview-notes`（T13 清单 A-6）复用现有列 `source_url / title / company / position / direction / source / tags / is_demo`，判重改用新键 `uk_note_student_url`。**端点属代码交付，不属迁移。**

索引不变：现有 `idx_note_status` / `idx_note_company` / `idx_note_probe` / `idx_note_direction` 已覆盖 M7 筛选场景，不增删。

连带效果：原判定「需放开 NFR-4 正文禁令」的契约修改阻塞（T13 清单 T-5）已解除，`spec/module-07`、`docs/architecture.md` §4.7、`db/README.md` 第 38 行**均无需修改**。

```sql
-- P1（M-4，两步，均需守卫）
ALTER TABLE interview_note DROP INDEX uk_note_source_url;
ALTER TABLE interview_note ADD UNIQUE KEY uk_note_student_url (student_id, source_url);
```

> **删旧键前提（硬性）**：`uk_note_source_url` 是单列 UK，删旧键后同 URL 可被不同学生各发一次，语义从「全库唯一」变为「学生内唯一」。因此 P0 必须确认 `interview_note` 存量 0 行；非空则先查重（`SELECT source_url, COUNT(*) FROM interview_note GROUP BY source_url HAVING COUNT(*) > 1`），有重复则插 P1.5 清洗后再执行。
> **回滚**：`DROP INDEX uk_note_student_url` + `ADD UNIQUE KEY uk_note_source_url (source_url)` 反向重建；回滚前需确认无「跨学生同 URL」数据，否则旧单列 UK 会冲突。

### 1.10 MVP2 新增错误码（8 个）

陈雪定稿先补 5 个，`spec/mvp2-scope.md` @ `e6d62c8` 再补 3 个通用码，合计 8 个，供 M4 / M6 / M7 / M8 各端点统一引用，避免各实现自造：

| 错误码 | HTTP | 触发场景 | 数据影响 | 归属模块 |
|---|---|---|---|---|
| `INVALID_JOB_ID` | 400 | `JobIdResolver` 解析失败（如 `J009` 不在映射表） | 不写 `application`，不落任何行 | M4 / D-5 |
| `ALREADY_APPLIED` | 409 | 同学生重复投递同岗位，撞 `uk_app_student_job` | 不新增投递行，原行不变 | M4 |
| `INVALID_STATUS_TRANSITION` | 409 | 状态机非法跃迁（如 `CLOSED` → `APPLIED`） | 状态不变，不写库 | M4 / M6 |
| `DASHBOARD_FORBIDDEN` | 403 | 越权访问他人看板数据 | 只读拦截，无副作用 | M8 |
| `REMINDER_SEND_FAILED` | 500 | 提醒投递通道失败且重试耗尽 | `reminder.status` 置 `FAILED`，记 `fail_reason`，`retry_count` 递增 | M6 |
| `INVALID_ARGUMENT` | 400 | 通用参数非法：`jobId` 缺失、状态值未知、`startTime` 早于当前、`pageSize > 100`、分区名非法、面经 `url` 缺失/非法 | 不写库、不查询 | M4 / M6 / M7 / M8 |
| `RESOURCE_NOT_FOUND` | 404 | 通用资源不存在或非本人：`interviewId` / `applicationId` 不存在、路径指名访问他人资源 | 只读拦截，不暴露存在性 | M4 / M6 |
| `DUPLICATE_RESOURCE` | 409 | 通用重复创建：同学生重复发布同一 `url` 的面经 | 不新增面经行 | M7 |

> 其中 `INVALID_JOB_ID` 即 T13 清单 T-9 待定的「400 业务码名」，本次定稿关闭该待办。`ALREADY_APPLIED` 与 `architecture.md` §4.4、ADR-001 保持一致，非新增口径。
> 后 3 个（`INVALID_ARGUMENT` / `RESOURCE_NOT_FOUND` / `DUPLICATE_RESOURCE`）来源为 `spec/mvp2-scope.md` @ `e6d62c8` §三「公共层需新增 8 个错误码」，不是迁移引入的新口径；它们只影响端点行为，不影响任何 DDL。

### 1.11 §1 范围声明

- 不含 M1 简历上传、M2 问卷计分、M3 推荐、M5 模拟面试的变更（`spec/mvp2-scope.md` §一第 20 行明确不在本期范围）；
- 不含 `db/schema.sql` 基线回写——那是迁移执行并稳定后的动作，留到 D3 定；
- 回滚脚本、旧数据兼容、MVP1 回归清单 → **D3 交付**，已补齐于 §3 / §4 / §5；
- 本文任何 SQL 均为计划草案，**D2 不执行**。

---

## §2 迁移步骤

### 2.1 阶段划分与原则

| 阶段 | 名称 | 内容 | 可逆性 | 出口闸门 |
|---|---|---|---|---|
| P0 | 前置检查 | 版本/锚点核对、计数基线、依赖表确认、`interview_note` 查重 | — | 基线数已记录 |
| P1 | 建表 / 加列 / 加索引 / 换唯一键 | A-1、A-2、A-3、A-4、A-5、M-1 改列、M-2 改列、M-3 步骤 1–2、M-4 换 UK | 完全可逆 | 结构校验通过 |
| P2 | 数据回填 | M-1 两条值域 `UPDATE`、M-3 步骤 3 类型转换 | 可逆（需反向映射） | 回填计数符合预期 |
| P3 | 校验闸门 | 10 条只读校验 SQL，全绿才放行 | — | 任一不符即停止 |
| P4 | 切读 | M4/M6/M7/M8 上线、D-4/D-5/D-6 生效 | 代码可回退，结构不变 | 端点冒烟通过 |
| P5 | 不可逆点 | M-3 步骤 4：`DROP COLUMN expected_industry_v1` | **不可逆** | 评审签字 + 观察窗口无异常 |

三条硬原则：

1. **可逆操作前置，不可逆点压最后**——P5 之前任何一步失败，都能只靠结构回退回到 P0 状态；
2. **每阶段独立闸门**——上一阶段校验不过，不进下一阶段，不带病推进；
3. **`ALTER TABLE` 不幂等**——`schema.sql` 的 `IF NOT EXISTS` 只保证建表幂等，`ADD COLUMN` / `ADD KEY` / `DROP INDEX` 重复执行会报 `Duplicate column` / `Duplicate key name` / `check that it exists`，故 P1 的每个变更都必须带 `information_schema` 守卫。

### 2.2 P0 前置检查

| # | 检查项 | 通过标准 |
|---|---|---|
| P0-1 | 代码版本 | 部署包对应 commit 为 `d35c059` 或其后续，且已确认无 MVP2 写路径提前上线 |
| P0-2 | 表存在性 | 13 张表 + `v_dashboard` 齐全（`information_schema.TABLES`） |
| P0-3 | 基线计数 | 记录 `interview` / `reminder` / `application` / `holland_profile` / `interview_note` 当前行数，供 P3 对照 |
| P0-4 | 存量值域 | `SELECT status, COUNT(*) FROM interview GROUP BY status;` 记录实际分布（预期为空） |
| P0-5 | 依赖表 | `student` 表存在且非空（A-1 的 FK 依赖） |
| P0-6 | 字符集/引擎 | 目标表均为 InnoDB + `utf8mb4`（`student_intent` 需与之对齐） |
| P0-7 | 备份 | 迁移前快照已完成（脚本与验收标准见 D3 §3） |
| P0-8 | `interview_note` 查重（M-4 前提） | `SELECT COUNT(*) FROM interview_note;` 预期 `0`；非空则 `SELECT source_url, COUNT(*) FROM interview_note GROUP BY source_url HAVING COUNT(*) > 1;` 必须无重复，有重复先插 P1.5 清洗 |

### 2.3 P1 结构建立（全部可逆）

执行顺序有硬依赖，**不可打乱**：

| 步骤 | 对象 | 操作 | 幂等守卫 |
|---|---|---|---|
| P1-1 | `holland_profile` | `RENAME COLUMN expected_industry TO expected_industry_v1` | 列 `expected_industry_v1` 已存在则跳过 |
| P1-2 | `holland_profile` | `ADD COLUMN expected_industry JSON NULL ... AFTER intent_cities` | 列 `expected_industry` 已是 json 则跳过 |
| P1-3 | `student_intent` | `CREATE TABLE IF NOT EXISTS ...` | 建表语句自带 `IF NOT EXISTS` |
| P1-4 | `interview` | `MODIFY COLUMN status ... NOT NULL DEFAULT 'SCHEDULED'` | 查 `IS_NULLABLE` + `COLUMN_COMMENT`，已是目标态则跳过 |
| P1-5 | `reminder` | `MODIFY COLUMN status ... NOT NULL DEFAULT 'PENDING'` | 同上 |
| P1-6 | 三张表 | `ADD KEY` ×3（A-3 / A-4 / A-5） | 查 `STATISTICS.INDEX_NAME`，存在则跳过 |
| P1-7 | `v_dashboard` | `CREATE OR REPLACE VIEW`（18 列） | 语句本身幂等 |
| P1-8 | `interview_note` | `DROP INDEX uk_note_source_url`（M-4 步骤 1） | 查 `STATISTICS.INDEX_NAME='uk_note_source_url'`，不存在则跳过 |
| P1-9 | `interview_note` | `ADD UNIQUE KEY uk_note_student_url (student_id, source_url)`（M-4 步骤 2） | 查 `STATISTICS.INDEX_NAME='uk_note_student_url'`，存在则跳过 |

**为什么先 RENAME 再 ADD**：新列与旧列同名，MySQL 不允许同表同名列并存，必须先把旧列改名腾出位置。这也是 M-3 能分阶段回滚的关键——旧数据始终在 `expected_industry_v1` 里。

**为什么 P1-4 / P1-5 先收紧 `NOT NULL`、再在 P2 回填**（已确认）：`MODIFY` 只改类型/可空/默认值，不做数据校验；若先回填再改列，中间会出现「列可空但值已规范」的不一致窗口，反而更难回滚。该顺序的**前提是存量 0 行**——本环境 MVP1 无写该两表的代码、`seed.sql` 无插入行，`NOT NULL` 不会因存量 `NULL` 失败。

**触发条件一（硬性，针对 P1-4 / P1-5）**：若 P0-4 的基线发现 `status IS NULL` 的行，**必须在 P1-4 / P1-5 之前插入清洗步骤**，不允许直接执行收紧：

```sql
-- P1.5-a 清洗（仅在 P0-4 发现存量 NULL 时执行，否则跳过）
UPDATE interview SET status = 'SCHEDULED' WHERE status IS NULL;
UPDATE reminder  SET status = 'PENDING'   WHERE status IS NULL;
```

**触发条件二（硬性，针对 P1-8 / P1-9，M-4）**：若 P0-8 发现 `interview_note` 存量非空且存在同 `source_url` 重复行，**必须先插 P1.5-b 查重清洗**，否则删旧键后语义改变、加新键也可能与预期不符：

```sql
-- P1.5-b 查重（仅在 P0-8 发现 interview_note 非空时执行，否则跳过）
-- 1) 列出同 URL 重复行，人工确认保留哪条
SELECT source_url, COUNT(*) AS cnt FROM interview_note GROUP BY source_url HAVING COUNT(*) > 1;
-- 2) 确认后删除重复行（示例：保留每组最小 id），由评审确认后再执行
DELETE n1 FROM interview_note n1
  JOIN interview_note n2
    ON n1.source_url = n2.source_url AND n1.id > n2.id;
```

> 存量 0 行时（本环境预期），P1.5-a / P1.5-b 均跳过，直接执行 P1-1～P1-9。

守卫模板（P1 的各类变更复用同一模式，避免逐条手写）：

```sql
-- 通用守卫模式：条件不满足时执行 'DO 0'（空操作），可整段重复执行
SET @sql := IF(<条件>, '<DDL>', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 示例：A-3 索引守卫
SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'application'
                   AND INDEX_NAME = 'idx_app_status');
SET @sql := IF(@has_idx = 0,
               'ALTER TABLE application ADD KEY idx_app_status (status)',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 示例：M-4 删旧 UK 守卫（存在才删，不存在则空操作）
SET @has_old := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'interview_note'
                   AND INDEX_NAME = 'uk_note_source_url');
SET @sql := IF(@has_old > 0,
               'ALTER TABLE interview_note DROP INDEX uk_note_source_url',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
```

### 2.4 P2 数据回填

| 步骤 | 对象 | 语句 | 预期影响行数 |
|---|---|---|---|
| P2-1 | `interview` | `UPDATE ... SET status='CANCELLED' WHERE status='CANCELED'` | 0（P0-4 基线） |
| P2-2 | `interview` | `UPDATE ... SET status='ARCHIVED' WHERE status='DONE'` | 0（P0-4 基线） |
| P2-3 | `holland_profile` | 由 `expected_industry_v1` 转 `JSON_ARRAY` | 0（MVP1 内存画像，库内无行） |
| — | `reminder` | **无回填**：`PENDING / SENT / FAILED` 已全部落在目标值域内 | — |
| — | `student_intent` | **无回填**：新表空表起步，意向数据由 P4 的写入路径产生 | — |
| — | `interview_note` | **无回填**：M-4 只换唯一键，不动数据行（查重清洗属 P1.5-b，不在本阶段） | — |

```sql
-- P2-1 / P2-2（可重复执行：第二次匹配 0 行）
UPDATE interview SET status = 'CANCELLED' WHERE status = 'CANCELED';
UPDATE interview SET status = 'ARCHIVED'  WHERE status = 'DONE';

-- P2-3（仅填新列，不覆盖已转换值，故可重复执行）
UPDATE holland_profile
   SET expected_industry = CASE
         WHEN expected_industry_v1 IS NULL OR TRIM(expected_industry_v1) = '' THEN NULL
         ELSE JSON_ARRAY(TRIM(expected_industry_v1))
       END
 WHERE expected_industry IS NULL
   AND expected_industry_v1 IS NOT NULL;
```

> **转换口径（已确认）**：按「整串单元素」转换——`互联网,教育` 这类多值串会转成 `["互联网,教育"]`，即整串视为一个行业，不做分隔符拆分。存量预期 0 行，本次采用该口径。
> **硬前提**：若 P0-4 发现存量非空且存在多值串，P2-3 执行前**必须先与陈雪确认拆分规则**（分隔符、去空格、空段处理），不能默认按整串处理，也不能自行拆分。

### 2.5 P3 校验闸门（只读，全绿才放行）

| # | 校验项 | SQL | 通过标准 |
|---|---|---|---|
| P3-1 | `interview` 值域残留 | `SELECT COUNT(*) FROM interview WHERE status IN ('CANCELED','DONE');` | `0` |
| P3-2 | `reminder` 值域越界 | `SELECT COUNT(*) FROM reminder WHERE status NOT IN ('PENDING','SENT','FAILED','CANCELLED');` | `0` |
| P3-3 | M-3 类型完整性 | `SELECT COUNT(*) FROM holland_profile WHERE expected_industry IS NOT NULL AND JSON_TYPE(expected_industry) <> 'ARRAY';` | `0` |
| P3-4 | M-3 回填完整性 | `SELECT COUNT(*) FROM holland_profile WHERE expected_industry IS NULL AND expected_industry_v1 IS NOT NULL AND TRIM(expected_industry_v1) <> '';` | `0` |
| P3-5 | A-1 结构 | `SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='student_intent' AND INDEX_NAME='uk_student_intent_student';` | `1` |
| P3-6 | A-3/A-4/A-5 索引 | 三条 `STATISTICS.INDEX_NAME` 存在性查询 | 均 `1` |
| P3-7 | A-2 视图列数 | `SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='v_dashboard';` | `18`，且 `SELECT * FROM v_dashboard LIMIT 1;` 不报错 |
| P3-8 | 行数守恒 | 五表 `COUNT(*)` 与 P0-3 基线逐表对比 | 与基线一致（本阶段无增删行） |
| P3-9 | M-4 旧 UK 已删 | `SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='interview_note' AND INDEX_NAME='uk_note_source_url';` | `0` |
| P3-10 | M-4 新 UK 已建 | `SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='interview_note' AND INDEX_NAME='uk_note_student_url';` | `2`（复合键两列各一行） |

**闸门规则**：P3-1～P3-10 任一项不通过 → **停止，不进 P4**，回到评审；回滚动作见 D3 §3。校验输出需归档到验收记录（对齐 MVP1 演示脚本的证据习惯）。

### 2.6 P4 切读（应用上线）

上线顺序按「先只读、再写、最后切写入源」三段推进，每段可独立回退：

| 段 | 上线内容 | 依赖 | 回退方式 |
|---|---|---|---|
| P4-a | M8 看板 `GET`（读 `v_dashboard` 18 列） | A-2 | 代码回退到旧版本；视图保持 18 列无副作用 |
| P4-b | M4 投递 / M6 提醒 / M7 面经发布（写端点） | M-1、M-2、M-4、A-3、A-4、A-5、D-4 | 摘除写端点；结构不变 |
| P4-c | M2 意向写入路径切到 `student_intent` + 同事务快照 | A-1、M-3、D-6 | 切回内存仓储（画像两列快照值可由 P2 结果兜底） |

三条语义在此阶段真正生效（对应 §1.8）：

- **D-4**：改期只 `UPDATE` 同键行，`reminder` 行数在改期前后**不变**——这本身可作为 P4 的冒烟断言（改期前后 `COUNT(*)` 相等，`retry_count` 归零）。
- **D-5**：`JobIdResolver` 启动期校验 `job` 行数与映射表长度一致，不一致直接启动失败，不允许降级为「映射不到就跳过」。
- **D-6**：写入事务三步不可拆（`UPSERT student_intent` → `UPDATE holland_profile` 两列 → 提交），任一步失败整体回滚，杜绝「意向改了、画像没改」。

M-4 的判重口径在 P4-b 生效：跨学生同链接各自 `201`，同学生重复同链接 `409`（撞 `uk_note_student_url`），`student_id` 由 `X-Student-Id` 头兜底为 `demo-student`，恒非空。

### 2.7 P5 不可逆点（M-3 步骤 4）

| 项 | 内容 |
|---|---|
| 动作 | `ALTER TABLE holland_profile DROP COLUMN expected_industry_v1;` |
| 前置 | ① P4 上线后经过一个观察窗口，`expected_industry` 无异常、无回滚需求；② 全仓库确认无任何代码/SQL/文档引用 `expected_industry_v1`；③ 迁移前快照仍可读取 |
| 审批 | 需评审确认后方可执行（不可逆，不进常规迁移窗口） |
| 不可逆后果 | 旧 `VARCHAR` 原文仅存于备份；JSON 转回 `VARCHAR` 只能保留首个元素 |
| 回滚脚本 | `rollback/P5_restore_expected_industry_v1.sql`（D3 交付，从快照重建旧列，见 §3） |

```sql
-- P5（不可逆，需审批）
ALTER TABLE holland_profile DROP COLUMN expected_industry_v1;
```

### 2.8 阶段执行清单（供迁移窗口逐项打勾）

| 阶段 | 步骤 | 对象 | 幂等 | 闸门 |
|---|---|---|---|---|
| P0 | P0-1～P0-8 | 版本/基线/依赖/备份/`interview_note` 查重 | — | 基线已记录、无重复 |
| P1 | P1-1 | `holland_profile` RENAME | 有守卫 | — |
| P1 | P1-2 | `holland_profile` ADD JSON | 有守卫 | — |
| P1 | P1-3 | `student_intent` 建表 | `IF NOT EXISTS` | — |
| P1 | P1-4 / P1-5 | `interview` / `reminder` 改列 | 有守卫 | 必要时先 P1.5-a |
| P1 | P1-6 | 三组索引 | 有守卫 | — |
| P1 | P1-7 | `v_dashboard` 替换 | 天然幂等 | — |
| P1 | P1-8 / P1-9 | `interview_note` 删旧 UK + 加新 UK（M-4） | 有守卫 | 必要时先 P1.5-b |
| P2 | P2-1～P2-3 | 值域 + 类型回填 | 天然幂等 | — |
| P3 | P3-1～P3-10 | 10 条只读校验 | — | **全绿才放行** |
| P4 | P4-a → P4-b → P4-c | 只读 → 写入 → 切源 | — | 冒烟通过 |
| P5 | 删旧列 | `expected_industry_v1` | — | **评审签字** |

> 交付边界：本节与 §3～§5 所有 SQL / 命令均为计划文本，**未执行、未写入 `db/schema.sql`**。D3 已补齐回滚脚本、旧数据兼容口径与 MVP1 回归清单，本文至此完整可执行。

---

## §3 回滚脚本

> 本节给出 8 个可执行脚本的正文，全部落盘在 `rollback/` 下。**本文只登记脚本正文，不执行、不提交 `db/schema.sql`。**
> SQL 一律沿用 §2.3 的 `PREPARE / EXECUTE` 守卫模式：条件不满足时执行 `DO 0`，整段可重复跑。

### 3.1 回滚分级、执行顺序与触发条件

回滚**必须按 P1 → P2 → P5 的逆序执行**，因为后续步骤依赖前面建立的结构（例如先删复合键才能加回单列键）。

| 顺序 | 脚本 | 逆操作对应 §2 步骤 | 触发条件 |
|---|---|---|---|
| 1 | `rollback/P1_restore_note_source_url.sql` | P1-9 → P1-8 | M-4 换键后判重口径不符预期 |
| 2 | `rollback/P1_drop_indexes.sql` | P1-6 | 索引引发写放大或执行计划回退 |
| 3 | `rollback/P1_restore_v_dashboard.sql` | P1-7 | 看板 18 列视图引发读取异常 |
| 4 | `rollback/P2_revert_status_values.sql` | P2-1 / P2-2、P1-4 / P1-5 | 面试状态值或 M-1 / M-2 列定义需退回 MVP1 |
| 5 | `rollback/P1_restore_holland_profile_columns.sql` | P1-2 → P1-1（等价撤销 P2-3） | `expected_industry` 列结构需退回 MVP1 |
| 6 | `rollback/P1_drop_student_intent.sql` | P1-3 | 意向落库路径整体下架（P4-c 回退前提） |
| — | `rollback/backup_before_t13.sql` | 全部（兜底） | 上述脚本均无法收敛时，整库恢复到迁移前 |
| — | `rollback/P5_restore_expected_industry_v1.sql` | P5 不可逆点 | **仅在 P5 已执行后使用**，是 P5 唯一回滚路径 |

三个前置约束：

1. **P5 之前**：走顺序 1～6，结构可完全回到 P0 状态；
2. **P5 之后**：`expected_industry_v1` 已被物理删除，顺序 5 的改名守卫失效，只能靠 `P5_restore_expected_industry_v1.sql` 从迁移前快照重建；
3. **P4 已写入数据之后**回滚：先摘写端点、导出增量数据，再执行结构回滚，否则 `DROP TABLE student_intent` 会丢掉 P4-c 期间写入的意向。

### 3.2 备份：`backup_before_t13.sql`

这是所有回滚的最终依据，**P0-7 必须先执行成功才允许进 P1**。库名取 `application-mysql.yml` 的默认值 `campus_career`。

```powershell
# 1) 全库快照（含结构 + 数据 + 例程 + 触发器），文件名带时间戳
mysqldump -h 127.0.0.1 -P 3306 -u root -p `
  --single-transaction --quick --routines --triggers --events `
  --set-gtid-purged=OFF --default-character-set=utf8mb4 `
  campus_career > backup_before_t13_20261219.sql

# 2) 另存一份到独立库 t13_backup，供 P5 回滚按 student_id 回填旧列
mysql -h 127.0.0.1 -P 3306 -u root -p -e "DROP DATABASE IF EXISTS t13_backup; CREATE DATABASE t13_backup DEFAULT CHARACTER SET utf8mb4;"
mysqldump -h 127.0.0.1 -P 3306 -u root -p --single-transaction --no-create-db --default-character-set=utf8mb4 `
  campus_career | mysql -h 127.0.0.1 -P 3306 -u root -p t13_backup

# 3) 校验：两份计数必须与 P0-3 基线一致
mysql -h 127.0.0.1 -P 3306 -u root -p -e "SELECT COUNT(*) FROM campus_career.interview_note; SELECT COUNT(*) FROM t13_backup.interview_note;"
```

整库恢复（最后手段，会丢弃迁移后所有写入）：

```powershell
mysql -h 127.0.0.1 -P 3306 -u root -p campus_career < backup_before_t13_20261219.sql
```

### 3.3 顺序 1：`rollback/P1_restore_note_source_url.sql`（回滚 M-4）

```sql
-- 前置 1：跨学生同链接必须为 0 行，否则加回单列 UK 会失败
SELECT source_url, COUNT(*) AS cnt FROM interview_note GROUP BY source_url HAVING COUNT(*) > 1;
-- 前置 2：source_url 不得为 NULL（旧单列 UK 不约束 NULL，多 NULL 会削弱判重）
SELECT COUNT(*) FROM interview_note WHERE source_url IS NULL;   -- 预期 0

-- 步骤 1：删新复合键（存在才删）
SET @has_new := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
                   AND INDEX_NAME = 'uk_note_student_url');
SET @sql := IF(@has_new > 0, 'ALTER TABLE interview_note DROP INDEX uk_note_student_url', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 步骤 2：加回旧单列键（不存在才加）
SET @has_old := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
                   AND INDEX_NAME = 'uk_note_source_url');
SET @sql := IF(@has_old = 0,
               'ALTER TABLE interview_note ADD UNIQUE KEY uk_note_source_url (source_url)', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 校验：两条各返回 1 / 0
SELECT INDEX_NAME, COUNT(*) FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
   AND INDEX_NAME IN ('uk_note_source_url', 'uk_note_student_url')
 GROUP BY INDEX_NAME;
```

> 若前置 1 有命中，回滚会改变语义（跨学生同链接将互相冲突），**必须先与陈雪确认**再决定是清数据还是保留新键。

### 3.4 顺序 2：`rollback/P1_drop_indexes.sql`（回滚 A-3 / A-4 / A-5）

```sql
-- 三条均为「存在才删」，可重复执行
SET @sql := IF((SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'application'
                  AND INDEX_NAME = 'idx_app_status') > 0,
               'ALTER TABLE application DROP INDEX idx_app_status', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview'
                  AND INDEX_NAME = 'idx_interview_status') > 0,
               'ALTER TABLE interview DROP INDEX idx_interview_status', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reminder'
                  AND INDEX_NAME = 'idx_reminder_due') > 0,
               'ALTER TABLE reminder DROP INDEX idx_reminder_due', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 校验：预期返回 0
SELECT COUNT(*) FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND INDEX_NAME IN ('idx_app_status', 'idx_interview_status', 'idx_reminder_due');
```

### 3.5 顺序 3：`rollback/P1_restore_v_dashboard.sql`（回滚 A-2）

用 MVP1 原 13 列定义覆盖，**列名与顺序与 `db/schema.sql` 第 283–306 行逐字一致**：

```sql
CREATE OR REPLACE VIEW v_dashboard AS
SELECT
  s.id                                                                AS student_id,
  s.student_no,
  s.name,
  r.confirm_status                                                    AS resume_status,
  r.parsed_at                                                         AS resume_parsed_at,
  h.top_dimension                                                     AS holland_top,
  h.skill_missing                                                     AS holland_skill_missing,
  h.generated_at                                                      AS profile_generated_at,
  COUNT(DISTINCT a.id)                                                AS application_count,
  COUNT(DISTINCT CASE WHEN a.status = 'APPLIED' THEN a.id END)        AS application_applied_count,
  COUNT(DISTINCT i.id)                                                AS interview_count,
  COUNT(DISTINCT CASE WHEN i.status = 'SCHEDULED' THEN i.id END)      AS interview_upcoming_count,
  COUNT(DISTINCT n.id)                                                AS note_count
FROM student s
LEFT JOIN resume          r ON r.student_id = s.id
LEFT JOIN holland_profile h ON h.student_id = s.id
LEFT JOIN application     a ON a.student_id = s.id
LEFT JOIN interview       i ON i.student_id = s.id
LEFT JOIN interview_note  n ON n.student_id = s.id
GROUP BY s.id, s.student_no, s.name,
         r.confirm_status, r.parsed_at,
         h.top_dimension, h.skill_missing, h.generated_at;

-- 校验：预期 13
SELECT COUNT(*) FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'v_dashboard';
```

> 回滚此视图前必须先摘掉 P4-a 的看板读代码，否则读取 18 列的语句会因列缺失报错。

### 3.6 顺序 4：`rollback/P2_revert_status_values.sql`（回滚 P2 状态回填 + M-1/M-2 列定义）

```sql
-- ============ 段 1：M-1 值回滚（撤销 P2-1 / P2-2）============
-- 只回滚迁移前就存在的行：以迁移时间点为界，避免把 MVP2 期间合法的 CANCELLED/ARCHIVED 改回
SET @t13_cutover := '2026-12-19 00:00:00';   -- 执行时替换为实际迁移窗口时间
UPDATE interview SET status = 'CANCELED' WHERE status = 'CANCELLED' AND updated_at < @t13_cutover;
UPDATE interview SET status = 'DONE'     WHERE status = 'ARCHIVED'  AND updated_at < @t13_cutover;

-- ============ 段 2：M-1 / M-2 列定义复位 ============
ALTER TABLE interview
  MODIFY COLUMN status VARCHAR(16) NULL DEFAULT 'SCHEDULED'
  COMMENT 'SCHEDULED/RESCHEDULED/CANCELED/DONE（MVP1 原注释，单 L）';
ALTER TABLE reminder
  MODIFY COLUMN status VARCHAR(16) NULL DEFAULT 'PENDING'
  COMMENT 'PENDING/SENT/FAILED（MVP1 原值域）';
```

> 段 2 把 `status` 改回可空是**有意为之**：MVP1 基线即可空，回滚要还原基线而不是再造一个中间态。

### 3.7 顺序 5：`rollback/P1_restore_holland_profile_columns.sql`（回滚 M-3 列结构）

```sql
-- ============ M-3 结构复位（撤销 P1-2 → P1-1，并等价撤销 P2-3）============
-- 1. 先删 JSON 新列（存在才删）；删列即丢弃 P2-3 的回填结果，故无需单独反向 UPDATE
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry') > 0,
               'ALTER TABLE holland_profile DROP COLUMN expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 2. 再把旧列名改回原位（存在才改）
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') > 0,
               'ALTER TABLE holland_profile RENAME COLUMN expected_industry_v1 TO expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 校验：预期返回 1 行，DATA_TYPE = varchar
SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
   AND COLUMN_NAME IN ('expected_industry', 'expected_industry_v1');
```

> **本脚本的前提是 P5 尚未执行**。若 `expected_industry_v1` 已被 P5 删除，改名守卫会跳过，列不会回来——此时改走 §3.10。
> 必须在 `P1_drop_student_intent.sql` 之前执行，避免意向表已删而画像列仍未复位的中间态。

### 3.8 顺序 6：`rollback/P1_drop_student_intent.sql`（回滚 A-1）

```sql
-- 执行前先确认 P4-c 未写入有效意向数据；有数据须先导出
SELECT COUNT(*) FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent';   -- 1 才需要删
SELECT COUNT(*) FROM student_intent;                                  -- >0 时先导出再删

SET @sql := IF((SELECT COUNT(*) FROM information_schema.TABLES
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent') > 0,
               'DROP TABLE student_intent', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;
```

> 顺序要求：本脚本必须**在** `P1_restore_holland_profile_columns.sql` 之后执行——先让画像列退回 `VARCHAR` 基线，再拆掉意向表，否则会出现「意向源已删、快照列还是 JSON」的悬空状态。

### 3.9 P5 执行前的回滚能力边界

| 时点 | 可回滚到 | 依据 |
|---|---|---|
| P1 完成、P2 未跑 | P0 结构 | 顺序 1～6，数据未动；M-3 由独立脚本 `P1_restore_holland_profile_columns.sql` 复位 |
| P2 完成、P5 未跑 | P0 结构 + 数据 | 顺序 1～6，顺序 4 只回滚迁移前存量状态行，顺序 5 等价撤销 P2-3 的 JSON 回填 |
| P5 已执行 | 列结构可重建、**数据只到快照粒度** | §3.10 专用脚本；迁移后新写入的 `expected_industry` 无法反解为多值串 |

### 3.10 P5 专用：`rollback/P5_restore_expected_industry_v1.sql`

P5 是唯一的不可逆点，本脚本是其**唯一回滚路径**：

```sql
-- 前提：t13_backup.holland_profile 已由 backup_before_t13.sql 生成且非空
SELECT COUNT(*) FROM t13_backup.holland_profile;   -- 0 行则无法回滚，只能整库恢复

-- 步骤 1：重建旧列（存在则跳过），类型与 MVP1 一致
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') = 0,
               'ALTER TABLE holland_profile ADD COLUMN expected_industry_v1 VARCHAR(128) NULL COMMENT ''MVP1 原列，P5 回滚重建'' AFTER expected_industry',
               'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 步骤 2：按 student_id 从快照回填原文
UPDATE holland_profile h
  JOIN t13_backup.holland_profile b ON b.student_id = h.student_id
   SET h.expected_industry_v1 = b.expected_industry;

-- 步骤 3：校验差异必须 0 行（只比对快照内存在的学生）
SELECT COUNT(*) AS diff_rows
  FROM holland_profile h
  JOIN t13_backup.holland_profile b ON b.student_id = h.student_id
 WHERE NOT (h.expected_industry_v1 <=> b.expected_industry);
```

三条已知边界，执行前必须写进回滚记录：

1. **快照之后新增的画像行**没有备份对应行，回填后 `expected_industry_v1` 为 `NULL`——属预期，不是脚本缺陷；
2. 回填的是**迁移前原文**，P4/P5 期间通过意向端点写入的新行业**不会**回填到旧列，只留在 `expected_industry`（JSON）里；
3. 旧列回填完成后是否把 JSON 列删掉、是否改回 `holland_profile` 写路径，需评审决定，**本脚本不自动做**。

### 3.11 回滚后校验（每个脚本跑完都要过）

```sql
-- 1) 结构回到基线：以下三项预期为 0（新键/新索引/新表都不该存在）
SELECT COUNT(*) FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND INDEX_NAME IN ('idx_app_status','idx_interview_status','idx_reminder_due','uk_note_student_url');
SELECT COUNT(*) FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent';
-- 2) 旧键回位：预期 1
SELECT COUNT(*) FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note' AND INDEX_NAME = 'uk_note_source_url';
-- 3) 视图回到 13 列
SELECT COUNT(*) FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'v_dashboard';
-- 4) 行数守恒：五表计数与 P0-3 基线逐表相等
SELECT 'interview' AS t, COUNT(*) FROM interview
UNION ALL SELECT 'reminder', COUNT(*) FROM reminder
UNION ALL SELECT 'application', COUNT(*) FROM application
UNION ALL SELECT 'holland_profile', COUNT(*) FROM holland_profile
UNION ALL SELECT 'interview_note', COUNT(*) FROM interview_note;
```

> 回滚完成后仍需跑一遍 §5 的 MVP1 回归（`mvn -B test` 全绿 + 关键 curl 200/201），确认结构回退没有连带破坏 MVP1 行为。

---

## §4 旧数据兼容

### 4.1 存量 0 行的核实方式（P0-3 一次性执行）

```sql
-- 五表存量基线：迁移前执行一次，结果同时用于 P0-3 基线与 P3-8 行数守恒对照
SELECT 'interview' AS table_name, COUNT(*) AS rows_now FROM interview
UNION ALL SELECT 'reminder',         COUNT(*) FROM reminder
UNION ALL SELECT 'application',      COUNT(*) FROM application
UNION ALL SELECT 'holland_profile',  COUNT(*) FROM holland_profile
UNION ALL SELECT 'interview_note',   COUNT(*) FROM interview_note;
```

单表口径（写进迁移记录，便于逐表签字）：

```sql
SELECT COUNT(*) FROM interview;        -- 预期 0：MVP1 无 interview 业务包，seed 不插行
SELECT COUNT(*) FROM reminder;         -- 预期 0：无调度实现，seed 不插行
SELECT COUNT(*) FROM application;      -- 预期 0：MVP1 无投递实现，seed 不插行
SELECT COUNT(*) FROM holland_profile;  -- 预期 0：默认 profile 走内存仓储，画像不落库
SELECT COUNT(*) FROM interview_note;   -- 预期 0（纯空库）/ 3（已导入 seed.sql，见下）
```

| 表 | 纯空库 | 已导入 `seed.sql` | 对迁移的意义 |
|---|---|---|---|
| `interview` | 0 | 0 | P1-4 收紧 `NOT NULL` 无存量风险 |
| `reminder` | 0 | 0 | P1-5 同上 |
| `application` | 0 | 0 | A-3 加索引无回填 |
| `holland_profile` | 0 | 0 | P2-3 转换影响 0 行 |
| `interview_note` | 0 | **3** | M-4 换键的唯一存量来源 |

**`interview_note` 的 3 行是本节的重点**（`db/seed.sql` 第 26–30 行）：三条演示面经 `source_url` 互不相同、`student_id` 均为 `NULL`。因此：

- **删旧单列 UK 安全**：三条 `source_url` 唯一，不触发重复校验；
- **加新复合 UK 安全**：`student_id` 为 `NULL` 时 MySQL 唯一索引不参与判重，三行 `(NULL, url)` 可共存；
- **副作用需登记**：这 3 条演示数据在 M7 发布端点的判重口径下「不可判重」（NULL 不参与唯一性），跨学生重复发布同一演示链接仍会各自 `201`——属演示数据特性，不是缺陷，P4-b 冒烟时按此预期核对。

> 口径对齐：§2.2 P0-8 写的「`interview_note` 预期 0」按**纯空库**成立；导入 `seed.sql` 的环境按本节 **3 行**核对。这是对 P0-8 的预期补充，不改 P0-8 正文。

### 4.2 非 0 行时的三类差异与处置

| 差异 | 探测语句 | 处置 |
|---|---|---|
| `interview.status` 有 `NULL` | `SELECT COUNT(*) FROM interview WHERE status IS NULL;` | 先跑 §2.3 的 P1.5-a 清洗，再执行 P1-4 |
| `interview.status` 有单 L / `DONE` | `SELECT status, COUNT(*) FROM interview GROUP BY status;` | P2-1 / P2-2 的 `UPDATE` 自动收敛，无需人工 |
| `reminder.status` 越界 | `SELECT COUNT(*) FROM reminder WHERE status NOT IN ('PENDING','SENT','FAILED');` | 越界值先人工定值域，不允许脚本猜 |
| `holland_profile.expected_industry` 多值串 | `SELECT COUNT(*) FROM holland_profile WHERE expected_industry LIKE '%,%';`（P0 阶段列名还是 `expected_industry`；P1-1 改名后用 `expected_industry_v1`） | **停**：必须先与陈雪确认拆分规则（见 §2.4 硬前提） |
| `interview_note` 同 `source_url` 重复 | `SELECT source_url, COUNT(*) FROM interview_note GROUP BY source_url HAVING COUNT(*) > 1;` | 走 P1.5-b 清洗，确认保留哪条后再删旧键 |
| `interview_note` 跨学生同链接 | `SELECT source_url, COUNT(DISTINCT student_id) AS s FROM interview_note GROUP BY source_url HAVING s > 1;` | 允许存在（新键语义即支持），但会**阻断** §3.3 回滚，需登记 |

### 4.3 非 0 行时的 P1.5 清洗 SOP

1. **先取证**：执行 `backup_before_t13.sql`，确认 `t13_backup` 与主库计数一致，清洗动作才允许开始；
2. **再列清单**：把 §4.2 的探测语句结果导出成 CSV，作为「清洗前」证据；
3. **人工定夺**：`interview_note` 重复行指定保留策略（默认保留最小 `id`）；`expected_industry` 多值串指定拆分规则——两项都不允许脚本自决；
4. **执行 P1.5**：按 §2.3 的 P1.5-a（`status` 补 `NULL`）/ P1.5-b（删重复面经）逐段执行，每段后复跑探测语句，期望归 0；
5. **留档**：清洗前后计数、被删行 `id` 列表、审批人一并写入迁移记录，作为 P3-8 行数守恒的例外说明（清洗会改变行数，守恒基线以**清洗后**重测的 P0-3 为准）。

### 4.4 两个 profile 的兼容差异

| 项 | 默认 profile（演示 / 测试） | `mysql` profile |
|---|---|---|
| 数据源 | 排除 `DataSourceAutoConfiguration`，内存仓储 | 连 `campus_career`（`application-mysql.yml`） |
| 存量 0 行是否成立 | 成立：进程重启即恢复初始数据 | 需按 §4.1 实测，`interview_note` 大概率非 0 |
| 迁移影响 | 无（迁移只改库结构） | 全部 DDL / DML 在此 profile 下执行 |
| 回归方式 | `mvn -B test`（141 用例，全 mock） | §5 的 curl 链路，需先 `SPRING_PROFILES_ACTIVE=mysql` |

> 结论：**迁移与回归必须分开跑**——DDL 在 `mysql` profile 下执行，`mvn -B test` 不连库、不受迁移影响，两者互不阻塞。

### 4.5 不兼容即回退的判据

出现以下任一情况，按 §3 回滚，不带病进 P4：

- §4.2 任一探测语句在清洗后仍非 0；
- P3-1～P3-10 任一项不通过（§2.5）；
- `t13_backup` 缺失或与主库计数不一致（回滚能力已失效）。

---

## §5 MVP1 回归清单

28 条 = `docs/acceptance/mvp1-acceptance.md` 第 4 节判定「通过」的全部条目（M1 9 + M2 6 + M3 5 + M5 5 + M7 3）。**每条都给出可执行命令或测试方法，不接受「跑一遍回归」这种写法。**

### 5.1 执行前置

```powershell
# 1) 自动化基线：必须 141 tests / 0 failures（迁移不连库，此步不受 DDL 影响）
mvn -B test

# 2) 起服务（默认 profile，内存仓储；curl 类回归用这个）
mvn spring-boot:run

# 3) 统一变量（新学号，避免命中历史数据）
$B = "http://localhost:8080/api/v1"
$S = "X-Student-Id: stu-w13-r01"
```

### 5.2 逐条验证方式

| AC | 验证方式（命令 / 测试方法） | 通过标准 |
|---|---|---|
| M1-AC-1 | `mvn -B "-Dtest=ResumeControllerTest#uploadOk" test`；或 `curl.exe -s -o NUL -w "%{http_code}" -H $S -F "file=@resume.pdf" "$B/resumes"` | 201 + `status=PENDING_CONFIRM` |
| M1-AC-2 | `mvn -B "-Dtest=ResumeArchiveControllerTest#uploadThenConfirmThenCurrent" test`；或 `curl.exe -s -H $S -H "Content-Type: application/json" -X POST "$B/resumes/confirm" -d '{"education":[],"skills":["Java"],"projects":[],"internships":[]}'` | 200 + `status=CONFIRMED`，随后 `GET /resumes/current` 内容一致 |
| M1-AC-3 | `mvn -B "-Dtest=ResumeControllerTest#tooLarge+ResumeFileValidatorTest#tenMegabytesPlusOneKilobyteRejected" test` | 413 `RESUME_TOO_LARGE` |
| M1-AC-4 | `mvn -B "-Dtest=ResumeParseFallbackControllerTest#ac4EmptyCategoriesReturned" test` | 四类字段空数组仍 201 |
| M1-AC-5 | `mvn -B "-Dtest=ResumeControllerTest#unsupportedFormat+ResumeFileValidatorTest#pngRejected" test` | 415 `RESUME_FORMAT_UNSUPPORTED` |
| M1-AC-6 | `mvn -B "-Dtest=ResumeParseFallbackControllerTest#ac6Timeout" test` | 504（桩提速，非真等 92 秒） |
| M1-AC-7 | `mvn -B "-Dtest=ResumeParseFallbackControllerTest#ac7NaturalLanguage+ResumeParseFallbackControllerTest#ac7MissingRequiredField" test` | 502 |
| M1-AC-8 | `mvn -B "-Dtest=ResumeParseFallbackControllerTest#ac8NoValidField" test` | 422 `NO_VALID_FIELD` |
| M1-AC-9 | `mvn -B "-Dtest=ResumeParseFallbackControllerTest#ac9ArchiveUntouched+ResumeArchiveControllerTest#confirmFailureKeepsExistingArchive" test` | 失败时档案仍为旧值 |
| M2-AC-1 | `mvn -B "-Dtest=QuizControllerTest#submitComplete+ProfileControllerTest#submitReturnsProfile" test`；curl 链路见 `docs/acceptance/mvp1-acceptance.md` 附录 A.3（30 次 `PUT /holland/answers` + `POST /holland/submissions`） | 201 + 六维 `scores` 齐全 |
| M2-AC-3 | `mvn -B "-Dtest=ProfileControllerTest#regenerateReplacesProfile" test` | 200，旧画像被替换 |
| M2-AC-4 | `mvn -B "-Dtest=QuizControllerTest#resumeFromSeventeenth" test` | 续答从第 17 题接上 |
| M2-AC-5 | `mvn -B "-Dtest=ProfileControllerTest#skillGapsIsMarkerWhenSkillsEmpty" test` | 技能空时 `skillGaps` 为降级标记 |
| M2-AC-6 | `mvn -B "-Dtest=QuizControllerTest#submitIncomplete" test` | 422 `QUIZ_INCOMPLETE` |
| M2-AC-7 | `mvn -B "-Dtest=QuizControllerTest#duplicateSubmit" test` | 409 `QUIZ_DUPLICATE_SUBMIT` |
| M3-AC-1 | `mvn -B "-Dtest=JobRecommendationControllerTest#reasonShowsHitSkill+JobRecommendationControllerTest#reasonListsAllHitSkills" test` | `reason` 形如「命中技能：Java、Spring Boot」 |
| M3-AC-2 | `mvn -B "-Dtest=JobRecommendationControllerTest#noSkillsMarksProfileSkillMissing+JobRecommendationControllerTest#noProfileMarksProfileSkillMissing" test` | `status=PROFILE_SKILL_MISSING` |
| M3-AC-3 | `mvn -B "-Dtest=JobRecommendationControllerTest#clickInvalidLinkReturns404+JobRecommendationControllerTest#invalidLinkDegradesOnCard" test` | 点 `J003` 返 404 `JOB_LINK_INVALID` + `retryKeyword`/`retryUrl` |
| M3-AC-4 | `curl.exe -s -H $S "$B/jobs/recommendations" \| Select-String '"isDemo":true'` | 至少一行命中（无自动化断言，只能链路验证） |
| M3-AC-5 | `mvn -B "-Dtest=JobRecommendationControllerTest#noMatchKeepsStatusNull" test` | `items=[]` 且 `status=null` |
| M5-AC-1 | `curl.exe -s -H $S -H "Content-Type: application/json" -X POST "$B/mock-interviews" -d '{"jdText":"<≥50 字 JD>"}'` | 201 + `sessionId` + 首题 + `totalQuestions=5` |
| M5-AC-2 | `mvn -B "-Dtest=MockInterviewAnswerAC2Test#submitNormalAnswer" test` | 200 + `score` + `scoreStatus` |
| M5-AC-3 | `mvn -B "-Dtest=MockInterviewReportAC3Test#archiveAfterAllAnswered+MockInterviewReportAC3Test#archiveIsIdempotent" test` | 201，重复调用仍 201 且不重复建档 |
| M5-AC-4 | `mvn -B "-Dtest=MockInterviewStartAC4Test#rejectMissingJd+MockInterviewStartAC4Test#rejectTooShortJd" test` | 400 `JD_REQUIRED` |
| M5-AC-5 | `mvn -B "-Dtest=MockInterviewAnswerAC5Test#submitTooShortAnswer" test` | `score=0`、`scoreStatus=PARTIAL` |
| M7-AC-1 | `mvn -B "-Dtest=InterviewNoteListAC1Test" test` | 筛选与分页生效，列表项只有 `url` 无正文 |
| M7-AC-3 | `mvn -B "-Dtest=InterviewNoteListAC3Test#noMatchReturnsEmpty" test` | `total=0`、空态不崩 |
| M7-AC-5 | `curl.exe -s -H $S "$B/interview-notes" \| Select-String '"isDemo"'` | 每项含 `isDemo`（无自动化断言，只能链路验证） |

### 5.3 一条命令跑完 28 条中的 24 条自动化项

```powershell
mvn -B "-Dtest=ResumeControllerTest,ResumeFileValidatorTest,ResumeArchiveControllerTest,ResumeParseFallbackControllerTest,QuizControllerTest,ProfileControllerTest,JobRecommendationControllerTest,MockInterviewAnswerAC2Test,MockInterviewAnswerAC5Test,MockInterviewReportAC3Test,MockInterviewStartAC4Test,InterviewNoteListAC1Test,InterviewNoteListAC3Test" test
```

> 剩余 4 条（M3-AC-4、M7-AC-5、M5-AC-1、M2-AC-1 的实测部分）无对应自动化断言，必须用 §5.2 的 curl 链路跑一遍；`mvn -B test` 全量 141 用例作为兜底。

### 5.4 判定与留证

- **通过线**：`mvn -B test` 141/0/0/0 + §5.3 指定类全绿 + 4 条 curl 返回符合预期；任一不符即判「回归不通过」，按 §3 回滚；
- **留证**：`mvn -B test` 的 `Tests run` 汇总行、curl 的状态码与响应体、执行时的 commit 短号一并归档到迁移记录；
- **与 MVP1 验收的对应**：本表条数与 `docs/acceptance/mvp1-acceptance.md` 第 4 节「通过 28 条」逐条对齐，AC 编号沿用该文档，不另起编号。

---

## 变更记录

| 日期 | 变更 | 裁定 / 依据 |
|---|---|---|
| 2026-12-18（D2） | 初版：§1 变更项 + §2 迁移步骤（P0～P5），含 M-1～M-3、A-1～A-5、D-4～D-6 落地；`v_dashboard` 放 P1、P1-4/1-5 先收紧 `NOT NULL`、M-3 整串单元素转换 | 赵蔚（第 13 周 D2），三点已经陈雪确认 |
| 2026-12-18（D2 定稿） | `interview_note` 由「零结构变更」改为「M-4 唯一键替换」：删 `uk_note_source_url`、只留 `uk_note_student_url (student_id, source_url)`，跨学生同链接各自 201、同学生重复同链接 409；§1.1 总览、§1.9、§2.3 P1 步骤、§2.5 P3 校验（+P3-9/P3-10）、§2.8 清单同步；新增 §1.10 五个错误码（`INVALID_JOB_ID`/`ALREADY_APPLIED`/`INVALID_STATUS_TRANSITION`/`DASHBOARD_FORBIDDEN`/`REMINDER_SEND_FAILED`）；§3 登记 7 个回滚脚本名（含 P5 专用 `P5_restore_expected_industry_v1.sql`） | 陈雪 2026-12-18 最终定稿（截图确认） |
| 2026-12-18（D2 引用校准） | 按 7c9a3ba 版 spec 修引用行号：§1.2、§1.3、§1.4；§1.1 悬空引用改为 D-5 裁定与 §二第 26 行「不新建表」；唯一键结论不变 | `spec/mvp2-scope.md` @ `7c9a3ba` |
| 2026-12-19（D3） | 补齐 §3 回滚脚本（7 个脚本正文 + 逆序执行表 + P5 专用回滚与能力边界）、§4 旧数据兼容（五表 `COUNT` 核实、`seed.sql` 3 行面经口径、P1.5 清洗 SOP、双 profile 差异）、§5 MVP1 回归清单（28 条 AC 逐条命令 + 一条命令跑 24 条）；§2.2 P0-8 的「预期 0」按纯空库口径补注，正文未改；M-4 结论维持「删旧键 + 加新复合键」 | 陈雪 2026-12-19 M-4 定稿 + 第 13 周 D3 |
| 2026-12-20（D4 引用校准） | 按 `e6d62c8` 版 spec 修行号与错误码数量：§1.2 → §4.2 第 82 行、§1.3 → §4.2 第 84 行、§1.4 → §七第 171 行；§1.10 由 5 个错误码补到 8 个（新增 `INVALID_ARGUMENT` / `RESOURCE_NOT_FOUND` / `DUPLICATE_RESOURCE`）；§1.9 面经重复 409 补业务码 `DUPLICATE_RESOURCE`；M-4 结构结论不变 | `spec/mvp2-scope.md` @ `e6d62c8`（Issue #209 / PR #223） |
| 2026-12-22（回滚脚本拆分） | M-3 列结构复位从 `P2_revert_status_values.sql` 段 3 拆为独立脚本 `P1_restore_holland_profile_columns.sql`；§3 脚本清单与 §3.1 逆序表由 7 个补到 8 个，顺序 1～6 及 P5 回滚能力边界同步更新 | 陈雪反馈（Issue #209 / PR #223） |
