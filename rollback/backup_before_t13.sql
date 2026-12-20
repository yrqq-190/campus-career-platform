-- ============================================================================
-- 脚本名：rollback/backup_before_t13.sql
-- 覆盖步骤：全部变更的兜底（P0-7 迁移前备份）
-- 执行顺序：最先执行——必须成功且校验通过，才允许进 P1
-- 前置条件：mysql / mysqldump 客户端可用；库名取 application-mysql.yml 默认值 campus_career，
--   连接参数按实际环境替换（-h / -P / -u；口令由 -p 交互输入，不写进仓库）。
-- 不可逆点提示：本脚本本身不删除任何东西；但缺了它，P5 之后将没有任何回滚依据。
-- 说明：扩展名为 .sql，正文是 PowerShell 可执行命令，用于产出备份文件与 t13_backup 库。
-- ============================================================================

# 1) 全库快照（含结构 + 数据 + 例程 + 触发器），文件名带时间戳
mysqldump -h 127.0.0.1 -P 3306 -u root -p `
  --single-transaction --quick --routines --triggers --events `
  --set-gtid-purged=OFF --default-character-set=utf8mb4 `
  campus_career > backup_before_t13_20261219.sql

# 2) 另存一份到独立库 t13_backup，供 P5 回滚按 student_id 回填旧列
mysql -h 127.0.0.1 -P 3306 -u root -p -e "DROP DATABASE IF EXISTS t13_backup; CREATE DATABASE t13_backup DEFAULT CHARACTER SET utf8mb4;"
mysqldump -h 127.0.0.1 -P 3306 -u root -p --single-transaction --no-create-db --default-character-set=utf8mb4 `
  campus_career | mysql -h 127.0.0.1 -P 3306 -u root -p t13_backup

# 3) 校验：两份计数必须与 P0-3 基线一致
mysql -h 127.0.0.1 -P 3306 -u root -p -e "SELECT COUNT(*) FROM campus_career.interview_note; SELECT COUNT(*) FROM t13_backup.interview_note;"
