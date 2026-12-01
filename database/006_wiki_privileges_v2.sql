-- 由管理员执行。若本机账号的主机为 localhost 或 %，请按需替换下列主机名。
GRANT SELECT, INSERT, UPDATE ON simple_wiki.users TO 'wiki'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE ON simple_wiki.categories TO 'wiki'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE ON simple_wiki.articles TO 'wiki'@'127.0.0.1';
FLUSH PRIVILEGES;
