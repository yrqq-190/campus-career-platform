-- ============================================================================
-- 脚本名：rollback/P1_restore_holland_profile_columns.sql
-- 覆盖步骤：M-3 列结构复位（撤销 P1-2 -> P1-1，并等价撤销 P2-3）
-- 执行顺序：逆序回滚第 5 步（见 mvp2-migration-plan.md §3.1），在
--   P2_revert_status_values.sql 之后、P1_drop_student_intent.sql 之前执行。
-- 前置条件：P5 尚未执行；若 expected_industry_v1 已被 P5 删除，
--   下方改名守卫会跳过、列不会回来，此时改走 P5_restore_expected_industry_v1.sql。
-- 不可逆点提示：DROP COLUMN expected_industry 会丢弃 P2-3 的回填结果，
--   旧原文只保留在 expected_industry_v1 与迁移前备份中。
-- ============================================================================

-- ============ M-3 结构复位（撤销 P1-2 -> P1-1，并等价撤销 P2-3）============
-- 1. 先删 JSON 新列（存在才删）；删列即丢弃 P2-3 的回填结果，故无需单独反向 UPDATE
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry') > 0,
               'ALTER TABLE holland_profile DROP COLUMN expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 2. 再把旧列名改回原位（存在才改）
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') > 0,
               'ALTER TABLE holland_profile RENAME COLUMN expected_industry_v1 TO expected_industry', 'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 校验：预期返回 1 行，DATA_TYPE = varchar
SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
   AND COLUMN_NAME IN ('expected_industry', 'expected_industry_v1');
