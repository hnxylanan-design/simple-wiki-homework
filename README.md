# 简易百科词条管理系统

软件工程课程作业。游客检索已发布词条，编辑者投稿和重提，审核员发布、驳回、下架并维护分类。首页由 Spring Boot 提供，通过同源 Axios 请求读写 MySQL。

## 技术栈

| 层次 | 实现 |
| --- | --- |
| 后端 | JDK 17、Spring Boot 3.5.16、MyBatis-Plus 3.5.16（分页、条件更新和逻辑删除）、MySQL 8.0 |
| 认证与日志 | BCrypt 密码哈希、HttpSession、HandlerInterceptor 与角色注解、Spring AOP 操作日志 |
| 前端 | Vue 3、Vue Router、Element Plus 中文组件与图标、Axios（Vite 工程化源码位于 `frontend/`，构建产物输出至 `src/main/resources/static/`） |
| 数据采集 | Python 3 标准库、中文维基百科 MediaWiki API、可重复导入的 SQL |

## 团队 Git 分支与提交规范

> [!IMPORTANT]
> **严禁直接向 `dev`（或 `main`）主分支提交（`commit`）或推送（`push`）代码！**
> 所有组员在开发新功能、修改样式或修复问题时，必须先从最新 `dev` 切出**个人侧分支**，完成后推送到各自远端分支并通过 **Pull Request（PR）** 合并回 `dev`。

1. **分支命名建议**：按 `类型/成员-内容` 命名，避免冲突：
   - 新功能：`feat/<你的名字>-<模块>`（如 `feat/zhangsan-upload`）
   - 修缺陷：`fix/<你的名字>-<问题>`（如 `fix/lisi-review-filter`）
   - 文档/样式：`docs/<你的名字>-<说明>`、`style/<你的名字>-<说明>`
2. **标准提交流程**：
   ```bash
   # 1) 先同步远端主分支最新代码
   git fetch origin

   # 2) 基于 origin/dev 新建并切换到个人侧分支（不要在 dev 上直接改）
   git checkout -b feat/你的名字-模块 origin/dev

   # 3) 开发、自测并提交到当前侧分支
   git status
   git add <修改的文件>
   git commit -m "feat: 说明本次改动内容"

   # 4) 推送到自己的远端侧分支（严禁 git push origin dev）
   git push -u origin feat/你的名字-模块
   ```
3. **合并方式**：推送后在 GitHub 仓库页面创建 **Pull Request**（`你的侧分支 -> dev`），经组内复核并通过编译/打包检查后合并；不要在本地合并后强推 `dev`。
4. **防误操作保护（强烈建议）**：
   - **本地 Git 钩子**：仓库已提供 [`.githooks/pre-commit`](.githooks/pre-commit) 与 [`.githooks/pre-push`](.githooks/pre-push)，组员克隆后执行一次即可在本地拦截对 `dev` / `main` 的直接提交或推送：
     ```bash
     git config core.hooksPath .githooks
     ```
   - **远端仓库保护**：建议仓库管理员在 GitHub `Settings -> Branches -> Branch protection rules` 为 `dev`（以及如有保留的 `main`）开启 **Require a pull request before merging**（并勾选禁止绕过规则），从远端彻底阻止直接 push 到主分支。

## 环境要求

- **运行项目必需**：
  - **JDK 17**（无需单独安装 Maven，仓库自带 `mvnw` / `mvnw.cmd`，首次运行会自动下载 Maven 及依赖）。
  - **MySQL 8.0**（需先在本机安装并启动数据库服务，默认监听 `127.0.0.1:3306`；建表脚本使用了 MySQL 8.0 的 `utf8mb4_0900_ai_ci`）。
  - **无需安装 Node.js**：前端构建产物已打包至 `src/main/resources/static/`，直接启动后端即可访问完整页面。
- **仅在改代码或重抓数据时需要**：
  - 修改前端源码（`frontend/`）：需要 **Node.js + npm**。
  - 重新抓取维基词条（`scripts/crawl_wiki.py`）：需要 **Python 3**（仅使用标准库，无需 `pip install`）和可访问中文维基百科的网络；若使用 `--import-db`，本机需有 `mysql` 命令行客户端。

## 数据库准备

