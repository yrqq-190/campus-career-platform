-- ============================================================================
-- 脚本名：rollback/P1_drop_student_intent.sql
-- 覆盖步骤：回滚 A-1（§2.3 P1-3），DROP TABLE student_intent
-- 执行顺序：逆序回滚第 5 步（见 mvp2-migration-plan.md §3.1），必须排在
--   P2_revert_status_values.sql 之后——先让画像两列退回 VARCHAR 基线，再拆意向表，
--   否则会出现「意向源已删、快照列还是 JSON」的悬空状态。
-- 前置条件：执行前先确认 P4-c 未写入有效意向数据；有数据须先导出。
-- 不可逆点提示：DROP TABLE 会丢失 student_intent 全部行（P4-c 期间写入的意向），
--   删除后只能靠 backup_before_t13.sql 整库恢复。
-- ============================================================================

-- 执行前先确认 P4-c 未写入有效意向数据；有数据须先导出
SELECT COUNT(*) FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent';   -- 1 才需要删
SELECT COUNT(*) FROM student_intent;                                  -- >0 时先导出再删

SET @sql := IF((SELECT COUNT(*) FROM information_schema.TABLES
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student_intent') > 0,
               'DROP TABLE student_intent', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;
