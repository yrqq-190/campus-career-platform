-- ============================================================================
-- 脚本名：rollback/P1_restore_note_source_url.sql
-- 覆盖步骤：回滚 M-4（§2.3 P1-9 -> P1-8），删 uk_note_student_url，加回 uk_note_source_url
-- 执行顺序：逆序回滚第 1 步（见 mvp2-migration-plan.md §3.1）
-- 前置条件：
--   1. 跨学生同链接必须为 0 行，否则加回单列 UK 会失败；
--   2. source_url 不得为 NULL（旧单列 UK 不约束 NULL，多 NULL 会削弱判重）。
-- 不可逆点提示：无。本脚本只换索引，不动数据行；若前置 1 有命中，
--   回滚会改变语义（跨学生同链接将互相冲突），必须先与陈雪确认再决定是清数据还是保留新键。
-- ============================================================================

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