> [!NOTE]
> 仓库 `database/` 目录下已经附带了建表脚本与全部基础测试数据（包括 `demo-data.sql`、`004_demo_workflow_data.sql` 以及已提前采集好的 `007_crawled_articles.sql` 共 18 篇百科词条）。**组员克隆仓库后无需重新运行爬虫或连接维基百科**，只需按下列步骤把 SQL 脚本导入各自本机的 MySQL 即可使用这些数据。

**从零建库（首次搭建）**：使用 MySQL 管理员账号（如 `root`）按顺序执行。

| 顺序 | 脚本或操作 | 用途 |
| --- | --- | --- |
| 1 | `database/001_articles.sql` → `database/002_articles_workflow.sql` → `database/005_course_upgrade.sql` | 创建 `simple_wiki` 库、三张业务表、审核字段及 5 个默认分类。`002` 和 `005` 仅执行一次，勿重复运行 |
| 2 | 创建应用账号 `'wiki'@'127.0.0.1'`，执行 `database/006_wiki_privileges_v2.sql` | 为 `users`、`categories`、`articles` 三张表授予 `SELECT, INSERT, UPDATE`。MySQL 8.0 不能靠 `GRANT` 自动建号，需先用 `CREATE USER` 建号，且主机须与 `006` 脚本一致 |
| 3 | `database/demo-data.sql` → `database/004_demo_workflow_data.sql` → `database/007_crawled_articles.sql` | 推荐导入，提供 24 条基础测试词条（含 1 条基础样例、5 条流转样例、18 条已采集的维基百科词条）。支持重复导入不插重，`007` 须在 `005` 之后执行 |

> `database/003_wiki_privileges.sql` 为阶段一旧版单表授权脚本（默认主机为 `localhost`），从零建库时直接执行步骤 2 的 `006_wiki_privileges_v2.sql` 即可，无需再执行 `003`。

**方式一：命令行一键导入（macOS / Linux，在仓库根目录执行，按提示输入 `root` 密码）**

```bash
# 1. 建库建表并导入全部基础测试数据（不含 003）
cat database/001_articles.sql \
    database/002_articles_workflow.sql \
    database/005_course_upgrade.sql \
    database/demo-data.sql \
    database/004_demo_workflow_data.sql \
    database/007_crawled_articles.sql \
  | mysql -u root -p --default-character-set=utf8mb4 --binary-mode

# 2. 创建 wiki 账号并授权（把下面的 '你的wiki密码' 替换为自定义密码）
mysql -u root -p -e "CREATE USER IF NOT EXISTS 'wiki'@'127.0.0.1' IDENTIFIED BY '你的wiki密码'; FLUSH PRIVILEGES;"
mysql -u root -p < database/006_wiki_privileges_v2.sql
```

**方式二：使用 MySQL Workbench 图形化导入（Windows / macOS 通用）**

1. 用 `root` 连接本机 MySQL，按上表第 1 步顺序打开并执行 `001` → `002` → `005`。
2. 在查询窗口执行建账号语句（或通过 Workbench 的“用户和权限”创建 `wiki`，Host 填 `127.0.0.1`）：
   ```sql
   CREATE USER IF NOT EXISTS 'wiki'@'127.0.0.1' IDENTIFIED BY '你的wiki密码';
   FLUSH PRIVILEGES;
   ```
   （若账号 Host 填的是 `localhost` 或 `%`，请同步修改 `database/006_wiki_privileges_v2.sql` 中的主机名后再执行。）
3. 打开并执行 `database/006_wiki_privileges_v2.sql`。
4. 依次打开并执行 `demo-data.sql` → `004_demo_workflow_data.sql` → `007_crawled_articles.sql`。

**升级现有库**：从第一个尚未执行的结构迁移继续。仅完成 `001` 的库先补 `002`；已完成 `001`～`004` 的库从 `005` 开始（再执行 `006` 补齐三表权限）；已通过阶段一连库验收的库可直接按需导入 `007`。

## 采集维基百科演示数据（可选）

> [!TIP]
> 仓库中已经包含生成好的 `database/007_crawled_articles.sql`。**日常运行和测试不需要执行此步骤**，仅当你需要更新词条或重新生成该 SQL 文件时再运行。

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

启动前请确认本机 MySQL 服务已运行、`8080` 端口未被占用，并设置环境变量 `WIKI_DB_PASSWORD`（即上面为 `wiki` 账号设置的密码）。

