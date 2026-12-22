-- ============================================================================
-- 脚本名：rollback/P5_restore_expected_industry_v1.sql
-- 覆盖步骤：P5 不可逆点（§2.7，M-3 步骤 4 DROP COLUMN expected_industry_v1）的唯一回滚路径
-- 执行顺序：仅在 P5 已执行后使用；P5 之前请走 P2_revert_status_values.sql 的段 3。
-- 前置条件：t13_backup.holland_profile 已由 backup_before_t13.sql 生成且非空；
--   0 行则无法回滚，只能整库恢复。
-- 不可逆点提示（执行前必须写进回滚记录）：
--   1. 快照之后新增的画像行没有备份对应行，回填后 expected_industry_v1 为 NULL，属预期；
--   2. 回填的是迁移前原文，P4/P5 期间通过意向端点写入的新行业不会回填到旧列；
--   3. 是否删 JSON 列、是否改回 holland_profile 写路径需评审决定，本脚本不自动做。
-- ============================================================================

-- 前提：t13_backup.holland_profile 已由 backup_before_t13.sql 生成且非空
SELECT COUNT(*) FROM t13_backup.holland_profile;   -- 0 行则无法回滚，只能整库恢复

-- 步骤 1：重建旧列（存在则跳过），类型与 MVP1 一致
SET @sql := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holland_profile'
                  AND COLUMN_NAME = 'expected_industry_v1') = 0,
               'ALTER TABLE holland_profile ADD COLUMN expected_industry_v1 VARCHAR(128) NULL COMMENT ''MVP1 原列，P5 回滚重建'' AFTER expected_industry',
               'DO 0');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 步骤 2：按 student_id 从快照回填原文
UPDATE holland_profile h
  JOIN t13_backup.holland_profile b ON b.student_id = h.student_id
   SET h.expected_industry_v1 = b.expected_industry;

-- 步骤 3：校验差异必须 0 行（只比对快照内存在的学生）
SELECT COUNT(*) AS diff_rows
  FROM holland_profile h
  JOIN t13_backup.holland_profile b ON b.student_id = h.student_id
 WHERE NOT (h.expected_industry_v1 <=> b.expected_industry);
