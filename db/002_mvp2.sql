-- =============================================================
-- T13 / Issue #209  MVP2 数据库增量迁移脚本 002
-- 依据：docs/architecture/mvp2-migration-plan.md
--       §2.3 P1 结构建立、§2.4 P2 数据回填、§2.5 P3 校验闸门
--       （P1-7 的 18 列视图取自 §1.6）
-- 数据库：MySQL 8.0 / InnoDB / utf8mb4，库 campus_career
-- 锚点：main @ d35c059 的 db/schema.sql（13 表 + 13 列 v_dashboard）
--
-- 使用约定：
-- 1. 本脚本**只含 P1 / P2 / P3**，不含 P4（切读属应用上线）与 P5（不可逆点）。
-- 2. 执行前必须完成 P0 前置检查，并已产出迁移前快照
--    （rollback/backup_before_t13.sql），否则不允许执行本脚本。
-- 3. P1 每条 DDL 都带 information_schema 守卫，条件不满足时执行 DO 0，
--    因此整段可重复执行；P2 的 UPDATE 天然幂等；P3 全部只读。
-- 4. P1 内部顺序不可打乱：P1-1 先改名腾位 → P1-2 才能加同名列；
--    P1-8 先删旧单列 UK → P1-9 才能建复合 UK。
-- 5. 存量口径：interview / reminder / application / holland_profile 预期 0 行；
--    interview_note 若已导 seed.sql 则为 3 行（student_id 为 NULL）。
--    若 P0-4 发现 interview.status 或 reminder.status 有 NULL，先执行
--    §2.3 的 P1.5-a 清洗；若 P0-8 发现 interview_note 同 URL 重复行，
--    先执行 P1.5-b 查重清洗，再跑本脚本。
-- =============================================================

SET NAMES utf8mb4;
USE campus_career;

-- =============================================================
-- P1 结构建立（P1-1 ～ P1-9，全部可逆）
-- =============================================================

-- ---------- P1-1 holland_profile：旧列改名腾位（A/M-3 步骤 1） ----------
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') = 0,
               'ALTER TABLE holland_profile RENAME COLUMN expected_industry TO expected_industry_v1',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-2 holland_profile：新增 JSON 列（M-3 步骤 2） ----------
-- 守卫：新列已存在且已是 json 则跳过
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry' AND DATA_TYPE = 'json') = 0,
               'ALTER TABLE holland_profile ADD COLUMN expected_industry JSON NULL COMMENT ''期望行业（数组，与 intent_cities 同构；快照列，唯一写入源为 student_intent）'' AFTER intent_cities',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-3 student_intent：意向落库新表（A-1） ----------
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

-- ---------- P1-4 interview.status：统一双 L + 收紧 NOT NULL（M-1） ----------
-- 守卫：已是 NOT NULL 且注释含 CANCELLED 则跳过
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview'
                  AND COLUMN_NAME = 'status'
                  AND (IS_NULLABLE = 'YES' OR COLUMN_COMMENT NOT LIKE '%CANCELLED%')) > 0,
               'ALTER TABLE interview MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT ''SCHEDULED'' COMMENT ''SCHEDULED/RESCHEDULED/CANCELLED/ARCHIVED（MVP2 统一双 L；DONE 并入 ARCHIVED）''',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-5 reminder.status：扩 CANCELLED + 收紧 NOT NULL（M-2） ----------
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reminder'
                  AND COLUMN_NAME = 'status'
                  AND (IS_NULLABLE = 'YES' OR COLUMN_COMMENT NOT LIKE '%CANCELLED%')) > 0,
               'ALTER TABLE reminder MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT ''PENDING'' COMMENT ''PENDING/SENT/FAILED/CANCELLED（改期或取消时旧节点置 CANCELLED）''',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-6 三组索引（A-3 / A-4 / A-5） ----------
-- A-3 application.idx_app_status
SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'application'
                   AND INDEX_NAME = 'idx_app_status');
SET @sql := IF(@has_idx = 0,
               'ALTER TABLE application ADD KEY idx_app_status (status)',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- A-4 interview.idx_interview_status
SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview'
                   AND INDEX_NAME = 'idx_interview_status');
SET @sql := IF(@has_idx = 0,
               'ALTER TABLE interview ADD KEY idx_interview_status (status)',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- A-5 reminder.idx_reminder_due
SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reminder'
                   AND INDEX_NAME = 'idx_reminder_due');
SET @sql := IF(@has_idx = 0,
               'ALTER TABLE reminder ADD KEY idx_reminder_due (status, remind_at)',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-7 v_dashboard：13 列 → 18 列（A-2） ----------
-- CREATE OR REPLACE VIEW 天然幂等，不加守卫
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

-- ---------- P1-8 interview_note：删旧单列 UK（M-4 步骤 1） ----------
-- 守卫：旧键存在才删；不存在则空操作
SET @has_old := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
                   AND INDEX_NAME = 'uk_note_source_url');
