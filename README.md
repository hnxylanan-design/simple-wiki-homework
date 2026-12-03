# 简易百科词条管理系统

软件工程课程作业。游客可搜索、阅读和对比历史版本。注册后可评论、收藏、反馈问题并申请编辑资格。编辑者投稿和修订，审核员审核与反馈，管理员维护分类、合并和回退。Spring Boot 托管 Vue 页面，同源接口读写 MySQL。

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

结构迁移由数据库管理员执行。所有脚本默认操作 `simple_wiki`，使用 MySQL 8.0。运行前建议为实际使用的数据库备份，并在升级期间暂停写入。

| 现有数据库状态 | 执行脚本 |
| --- | --- |
| 全新数据库 | `001_articles.sql` → `002_articles_workflow.sql` → `005_course_upgrade.sql`，之后执行下面四项结构迁移 |
| 已完成旧版结构（含 005） | `008_article_versions.sql` → `010_accounts_and_governance.sql` → `012_maintenance.sql` → `014_feature_enhancements.sql` |
| 已完成 012 / 013 | `014_feature_enhancements.sql` → `015_feature_enhancement_privileges.sql` |
| 未完成 005 的旧库 | 先补上缺少的旧结构（`001`、`002`、`005`），再执行下面四项结构迁移 |

`002`、`005`、`008`、`010`、`012`、`014` 各执行一次。旧词条的 ID、slug、状态与内容会保留，已发布词条会登记为 v1。建好结构后执行权限脚本 `006`、`009`、`011`、`013`、`015`。它们可重复执行，默认账号为 `'wiki'@'127.0.0.1'`。如组员的账号主机为 `localhost` 或 `%`，先同步修改这几个权限文件中的主机名。

### 首次搭建

在仓库根目录使用数据库管理员账号导入。演示数据可选，包内附带采集结果，无需联网重抓。

```bash
cat database/001_articles.sql database/002_articles_workflow.sql database/005_course_upgrade.sql \
    database/demo-data.sql database/004_demo_workflow_data.sql database/007_crawled_articles.sql \
    database/008_article_versions.sql database/010_accounts_and_governance.sql database/012_maintenance.sql \
    database/014_feature_enhancements.sql \
  | mysql -u root -p --default-character-set=utf8mb4 --binary-mode
```

用管理员在 MySQL 中创建 `wiki` 账号。将示例密码换成自定义密码，并用下方命令授权。

```sql
CREATE USER IF NOT EXISTS 'wiki'@'127.0.0.1' IDENTIFIED BY '你的wiki密码';
```

```bash
cat database/006_wiki_privileges_v2.sql database/009_article_version_privileges.sql \
    database/011_account_governance_privileges.sql database/013_maintenance_privileges.sql \
    database/015_feature_enhancement_privileges.sql \
  | mysql -u root -p
```

### 升级已有数据库

核对旧库当前版本，按编号继续执行尚未应用的结构迁移，再运行上面的授权命令。已经完成 012 / 013 的库从 014 开始，先变更结构并初始化题库，再用 015 更新应用账号权限。原数据继续使用，演示数据文件无需重跑。

```bash
cat database/008_article_versions.sql database/010_accounts_and_governance.sql database/012_maintenance.sql \
    database/014_feature_enhancements.sql \
  | mysql -u root -p --default-character-set=utf8mb4 --binary-mode
```

Windows 用户可以在 MySQL Workbench 使用同样的顺序打开并执行 SQL 文件。阶段一旧版权限文件 `003` 已由 `006` 接替。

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

> **前端说明**：Spring Boot 托管 `src/main/resources/static/` 中的打包产物。若静态产物已与当前前端源码同步，可直接运行后端。修改前端源码后，重新构建再验收：

```bash
cd frontend
npm install
npm run dev      # 启动 Vite 热更新开发服务器（http://127.0.0.1:5173/，自动代理 /api 到 8080）
npm run build    # 将打包结果输出到 src/main/resources/static/ 供 Spring Boot 直接托管
```

启动时会补齐演示用户。登录框的「演示账号」按钮会填入固定演示凭据，「本机历史账号」只填用户名。`editor01`、`editor02` 是编辑者，`reviewer01` 是审核员，初始密码均为 `123456`。普通账户可直接注册。需要演示后台维护时，首次启动前设定至少 8 个字符的 `WIKI_ADMIN_PASSWORD`，系统会创建 `admin01`。此变量用于首次创建，后续可在个人中心修改管理员密码。IDEA 和 Windows 可用与 `WIKI_DB_PASSWORD` 相同的方式设置环境变量。

