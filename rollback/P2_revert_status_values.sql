-- ============================================================================
-- 脚本名：rollback/P2_revert_status_values.sql
-- 覆盖步骤：
--   段 1  M-1 值回滚（撤销 P2-1 / P2-2）
--   段 2  M-1 / M-2 列定义复位（撤销 P1-4 / P1-5）
--   段 3  M-3 结构复位（撤销 P1-2 -> P1-1，并等价撤销 P2-3）
-- 执行顺序：逆序回滚第 4 步（见 mvp2-migration-plan.md §3.1），必须在 P1_drop_student_intent.sql 之前
-- 前置条件：
--   1. 段 1 需把 @t13_cutover 替换为实际迁移窗口时间；
--   2. 段 3 的前提是 P5 尚未执行；若 expected_industry_v1 已被 P5 删除，
--      段 3.2 的守卫会跳过、列不会回来，此时改走 P5_restore_expected_industry_v1.sql。
-- 不可逆点提示：
--   - 段 2 把 status 改回可空是有意还原 MVP1 基线，不是中间态；
--   - 段 3.1 的 DROP COLUMN 会丢弃 P2-3 的回填结果，旧原文只保留在 expected_industry_v1 与备份中。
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

-- ============ 段 3：M-3 结构复位（撤销 P1-2 -> P1-1，并等价撤销 P2-3）============
-- 3.1 先删 JSON 新列（存在才删）；删列即丢弃 P2-3 的回填结果，故无需单独反向 UPDATE
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry') > 0,
               'ALTER TABLE holland_profile DROP COLUMN expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 3.2 再把旧列名改回原位（存在才改）
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') > 0,
               'ALTER TABLE holland_profile RENAME COLUMN expected_industry_v1 TO expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 校验：预期返回 1 行，DATA_TYPE = varchar
SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
   AND COLUMN_NAME IN ('expected_industry', 'expected_industry_v1');
