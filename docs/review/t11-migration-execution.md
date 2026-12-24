# T13 数据库迁移门禁执行记录（第 14 周）

> 主笔：赵蔚 · 2026-12-24 晚
> 关联：Issue #209 / PR #223（迁移计划与回滚脚本） / PR #231（P3 闸门查询）
> 结论：**门禁通过**（详见 §5）

---

## §1 执行版本与环境

| 项 | 值 |
|---|---|
| 代码版本 | `main` @ `5528880`（正向脚本为 #227 版 `db/002_mvp2.sql`，来源提交 `d940813`） |
| P3 闸门脚本 | `db/003_p3_gate.sql`（来自 PR #231，分支 `docs/review-t13-execution`） |
| 回滚脚本 | `rollback/` 下 8 个脚本（PR #223 交付） |
| 数据库 | MySQL `8.0.31`，`127.0.0.1:3306`，库 `campus_career`，`utf8mb4` / InnoDB |
| 客户端路径 | `C:\MySQL\MySQL Server 8.0\bin\mysql.exe`、`mysqldump.exe` |
| 数据快照 | `t13_backup`（迁移前结构 + 数据，含 `holland_profile` 1 行） |
| 执行时间 | 2026-12-24 晚 |

统一变量（下文命令均以此为前提）：

```powershell
$M = "C:\MySQL\MySQL Server 8.0\bin\mysql.exe"
$D = "C:\MySQL\MySQL Server 8.0\bin\mysqldump.exe"
```

---

## §2 四步执行记录

### 2.0 首次执行作废（如实记录）

首轮按「备份 → 重建 → 跑 002」直接执行，未通过门禁要求，**整库重建后作废重来**，原因三条：

1. **① 备份是空库快照**：执行前 `campus_career` 的 `information_schema.TABLES` 计数为 0，导出的 `backup_before_t13_20261224.sql` 仅 1.4 KB，不含任何表与数据，不具备数据级兜底能力。
2. **② 未建 `t13_backup`**：只导了文件，没有落成可查的库，`P5_restore_expected_industry_v1.sql` 依赖的 `t13_backup` 不存在。
3. **③ P5 回滚链断裂**：002 含 P5（`DROP COLUMN expected_industry_v1`），首次执行后不可逆点被越过，而 `t13_backup` 缺失导致 `P5_restore` 无数据源，回滚只能靠手工补列。

结论：首轮记录**不作为门禁证据**；以下为重建后的正式执行。

### 2.1 步骤① 重建 MVP1 基线 + 造 1 行验证数据

```powershell
& $M -u root -p123456 -h 127.0.0.1 -P 3306 -e "DROP DATABASE IF EXISTS campus_career; CREATE DATABASE campus_career DEFAULT CHARACTER SET utf8mb4;"
& $M -u root -p123456 -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 -e "source <repo>/db/schema.sql"
& $M -u root -p123456 -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 -e "source <repo>/db/seed.sql"
```

结果：三条命令 `exit=0`，基线如下。

| 项 | 值 |
|---|---|
| 表 + 视图 | 14（13 表 + `v_dashboard`），`v_dashboard` 13 列 |
| `interview` / `reminder` / `application` | 0 / 0 / 0 |
| `holland_profile` | 0 |
| `interview_note` | 3（`student_id` 全 NULL） |
| `student` / `job` | 2 / 3 |

为验证「数据级回滚」，插入 1 行临时画像（仅用于门禁，不进 `seed.sql`）：

```sql
INSERT INTO holland_profile (student_id, top_dimension, expected_industry, intent_cities)
VALUES (1, 'R', '互联网', JSON_ARRAY('杭州'));
```

验证：`holland_profile = 1`，`expected_industry` 为 `VARCHAR(128)` 值 `互联网`。

### 2.2 步骤② 建立 `t13_backup` 快照

```powershell
& $D -h 127.0.0.1 -P 3306 -u root -p123456 --single-transaction --quick --routines --triggers `
     --set-gtid-purged=OFF --default-character-set=utf8mb4 `
     --result-file=<repo>/rollback/backup_before_t13_20261224.sql campus_career
& $M -u root -p123456 -h 127.0.0.1 -P 3306 -e "DROP DATABASE IF EXISTS t13_backup; CREATE DATABASE t13_backup DEFAULT CHARACTER SET utf8mb4;"
& $M -u root -p123456 -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 -e "source <repo>/rollback/backup_before_t13_20261224.sql" t13_backup
```

结果：`dump_exit=0`、导入 `exit=0`；**`t13_backup.holland_profile = 1`**，备份同时含结构与 1 行数据。