## 演示与验收

个人中心通过 `PUT /api/auth/profile` 只保存昵称，当前邮箱只读。邮箱换绑和模拟验证码登录默认关闭。仅在独立演示环境中显式设置 `WIKI_DEMO_EMAIL_CODE=true`，并从本机回环地址访问时，登录框才会显示「模拟验证码登录」，个人中心的「换绑邮箱（模拟验证码）」才可操作。模拟验证码直接显示在页面上，有效期 5 分钟，60 秒后可重新获取。

1. **检索与修订。** 首页可按标题、别名、摘要或正文关键词搜索，结果高亮命中词并展示正文片段。可切换分类、翻页并重置。顶部「最近更改」支持按时间、分类和编辑者筛选，也可直接打开历史版本或对比上一版。用旧分享链接 `/?id=词条编号` 打开已有词条。编辑者点击「发起修订」，修改正文并填写修改说明，保存草稿后可从「我的投稿」继续，再提交审核。审核员在「词条审核」点词条标题看差异，可填写理由驳回或通过。游客可在同一地址看到发布后的新版，并在「历史版本」里比较。
2. **账号与治理。** 注册普通账号，在「个人中心 → 编辑者资格」完成 10 道单选题，80 分及格，再提交申请。另开独立会话用审核员审批。回到申请人会话点「刷新进度」或重新访问，进入创作中心提交修订，再用审核员发布。浏览词条时也可收藏、发评论、点赞或提交「纠错 / 举报」。审核员在「纠错举报」填写处理反馈。提交人的「站内通知」和「纠错与举报」会显示词条反馈结果。讨论区可单独举报评论，审核员从「纠错举报 → 评论举报审核」按评论集中处理。
3. **后台维护。** 用 `admin01` 新增父子分类，在「分类与归类」勾选词条并改分类。「合并与回退」先选对象并查看影响，再确认操作。旧词条地址跳转到主词条，来源正文可在主词条的「历史版本 → 归档」查看。回退后的内容以新版本发布，原版本仍可比较。维护记录列明操作、人员与时间。
4. **本机账号与注销。** 在「个人中心 → 资料与密码」切换历史账号、删除本机记录或注销账号。注销需要当前密码及二次确认，已发布贡献和评论保留并匿名化。

主要新增接口包括 `GET /api/articles/recent-changes`、`POST /api/auth/deactivate`、`/api/editor-applications/quiz/{status,start,submit}`、`POST /api/comments/{id}/reports` 和 `/api/comment-reports` 审核接口。

自动验收脚本需要 Python 3，会在连接的**演示数据库**写入测试词条、账户和审核记录，并注销脚本创建的一个测试账号。阶段一覆盖搜索排序与正文片段，阶段二覆盖资料更新、答题、评论举报、最近更改和注销，并根据当前开关验证邮箱接口返回 403，或验证模拟换绑、登录及注销后验证码失效。阶段三覆盖归档词条的别名搜索与最近更改可见性。为脚本设置演示管理员密码后，在项目根目录运行下列命令。用 `--origin` 可指定其他端口，`--through 1` 或 `--through 2` 可只跑前面阶段。

```bash
python3 scripts/verify_workflows.py --origin http://127.0.0.1:8080
```

丰富演示数据和专项边界验证都经由 HTTP API。请使用已执行迁移至 015 的隔离演示库。首次创建演示子分类和专项管理员测试需要配置 `WIKI_ADMIN_PASSWORD`。如果更改过审核员密码，另设 `WIKI_REVIEWER_PASSWORD`。填充脚本可重复执行，演示账号密码为 `DemoPass2026!`。专项验证要求关闭模拟验证码，会新建边界样本并注销其创建的测试用户。确认隔离库仅有 `reviewer01` 一个审核员时，可加 `--check-last-reviewer` 验证其注销保护。

```bash
python3 scripts/seed_rich_demo.py --origin http://127.0.0.1:8080
python3 scripts/test_security_and_edges.py --origin http://127.0.0.1:8080 --check-last-reviewer
```

修改代码后先运行 `npm --prefix frontend run build`，再用 JDK 17 运行 `./mvnw package`（Windows 使用 `.\mvnw.cmd package`）。静态产物按仓库约定随源码提交。

页面入口与布局见 [前端页面与组件](docs/frontend-ui.md)。接口、数据和版本规则见 [API 与数据库约定](docs/api-and-db.md)。
