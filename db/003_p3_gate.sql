-- ============================================================================
-- 003_p3_gate.sql — MVP2 迁移 P3 校验闸门（P3-1 ～ P3-8）
-- 来源：docs/architecture/mvp2-migration-plan.md §2.5
-- 关联：#209（T13 数据库增量迁移）
-- 性质：校验查询，不修改 schema —— 只读，不写数据、不改结构；
--       P3-4 用会话级 PREPARE 做列存在性守卫，不改 schema
-- 用法：在 002_mvp2.sql 的 P1 / P2 执行完成后、P4 切读之前执行；
--       每条输出都带 check_item 标签，可直接粘贴进迁移验收记录。
-- 闸门规则：P3-1 ～ P3-8 任一项不达预期 → 停止，不进 P4，按计划 §3 回滚。
-- 说明：M-4 唯一键的两条校验（计划 §2.5 的 P3-9 / P3-10）不在本文件，
--       按陈雪拍板本文件只放 P3-1 ～ P3-8 八条。
-- ============================================================================

-- ---------- P3-1 interview 值域残留：预期 0 ----------
SELECT 'P3-1-interview_status_residue' AS check_item, COUNT(*) AS bad_rows
  FROM interview
 WHERE status IN ('CANCELED', 'DONE');

-- ---------- P3-2 reminder 值域越界：预期 0 ----------
SELECT 'P3-2-reminder_status_out_of_range' AS check_item, COUNT(*) AS bad_rows
  FROM reminder
 WHERE status NOT IN ('PENDING', 'SENT', 'FAILED', 'CANCELLED');

-- ---------- P3-3 M-3 JSON 类型完整性：预期 0 ----------
SELECT 'P3-3-expected_industry_not_array' AS check_item, COUNT(*) AS bad_rows
  FROM holland_profile
 WHERE expected_industry IS NOT NULL
   AND JSON_TYPE(expected_industry) <> 'ARRAY';

-- ---------- P3-4 M-3 回填完整性：预期 0（P5 后按设计跳过） ----------
-- 守卫：002 若已执行 P5，expected_industry_v1 已被 DROP，直接引用会报
--       Unknown column 'expected_industry_v1'；故先查列是否存在，再决定执行哪条。
-- 列存在（P5 前）→ 正常校验回填完整性；列不存在（P5 后）→ 输出一行 SKIPPED。
SET @p3_4_v1_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                         WHERE TABLE_SCHEMA = DATABASE()
                           AND TABLE_NAME = 'holland_profile'
                           AND COLUMN_NAME = 'expected_industry_v1');

SET @p3_4_sql := IF(@p3_4_v1_exists > 0,
  'SELECT ''P3-4-expected_industry_unbackfilled'' AS check_item, COUNT(*) AS bad_rows FROM holland_profile WHERE expected_industry IS NULL AND expected_industry_v1 IS NOT NULL AND TRIM(expected_industry_v1) <> ''''',
  'SELECT ''P3-4 SKIPPED: post-P5 by design (backfill check is pre-P5 only)'' AS check_item, NULL AS bad_rows');

PREPARE p3_4_stmt FROM @p3_4_sql;
EXECUTE p3_4_stmt;
DEALLOCATE PREPARE p3_4_stmt;

-- ---------- P3-5 A-1 student_intent 结构：预期 1 ----------
SELECT 'P3-5-student_intent_uk' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'student_intent'
   AND INDEX_NAME = 'uk_student_intent_student';

-- ---------- P3-6 A-3 / A-4 / A-5 三组索引：三条均预期 1 ----------
SELECT 'P3-6-idx_app_status' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'application'
   AND INDEX_NAME = 'idx_app_status'
UNION ALL
SELECT 'P3-6-idx_interview_status', COUNT(*)
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'interview'
   AND INDEX_NAME = 'idx_interview_status'
UNION ALL
SELECT 'P3-6-idx_reminder_due', COUNT(*)
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'reminder'
   AND INDEX_NAME = 'idx_reminder_due';

-- ---------- P3-7 A-2 视图列数：预期 18，且视图可读 ----------
SELECT 'P3-7-v_dashboard_columns' AS check_item, COUNT(*) AS hit
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'v_dashboard';

SELECT * FROM v_dashboard LIMIT 1;

-- ---------- P3-8 五表行数守恒：与 P0-3 基线逐表对比，本阶段无增删行 ----------
-- 基线来源：002_mvp2.sql 文件头 P0 段执行结果（纯空库预期 interview/reminder/
-- application/holland_profile 为 0，interview_note 为 0 或导入 seed.sql 后的 3）
SELECT 'P3-8-interview' AS check_item, COUNT(*) AS rows_now FROM interview
UNION ALL SELECT 'P3-8-reminder',        COUNT(*) FROM reminder
UNION ALL SELECT 'P3-8-application',     COUNT(*) FROM application
UNION ALL SELECT 'P3-8-holland_profile', COUNT(*) FROM holland_profile
UNION ALL SELECT 'P3-8-interview_note',  COUNT(*) FROM interview_note;