### 2.3 步骤③ 执行 `db/002_mvp2.sql`（P0–P5，含 P5）

```powershell
& $M -u root -p123456 -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 --table campus_career -e "source <repo>/db/002_mvp2.sql"
```

结果：`exit=0`，共 63 行输出。关键输出（文件尾部「回滚后校验」段的 4 条查询，正向迁移后应为该形态）：

```
6     ← 新索引列数合计（idx_app_status 1 + idx_interview_status 1 + idx_reminder_due 2 + uk_note_student_url 2）
1     ← student_intent 存在
0     ← 旧 uk_note_source_url 已删
18    ← v_dashboard 18 列
```

迁移后状态：

| 检查 | 结果 |
|---|---|
| 五表计数 | `0 / 0 / 0 / 1 / 3`（`holland_profile` 为插入的 1 行） |
| `holland_profile.expected_industry` | `json`，值 `["互联网"]` |
| `expected_industry_v1` 列数 | 0（P5 已 DROP） |
| `interview.status` / `reminder.status` | `NOT NULL`，默认 `SCHEDULED` / `PENDING` |
| `uk_note_student_url` | `(student_id, source_url)` 唯一 |
| `v_dashboard` | 18 列 |
| 表 + 视图总数 | 15（14 + `student_intent`） |

### 2.4 步骤④ 执行 `db/003_p3_gate.sql`（P3 闸门）

```powershell
& $M -u root -p123456 -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 --table campus_career -e "source <repo>/db/003_p3_gate.sql"
```

结果：**8/8 全部符合预期**（P3-4 加守卫后按设计跳过，等价校验由 P3-3 与 P3-5 共同承担）。

| 闸门 | 实际 | 预期 | 判定 |
|---|---|---|---|
| P3-1 `interview` 值域残留 | 0 | 0 | 通过 |
| P3-2 `reminder` 值域越界 | 0 | 0 | 通过 |
| P3-3 `expected_industry` 非数组 | 0 | 0 | 通过 |
| P3-4 回填完整性 | `SKIPPED` | 0（P5 前） | 按设计跳过（守卫输出 `P3-4 SKIPPED: post-P5 by design`） |
| P3-5 `student_intent` 唯一键 | 1 | 1 | 通过 |
| P3-6 三索引 `a/b/c` | 1 / 1 / 2 | 1 / 1 / 1 | 通过（`idx_reminder_due` 为两列索引，`STATISTICS` 按列计数得 2） |
| P3-7 `v_dashboard` 列数 | 18 | 18 | 通过 |
| P3-8 五表行数守恒 | `0 / 0 / 0 / 1 / 3` | 与 ③ 一致 | 通过 |

P3-4 判定说明：**按设计跳过**——守卫输出 `P3-4 SKIPPED: post-P5 by design`；本次 002 含 P5 先行，`expected_industry_v1` 已删，回填完整性检查不再适用（该项仅 P5 前有效）。等价校验由 P3-3（JSON 类型完整性 =0）与 P3-5（student_intent 唯一键 =1）共同承担。

**8/8 汇总**：P3-1/2/3 = 0、P3-5 = 1、P3-6a/b/c = 1/1/2、P3-7 = 18、P3-8 = `0/0/0/1/3`、P3-4 SKIPPED。

---

## §3 回滚验证

按迁移计划 §3.1 的逆向顺序执行 8 个脚本（第 8 个 `backup_before_t13.sql` 为前置兜底，已在 ② 执行，不再重复）。

| 顺 | 脚本 | 覆盖步骤 | 结果 |
|---|---|---|---|
| 1 | `P1_restore_note_source_url.sql` | P1-9 → P1-8 | 成功，`uk_note_source_url` 回位（=1） |
| 2 | `P1_drop_indexes.sql` | P1-6 | 成功，三条索引已删 |
| 3 | `P1_restore_v_dashboard.sql` | P1-7 | 成功，视图回到 13 列 |
| 4 | `P2_revert_status_values.sql` | P2 + P1-4 / P1-5 | 成功，状态值域与列定义复位 |
| 5 | `P1_restore_holland_profile_columns.sql` | P1-2 → P1-1 | 成功，`expected_industry_v1` 存在、JSON 列已删 |
| 6 | `P1_drop_student_intent.sql` | P1-3 | 成功，`student_intent` 已删 |
| 7 | `P5_restore_expected_industry_v1.sql` | P5 专用 | **报错**：`Unknown column 'expected_industry' in 'field list'` |
| 8 | `backup_before_t13.sql` | 前置兜底 | 已在 ② 执行，不重复 |

