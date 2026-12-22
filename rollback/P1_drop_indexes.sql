-- ============================================================================
-- 脚本名：rollback/P1_drop_indexes.sql
-- 覆盖步骤：回滚 A-3 / A-4 / A-5（§2.3 P1-6）
-- 执行顺序：逆序回滚第 2 步（见 mvp2-migration-plan.md §3.1）
-- 前置条件：无数据前提；三条索引不存在时脚本按 DO 0 空操作，可重复执行。
-- 不可逆点提示：无。删索引不影响数据，只影响查询计划。
-- ============================================================================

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
