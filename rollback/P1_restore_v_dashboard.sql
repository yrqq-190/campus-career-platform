-- ============================================================================
-- 脚本名：rollback/P1_restore_v_dashboard.sql
-- 覆盖步骤：回滚 A-2（§2.3 P1-7），把 18 列视图覆盖回 MVP1 原 13 列定义
-- 执行顺序：逆序回滚第 3 步（见 mvp2-migration-plan.md §3.1）
-- 前置条件：必须先摘掉 P4-a 的看板读代码，否则读取 18 列的语句会因列缺失报错。
-- 不可逆点提示：无。视图可反复覆盖；MVP1 定义取自 db/schema.sql 第 283-306 行，逐字一致。
-- ============================================================================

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