SET @sql := IF(@has_old > 0,
               'ALTER TABLE interview_note DROP INDEX uk_note_source_url',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- P1-9 interview_note：加新复合 UK（M-4 步骤 2） ----------
-- 守卫：新键存在则跳过；前提是旧键已删（P1-8），且存量无同 URL 重复
SET @has_new := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
                   AND INDEX_NAME = 'uk_note_student_url');
SET @sql := IF(@has_new = 0,
               'ALTER TABLE interview_note ADD UNIQUE KEY uk_note_student_url (student_id, source_url)',
               'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- =============================================================
-- P2 数据回填（P2-1 ～ P2-3）
-- =============================================================

-- ---------- P2-1 interview：CANCELED → CANCELLED ----------
-- 可重复执行：第二次匹配 0 行；预期影响行数 0（P0-4 基线）
UPDATE interview SET status = 'CANCELLED' WHERE status = 'CANCELED';

-- ---------- P2-2 interview：DONE → ARCHIVED ----------
-- 可重复执行；预期影响行数 0（P0-4 基线）
UPDATE interview SET status = 'ARCHIVED' WHERE status = 'DONE';

-- ---------- P2-3 holland_profile：VARCHAR → JSON_ARRAY（M-3 步骤 3） ----------
-- 口径：整串单元素，不按分隔符拆分；只填新列为空的行，可重复执行
-- 硬前提：若 P0 发现存量非空且存在多值串，须先与陈雪确认拆分规则再执行
UPDATE holland_profile
   SET expected_industry = CASE
         WHEN expected_industry_v1 IS NULL OR TRIM(expected_industry_v1) = '' THEN NULL
         ELSE JSON_ARRAY(TRIM(expected_industry_v1))
       END
 WHERE expected_industry IS NULL
   AND expected_industry_v1 IS NOT NULL;

-- =============================================================
-- P3 校验闸门（P3-1 ～ P3-10，全部只读）
-- 任一项不符即停止，不进 P4；输出需归档到验收记录
-- =============================================================

-- P3-1 interview 值域残留：预期 0
SELECT 'P3-1' AS check_item, COUNT(*) AS bad_rows
  FROM interview WHERE status IN ('CANCELED', 'DONE');

-- P3-2 reminder 值域越界：预期 0
SELECT 'P3-2' AS check_item, COUNT(*) AS bad_rows
  FROM reminder WHERE status NOT IN ('PENDING', 'SENT', 'FAILED', 'CANCELLED');

-- P3-3 M-3 类型完整性：预期 0
SELECT 'P3-3' AS check_item, COUNT(*) AS bad_rows
  FROM holland_profile
 WHERE expected_industry IS NOT NULL AND JSON_TYPE(expected_industry) <> 'ARRAY';

-- P3-4 M-3 回填完整性：预期 0
SELECT 'P3-4' AS check_item, COUNT(*) AS bad_rows
  FROM holland_profile
 WHERE expected_industry IS NULL
   AND expected_industry_v1 IS NOT NULL
   AND TRIM(expected_industry_v1) <> '';

-- P3-5 A-1 结构：预期 1
SELECT 'P3-5' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent'
   AND INDEX_NAME = 'uk_student_intent_student';

-- P3-6 A-3 / A-4 / A-5 索引：三条均预期 1
SELECT 'P3-6-idx_app_status' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'application'
   AND INDEX_NAME = 'idx_app_status'
UNION ALL
SELECT 'P3-6-idx_interview_status', COUNT(*)
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview'
   AND INDEX_NAME = 'idx_interview_status'
UNION ALL
SELECT 'P3-6-idx_reminder_due', COUNT(*)
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reminder'
   AND INDEX_NAME = 'idx_reminder_due';

-- P3-7 A-2 视图列数：预期 18（随后再跑一次 SELECT 确认视图可读）
SELECT 'P3-7-columns' AS check_item, COUNT(*) AS hit
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'v_dashboard';

SELECT * FROM v_dashboard LIMIT 1;

-- P3-8 行数守恒：与 P0-3 基线逐表对比，本阶段无增删行
SELECT 'interview' AS table_name, COUNT(*) AS rows_now FROM interview
UNION ALL SELECT 'reminder',        COUNT(*) FROM reminder
UNION ALL SELECT 'application',     COUNT(*) FROM application
UNION ALL SELECT 'holland_profile', COUNT(*) FROM holland_profile
UNION ALL SELECT 'interview_note',  COUNT(*) FROM interview_note;

-- P3-9 M-4 旧 UK 已删：预期 0
SELECT 'P3-9' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
   AND INDEX_NAME = 'uk_note_source_url';

-- P3-10 M-4 新 UK 已建：预期 2（复合键两列各一行）
SELECT 'P3-10' AS check_item, COUNT(*) AS hit
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_note'
   AND INDEX_NAME = 'uk_note_student_url';

-- =============================================================
-- 执行完毕。P3 全绿后方可进入 P4（应用切读）；
-- P5（DROP COLUMN expected_industry_v1）不在本脚本内，需评审签字后单独执行。
-- 回滚见 rollback/ 下 8 个脚本，按 mvp2-migration-plan.md §3.1 逆序执行。
-- =============================================================
