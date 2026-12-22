-- ============================================================================
-- 002_mvp2.sql — MVP2 数据库增量迁移（正向脚本）
-- 来源：docs/architecture/mvp2-migration-plan.md §1 / §2 / §4
-- 状态：未执行。请勿直接对生产库执行；须在迁移窗口按计划 §2.8 清单逐项确认后运行
-- 前提：MVP1 已有 db/schema.sql，MySQL 8.0+，utf8mb4 / InnoDB，存量预期 0 行
-- 回滚：rollback/ 下 8 个脚本，执行顺序见计划 §3.1
-- 注意：P1-4 / P1-5 的 NOT NULL 收紧以「存量 0 行」为前提；若 P0 检查发现存量 NULL，
--       必须先执行计划 §2.3 中的 P1.5-a 清洗；interview_note 存量非空时同理执行 P1.5-b 查重。
-- 幂等：本文件是 P0–P5 的顺序 DDL 汇总，未逐条套用守卫模板；如需可重复执行，
--       请按计划 §2.3 的通用守卫模式（information_schema 判断 + PREPARE/EXECUTE）改写。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- P0 前置检查（只读，来自 §4.1；结果决定是否插入 P1.5 清洗）
-- ----------------------------------------------------------------------------
-- 五表存量基线：迁移前执行一次，结果同时用于 P0-3 基线与 P3-8 行数守恒对照
SELECT 'interview' AS table_name, COUNT(*) AS rows_now FROM interview
UNION ALL SELECT 'reminder',         COUNT(*) FROM reminder
UNION ALL SELECT 'application',      COUNT(*) FROM application
UNION ALL SELECT 'holland_profile',  COUNT(*) FROM holland_profile
UNION ALL SELECT 'interview_note',   COUNT(*) FROM interview_note;
SELECT COUNT(*) FROM interview;        -- 预期 0：MVP1 无 interview 业务包，seed 不插行
SELECT COUNT(*) FROM reminder;         -- 预期 0：无调度实现，seed 不插行
SELECT COUNT(*) FROM application;      -- 预期 0：MVP1 无投递实现，seed 不插行
SELECT COUNT(*) FROM holland_profile;  -- 预期 0：默认 profile 走内存仓储，画像不落库
SELECT COUNT(*) FROM interview_note;   -- 预期 0（纯空库）/ 3（已导入 seed.sql，见下）

-- ----------------------------------------------------------------------------
-- P1 结构建立（全部可逆，执行顺序不可打乱）
-- ----------------------------------------------------------------------------

-- P1-1 / P1-2  holland_profile：旧列改名 + 新 JSON 列（M-3 步骤 1-2，来自 §1.4）
-- P1（步骤 1、2）
ALTER TABLE holland_profile RENAME COLUMN expected_industry TO expected_industry_v1;
ALTER TABLE holland_profile ADD COLUMN expected_industry JSON NULL
  COMMENT '期望行业（数组，与 intent_cities 同构；快照列，唯一写入源为 student_intent）'
  AFTER intent_cities;

-- P1-3  student_intent 建表（A-1，来自 §1.5）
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

-- P1-4  interview.status 收敛为 NOT NULL DEFAULT 'SCHEDULED'（M-1，来自 §1.2）
-- P1
ALTER TABLE interview
  MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED'
  COMMENT 'SCHEDULED/RESCHEDULED/CANCELLED/ARCHIVED（MVP2 统一双 L；DONE 并入 ARCHIVED）';

-- P1-5  reminder.status 扩展值域（M-2，来自 §1.3）
-- P1
ALTER TABLE reminder
  MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
  COMMENT 'PENDING/SENT/FAILED/CANCELLED（改期或取消时旧节点置 CANCELLED）';

-- P1-6  三组索引 A-3 / A-4 / A-5（来自 §1.7）
-- P1（三条，均需守卫，见 §2.3）
ALTER TABLE application ADD KEY idx_app_status (status);
ALTER TABLE interview   ADD KEY idx_interview_status (status);
ALTER TABLE reminder    ADD KEY idx_reminder_due (status, remind_at);

-- P1-7  v_dashboard 扩列 13 → 18（A-2，来自 §1.6）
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

-- P1-8 / P1-9  interview_note 唯一键删旧建新（M-4，来自 §1.9）
-- P1（M-4，两步，均需守卫）
ALTER TABLE interview_note DROP INDEX uk_note_source_url;
ALTER TABLE interview_note ADD UNIQUE KEY uk_note_student_url (student_id, source_url);

-- ----------------------------------------------------------------------------
-- P2 数据回填（来自 §2.4）
-- ----------------------------------------------------------------------------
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

-- ----------------------------------------------------------------------------
-- P3 校验闸门（只读，全绿才放行；SQL 见计划 §2.5）
-- ----------------------------------------------------------------------------
-- 本阶段为只读校验，不产生 DDL/DML；逐条执行计划 §2.5 的 8 条闸门查询后再继续。

-- ----------------------------------------------------------------------------
-- P4 切读（应用上线，无 SQL）
-- ----------------------------------------------------------------------------
-- 本阶段为应用侧切读与观察，无需数据库变更。

-- ----------------------------------------------------------------------------
-- P5 不可逆点（M-3 步骤 4，来自 §2.7）
-- ----------------------------------------------------------------------------
-- P5（不可逆，需审批）
ALTER TABLE holland_profile DROP COLUMN expected_industry_v1;

-- ----------------------------------------------------------------------------
-- P5 之后：删除旧列 expected_industry_v1 前的最后确认
-- ----------------------------------------------------------------------------
-- 确认 §2.5 闸门全绿、§5 的 28 条 MVP1 回归通过后，再执行 P5 删除旧列。

-- ----------------------------------------------------------------------------
-- 回滚后校验（每个回滚脚本执行完都要过；见计划 §3.11）
-- ----------------------------------------------------------------------------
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