> [!IMPORTANT]
> `WIKI_DB_PASSWORD` **没有默认值**，未设置时应用会直接启动失败；且项目**不会自动读取 `.env` 文件**，必须在终端环境变量或 IDEA 运行配置中设置。连接串和账号默认分别为 `jdbc:mysql://127.0.0.1:3306/simple_wiki` 和 `wiki`，可通过 `WIKI_DB_URL`、`WIKI_DB_USER` 覆盖。

- **终端启动**（在仓库根目录执行）：
  ```bash
  # macOS / Linux
  export WIKI_DB_PASSWORD='你的wiki密码'
  ./mvnw spring-boot:run
  ```
  ```powershell
  # Windows PowerShell
  $env:WIKI_DB_PASSWORD="你的wiki密码"
  .\mvnw.cmd spring-boot:run
  ```
  （Windows CMD 可使用 `set WIKI_DB_PASSWORD=你的wiki密码` 后运行 `mvnw.cmd spring-boot:run`。）
- **IDEA 启动**：Project SDK 选择 **JDK 17**，打开 `SimpleWikiApplication` 的运行配置（Run/Debug Configurations），在 `Environment variables` 中添加 `WIKI_DB_PASSWORD=你的wiki密码` 后启动。

启动成功后，浏览器访问 <http://127.0.0.1:8080/>。**请使用 `127.0.0.1` 而非 `localhost`**（后端绑定了 `server.address=127.0.0.1`，部分系统中 `localhost` 若优先解析为 IPv6 `::1` 会无法连接）。

> **前端说明**：如果只是运行和验收项目，**无需执行任何 `npm` 命令**（后端已直接托管 `src/main/resources/static/` 中的打包产物）。仅在需要单独调试或修改前端源码（位于 `frontend/`）时执行：

```bash
cd frontend
npm install
npm run dev      # 启动 Vite 热更新开发服务器（http://127.0.0.1:5173/，自动代理 /api 到 8080）
npm run build    # 将打包结果输出到 src/main/resources/static/ 供 Spring Boot 直接托管
```

启动时会补齐演示用户。登录框的快捷按钮填入账号和密码，再点“登录”。`editor01`、`editor02` 是编辑者，`reviewer01` 是审核员，初始密码均为 `123456`。用户表保存 BCrypt 哈希，登录身份由服务端会话维护。

## 前后端联调验收

1. **响应格式与公开浏览。** 游客打开首页，按关键词和分类筛选，按回车检索，切换页码及每页条数，再点重置。开发者工具 Network 中检查 `GET /api/articles/page` 返回 HTTP 200，JSON 的 `code=200`，列表在 `data.records`，分页信息在 `data.total/size/current/pages`。检查控制台和本地静态资源加载情况。
2. **详情与来源。** 打开已发布词条，复制详情页地址在新窗口打开同一正文，旧的 `/?id=词条编号` 仍可打开。导入 007 后选择“百科采集”记录，核对分类、摘要、全文和原文外链。用不存在的编号验证 404 提示。
3. **投稿与隔离。** 用 editor01 尝试空表单，再提交有效词条。检查 HTTP 201、`code=201`、`data.status=PENDING`，本人列表出现新记录。用 editor02 登录验证看不到该记录；在独立游客窗口直接查看该编号应返回 404。
4. **驳回与重提。** 用 reviewer01 查看待审角标、队列和全文，验证空驳回原因被阻止，再填写原因并驳回。editor01 应能看到驳回原因、审核员和时间。点击“修改并重提”后修改并提交，产生新编号，原记录保留。
5. **发布与下架。** 审核通过新记录，角标和队列同步刷新，游客能搜索并打开。用审核员会话再次对同一编号调用 approve 应返回 409。然后在审核队列的“已发布”列表点“下架”，先取消一次再确认，验证游客详情返回 404。后端也允许对待审编号直接调用 offline。
6. **分类。** 审核员新建分类并设置排序值，验证公开筛选和投稿下拉更新。修改名称和排序后核对公开筛选；重复名称返回 409；删除无引用分类后列表移除。尝试删除仍被有效词条引用的分类应返回 409。
7. **鉴权与持久化。** 游客进入受限视图应得到登录提示，直接调用 mine 或 pending 返回 401；编辑者调用审核或分类写接口返回 403。退出后刷新确认游客身份。重启应用，检查已发布词条、本人提交及审核结果仍在，服务端日志包含方法、用户名、耗时和状态。

页面与组件的维护入口见 [前端页面与组件](docs/frontend-ui.md)。完整路由、请求字段与错误语义见 [API 与数据库约定](docs/api-and-db.md)。
