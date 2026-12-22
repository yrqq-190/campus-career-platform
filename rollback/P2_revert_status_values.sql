-- ============================================================================
-- 脚本名：rollback/P2_revert_status_values.sql
-- 覆盖步骤：
--   段 1  M-1 值回滚（撤销 P2-1 / P2-2）
--   段 2  M-1 / M-2 列定义复位（撤销 P1-4 / P1-5）
-- 执行顺序：逆序回滚第 4 步（见 mvp2-migration-plan.md §3.1），在
--   P1_restore_holland_profile_columns.sql 与 P1_drop_student_intent.sql 之前。
-- 前置条件：段 1 需把 @t13_cutover 替换为实际迁移窗口时间；
--   M-3 列结构复位已拆至 P1_restore_holland_profile_columns.sql。
-- 不可逆点提示：段 2 把 status 改回可空是有意还原 MVP1 基线，不是中间态。
-- ============================================================================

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
