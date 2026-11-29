# 简易百科词条管理系统

软件工程小组作业。当前版本支持搜索已发布词条和查看详情。

## 本地启动

1. 使用 JDK 17 和本机 MySQL 8.0。用 IntelliJ IDEA 打开项目的 `pom.xml`。
2. 在 MySQL Workbench 依次执行 `database/001_articles.sql` 和 `database/demo-data.sql`，建库并导入示例词条。
3. 创建本机 MySQL 账号 `wiki`，授予它读取 `simple_wiki.articles` 的权限。
4. 启动前在本机设置环境变量 `WIKI_DB_PASSWORD`。数据库默认连接 `127.0.0.1:3306/simple_wiki`。
5. 在项目目录运行 `./mvnw spring-boot:run`。Windows PowerShell 使用 `.\mvnw.cmd spring-boot:run`。
6. 浏览器打开 http://127.0.0.1:8080，搜索「蒸腾」，点开「蒸腾作用」，确认能看到正文。

数据库密码留在本机。