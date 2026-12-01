# 简易百科词条管理系统

软件工程课程作业。游客检索已发布词条，编辑者投稿和重提，审核员发布、驳回、下架并维护分类。首页由 Spring Boot 提供，通过同源 Axios 请求读写 MySQL。

## 技术栈

| 层次 | 实现 |
| --- | --- |
| 后端 | JDK 17、Spring Boot 3.5.16、MyBatis-Plus 3.5.16（分页、条件更新和逻辑删除）、MySQL 8.0 |
| 认证与日志 | BCrypt 密码哈希、HttpSession、HandlerInterceptor 与角色注解、Spring AOP 操作日志 |
| 前端 | Vue 3、Element Plus 中文组件与图标、Axios。单页入口为 `src/main/resources/static/index.html`，依赖通过 unpkg 加载，无需 npm 构建 |
| 数据采集 | Python 3 标准库、中文维基百科 MediaWiki API、可重复导入的 SQL |

## 数据库准备

**从零建库**，在 MySQL Workbench 中用管理员账号执行。按下列顺序操作。

| 顺序 | 脚本或操作 | 用途 |
| --- | --- | --- |
| 1 | `database/001_articles.sql` → `database/002_articles_workflow.sql` | 创建数据库、基础表和审核字段 |
| 2 | 创建本机 `wiki` 账号，执行 `database/003_wiki_privileges.sql` | 为历史版本的词条表授权。003 默认主机为 localhost，按账号实际 Host 修改 |
| 3 | `database/demo-data.sql` → `database/004_demo_workflow_data.sql` | 可选，导入首版公开、待审和驳回样例 |
| 4 | `database/005_course_upgrade.sql` | 新建用户和分类表，预置五个分类，升级词条表。此结构迁移仅执行一次 |
| 5 | `database/006_wiki_privileges_v2.sql` | 为三张表授予 SELECT、INSERT、UPDATE。默认 Host 为 127.0.0.1，须与账号一致 |
| 6 | 生成并执行 `database/007_crawled_articles.sql` | 可选，导入有来源链接的百科词条，生成方式见下节 |

**升级现有库**，从第一个尚未执行的结构迁移继续。仅完成 001 的库先补 002；已完成 001～004 的库从 005 开始；已通过阶段一连库验收的库可直接运行阶段二页面，并按需导入 007。若需创建数据库账号，可在 Workbench 的“用户和权限”中创建，数据库密码保存在本机环境变量中。

## 采集维基百科演示数据

从项目根目录执行，需能访问中文维基百科。默认只生成 UTF-8 SQL 文件。

```bash
python3 scripts/crawl_wiki.py
```

脚本按五个分类依次请求 18 个预设词条，相邻请求间隔 1.5 秒（遇到 `429` 或 `503` 时按 `Retry-After` 自动退避重试）。全部成功后才替换 `database/007_crawled_articles.sql`。失败时终端会指出词条和原因，已有文件保留。可用 Workbench 打开生成文件执行。每条按维基页面编号生成 slug，按 slug 或标题去重，重复导入也会跳过已下架的同名词条。

如需在生成后立即导入，先在当前终端设置 `WIKI_DB_PASSWORD`，确保 `mysql` 客户端在 PATH 中，然后执行：

```bash
python3 scripts/crawl_wiki.py --import-db
```

默认使用 TCP 连接 `127.0.0.1:3306/simple_wiki`，账号为 `wiki`。导入器支持 `WIKI_DB_HOST`、`WIKI_DB_PORT`、`WIKI_DB_USER`。密码通过子进程环境传入。生成 SQL 时会保留原文链接，详情页注明贡献者来源、节选处理和许可。[MediaWiki 文本提取接口](https://www.mediawiki.org/wiki/Extension:TextExtracts#API) · [维基媒体内容使用条款](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use/en#7._Licensing_of_Content)

## 启动与登录

在 IDEA 中为 `SimpleWikiApplication` 设置环境变量 `WIKI_DB_PASSWORD`，选择 JDK 17 运行。也可在已设置该变量的终端从仓库根目录执行 `./mvnw spring-boot:run`（Windows 使用 `mvnw.cmd spring-boot:run`）。后端连接串和账号可通过 `WIKI_DB_URL`、`WIKI_DB_USER` 覆盖。打开 <http://127.0.0.1:8080/>。浏览器需要能访问 unpkg。

启动时会补齐演示用户。登录框的快捷按钮填入账号和密码，再点“登录”。`editor01`、`editor02` 是编辑者，`reviewer01` 是审核员，初始密码均为 `123456`。用户表保存 BCrypt 哈希，登录身份由服务端会话维护。

## 前后端联调验收

1. **响应格式与公开浏览。** 游客打开首页，按关键词和分类筛选，按回车检索，切换页码及每页条数，再点重置。开发者工具 Network 中检查 `GET /api/articles/page` 返回 HTTP 200，JSON 的 `code=200`，列表在 `data.records`，分页信息在 `data.total/size/current/pages`。检查控制台和 CDN 资源加载情况。
2. **详情与来源。** 打开已发布词条，在新窗口用 `/?id=词条编号` 打开同一正文。导入 007 后选择“百科采集”记录，核对分类、摘要、全文和原文外链。用不存在的编号验证 404 提示。
3. **投稿与隔离。** 用 editor01 尝试空表单，再提交有效词条。检查 HTTP 201、`code=201`、`data.status=PENDING`，本人列表出现新记录。用 editor02 登录验证看不到该记录；在独立游客窗口直接查看该编号应返回 404。
4. **驳回与重提。** 用 reviewer01 查看待审角标、队列和全文，验证空驳回原因被阻止，再填写原因并驳回。editor01 应能看到驳回原因、审核员和时间；“填入表单重提”后修改并提交，产生新编号，原记录保留。
5. **发布与下架。** 审核通过新记录，角标和队列同步刷新，游客能搜索并打开。用审核员会话再次对同一编号调用 approve 应返回 409。然后在公开表格点“下架”，先取消一次再确认，验证游客详情返回 404。后端也允许对待审编号直接调用 offline。
6. **分类。** 审核员新建分类并设置排序值，验证公开筛选和投稿下拉更新。重复名称返回 409；删除无引用分类后列表移除。尝试删除仍被有效词条引用的分类应返回 409。
7. **鉴权与持久化。** 游客进入受限视图应得到登录提示，直接调用 mine 或 pending 返回 401；编辑者调用审核或分类写接口返回 403。退出后刷新确认游客身份。重启应用，检查已发布词条、本人提交及审核结果仍在，服务端日志包含方法、用户名、耗时和状态。

完整路由、请求字段与错误语义见 [API 与数据库约定](docs/api-and-db.md)。
