-- 请使用 MySQL root 账号执行，为应用账号 wiki 补充写入权限（保留原有 SELECT 权限）。
-- 执行前可先运行下面这句确认你本机 wiki 账号的 Host（常见为 localhost、127.0.0.1 或 %）：
-- SELECT user, host FROM mysql.user WHERE user = 'wiki';
--
-- 如果你的账号不是 'wiki'@'localhost'，请改为对应的 host 再执行：
GRANT SELECT, INSERT, UPDATE ON simple_wiki.articles TO 'wiki'@'localhost';
-- GRANT SELECT, INSERT, UPDATE ON simple_wiki.articles TO 'wiki'@'127.0.0.1';
-- GRANT SELECT, INSERT, UPDATE ON simple_wiki.articles TO 'wiki'@'%';

FLUSH PRIVILEGES;