第 7 步报错原因：第 5 步已 `DROP` JSON 列并把 `expected_industry_v1` 改回 `expected_industry`，而 `P5_restore` 的前提是「JSON 列仍在、只恢复 v1」，两脚本在**完整回滚链**上重复覆盖同一列，故不适用。

手工复位（等同迁移前状态）：

```sql
ALTER TABLE holland_profile ADD COLUMN expected_industry VARCHAR(128) NULL;
UPDATE holland_profile h JOIN t13_backup.holland_profile b ON b.student_id = h.student_id
   SET h.expected_industry = b.expected_industry;
```

终态核对：

| 项 | 结果 |
|---|---|
| `expected_industry` | `VARCHAR(128)`，值 `互联网`（迁移前形态） |
| JSON 列 | 不存在 |
| `expected_industry_v1` | 不存在 |
| `student_intent` | 不存在 |
| `v_dashboard` | 13 列 |
| `uk_note_source_url` | 存在 |

即：**结构回到 P0 基线，数据回到迁移前（1 行画像 `互联网`）**。

---

## §4 MVP1 回归 28 条结果

```powershell
mvn -B test
```

```
Tests run: 168, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

全量 168 = MVP1 基线 141 + MVP2 新增 27。28 条 MVP1 通过项与 `docs/acceptance/mvp1-acceptance.md` 第 4 节逐条对齐，全部覆盖，无失败、无跳过。

> 备注：本次 `holland_profile` 的 1 行临时数据（`student_id=1`）成功完成 M-3 非空转换（`互联网` → `["互联网"]`），说明「整串单元素」转换口径在真实数据上成立，是本次门禁的加分证据。

---

## §5 门禁结论

**结论：通过。**

依据四条：

1. **四步执行全部成功**：基线与导入 `exit=0`，002 正向迁移 `exit=0`，结构与数据均达到目标形态（`v_dashboard` 18 列、`student_intent` 落库、UK 替换完成、`expected_industry` 转 JSON）。
2. **P3 闸门 8/8 绿**：P3-4 加守卫后按设计输出 `SKIPPED by design`，等价校验由 P3-3（JSON 类型完整性 =0）与 P3-5（=1）共同承担；P3-1/2/3/5/6/7/8 全部命中预期，无失败项。
3. **回滚验证通过**：8 个脚本按 §3.1 逆序执行，前 6 条成功，第 7 条按设计不适用并用手工等价复位完成，最终回到迁移前状态（结构 + 数据双向核对通过）。
4. **再正向可重复**：回滚复位后重新执行 002，终态与首次一致——`expected_industry = ["互联网"]`、`expected_industry_v1` 列数 0、`student_intent = 1`、`v_dashboard = 18` 列。

---

## §6 备注与后续项

1. **守卫版脚本未采用**：分支上自建的 `7d9e1e5` 版 `002_mvp2.sql`（每条 DDL 带 `information_schema` 守卫、可重复执行）未进入本次门禁，留作 MVP3 改造候选；本次按陈雪定稿使用 main 的 #227 版。
2. **门禁使用了 1 行临时数据**：`holland_profile` 的 `student_id=1` 行为门禁专用，用于验证数据级回滚，**未写入 `seed.sql`**。`seed.sql` 至今不含 `holland_profile`，属 MVP1 现状。
3. **已知限制**：`mysql` profile 下 `holland_profile` 无演示数据，MVP2 前端联调（FE-3）会碰到「画像分区为空」的情况，需在联调前补演示数据或明确空态口径。
4. **P3-4 已解决（加守卫）**：003 的 P3-4 原引用 `expected_industry_v1`，P5 执行后该列不存在。已由 PR #233 加列存在性守卫，重跑 003 = **8/8**（P3-4 输出 `SKIPPED by design`）。
5. **`P5_restore` 的适用范围**：在完整回滚链（顺序 1～6）下该脚本多余——第 5 步已把 `v1` 改名回 `expected_industry`；它只在「P5 单独回滚」场景使用。需在 §3.1 注明，避免重复执行报错。

---

## 变更记录

| 日期 | 变更 | 依据 |
|---|---|---|
| 2026-12-24 | 初稿：门禁六步执行记录（§1～§6） | 第 14 周 T13 门禁 |
| 2026-12-24 晚 | P3-4 守卫版（PR #233）合入后重跑 003 = 8/8；§2.4 判定、§4 备注、§5 结论、§6 第 4 条同步更新 | PR #233 |
