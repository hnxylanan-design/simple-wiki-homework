# 简易百科词条管理系统

软件工程小组作业（JDK 17 + Spring Boot 3.5 + MyBatis + MySQL 8.0）。

## 首版范围说明

- **已实现**：公开查阅（搜索与查看已发布词条）、三角色会话登录与服务端鉴权（游客 / 编辑者 / 审核员）、词条提交（`PENDING`）、查看本人提交结果与驳回原因、待审列表审核通过（`PUBLISHED`）与驳回（`REJECTED`）、防重复审核保护（`409 Conflict`）。
- **后续迭代**：评论、点赞收藏、分类与版本回滚、重复词条合并、数据抓取脚本（当前以手工准备的示例数据完成验收）。
- 接口与数据库改动详情见 [docs/api-and-db.md](docs/api-and-db.md)。

---

## 一、环境准备

- **JDK 17**
- **MySQL 8.0**（本机默认监听 `127.0.0.1:3306`）
- **Maven Wrapper**：直接使用仓库自带 `./mvnw`（macOS/Linux）或 `.\mvnw.cmd`（Windows），无需本机单独安装 Maven。

---

## 二、数据库初始化与升级顺序

> 数据库密码**只留在本机**，不要写进仓库配置文件或提交到 Git。

### 情况 A：从零全新建库（新克隆仓库的同学）

在 MySQL Workbench（以 `root` 连接）依次执行以下脚本：

1. [database/001_articles.sql](database/001_articles.sql)：创建 `simple_wiki` 库和基础 `articles` 表。
2. [database/002_articles_workflow.sql](database/002_articles_workflow.sql)：追加提交人、审核员、驳回原因与时间戳字段及索引。
3. [database/demo-data.sql](database/demo-data.sql)：导入基础已发布词条「蒸腾作用」。
4. [database/004_demo_workflow_data.sql](database/004_demo_workflow_data.sql)（推荐）：导入已发布、待审核、已驳回三类完整演示词条。

### 情况 B：已经跑过 `001` 和 `demo-data.sql` 的同学（升级现有库）

无需删库重建，只需按顺序执行：

1. [database/002_articles_workflow.sql](database/002_articles_workflow.sql)
2. [database/004_demo_workflow_data.sql](database/004_demo_workflow_data.sql)（可选，已有同标题词条会自动跳过）

---

## 三、演示账号准备

### 1. 数据库应用账号 `wiki`（赋予写入权限）

1. 若尚未创建 `wiki` 账号，使用 MySQL `root` 执行（将 `<你的本机密码>` 替换为本机自设密码）：
   ```sql
   CREATE USER IF NOT EXISTS 'wiki'@'localhost' IDENTIFIED BY '<你的本机密码>';
   ```
   > 提示：如果之前建的是 `'wiki'@'127.0.0.1'` 或 `'wiki'@'%'`，可先执行 `SELECT user, host FROM mysql.user WHERE user = 'wiki';` 确认实际 Host。
2. 执行 [database/003_wiki_privileges.sql](database/003_wiki_privileges.sql)，将 `wiki` 账号权限从仅读取升级为 `SELECT, INSERT, UPDATE`（若 Host 为 `127.0.0.1` 或 `%`，取消注释文件中对应那一行后执行）。

### 2. 系统登录演示账号（内置于服务端）

未登录即 **游客（`GUEST`）**。登录后由服务端 `HttpSession` 维护身份与权限：

| 账号 | 密码 | 显示名称 | 角色 | 可用功能 |
| --- | --- | --- | --- | --- |
| 未登录 | - | 游客 | `GUEST` | 公开搜索与查看已发布词条 |
| `editor01` | `123456` | 词条编辑01 | `EDITOR` | 提交新词条、查看本人提交状态与驳回原因 |
| `editor02` | `123456` | 词条编辑02 | `EDITOR` | 提交新词条、查看本人提交状态与驳回原因 |
| `reviewer01` | `123456` | 内容审核01 | `REVIEWER` | 查看待审列表、审核通过（发布）或驳回并填写原因 |

---

## 四、本地启动命令

进入仓库根目录 `simple-wiki-homework`，设置环境变量 `WIKI_DB_PASSWORD` 后启动（默认连接 `127.0.0.1:3306/simple_wiki`，账号 `wiki`；如需修改地址/用户名可通过 `WIKI_DB_URL`、`WIKI_DB_USER` 覆盖）。

### macOS / Linux（zsh / bash）

```bash
cd simple-wiki-homework
export WIKI_DB_PASSWORD='你的wiki数据库密码'
./mvnw spring-boot:run
```

### Windows PowerShell

```powershell
cd simple-wiki-homework
$env:WIKI_DB_PASSWORD="你的wiki数据库密码"
.\mvnw.cmd spring-boot:run
```

### Windows CMD

```cmd
cd simple-wiki-homework
set WIKI_DB_PASSWORD=你的wiki数据库密码
mvnw.cmd spring-boot:run
```

### IntelliJ IDEA 启动

打开 `pom.xml` 导入 Maven 项目，在 `SimpleWikiApplication` 的 Run Configuration 里添加环境变量 `WIKI_DB_PASSWORD=你的wiki数据库密码` 后直接运行。

启动成功后浏览器访问：<http://127.0.0.1:8080>

---

## 五、验收步骤（对应全部 6 条验收标准）

### 1. 原有「蒸腾作用」正常
1. 不登录（游客身份）打开 <http://127.0.0.1:8080>。
2. 在顶部搜索框输入 `蒸腾` 并点「检索」（或在左侧列表点击「蒸腾作用」），确认能打开完整正文。

### 2. 编辑者提交后，游客搜不到且直接访问详情看不到
1. 点右上角「登录演示账号」，用 `editor01` / `123456` 登录。
2. 在「词条编辑台」填写新词条（例如标题 `牛顿第二定律`、摘要与正文）并点击「提交审核」，右侧「我的提交记录」应立即出现状态「待审核」。
3. 新开一个**浏览器无痕/隐私窗口**（独立游客会话）打开 <http://127.0.0.1:8080>，搜索 `牛顿第二定律` 应提示无结果；直接访问 `http://127.0.0.1:8080/api/articles/<新词条ID>` 应返回 `404`。

### 3. 审核通过后，新窗口游客可搜索并打开正文
1. 回到原窗口退出 `editor01`，登录 `reviewer01` / `123456`。
2. 切到「待审审核」，看到待审词条后点击「审核通过并发布」。
3. 切回无痕窗口（游客），搜索 `牛顿第二定律` 并点开详情，确认能看到完整正文；同时在「词条编辑台」或数据库里该词条状态已为 `PUBLISHED`。

### 4. 驳回后游客仍查不到，提交者可见驳回原因
1. 用 `editor01` 再提交一条词条，记下其 ID 与标题。
2. 切换 `reviewer01` 在「待审审核」点「驳回」，填写驳回原因并确认。
3. 无痕窗口游客搜索该标题查不到、访问 `/api/articles/<ID>` 仍为 `404`；切换回 `editor01` 登录，在「词条编辑台」右侧「我的提交记录」可看到「已驳回」状态与刚才填写的驳回原因。

### 5. 游客与编辑者直接调用审核接口被拒绝 + 不可重复审核
在终端用 `curl` 验证服务端鉴权（无需打开前端）：

```bash
# 游客未登录调待审/通过接口 -> 返回 401
curl -i -s http://127.0.0.1:8080/api/articles/pending
curl -i -s -X POST http://127.0.0.1:8080/api/articles/1/approve

# 编辑者登录后调审核接口 -> 返回 403
curl -s -c /tmp/ed.cookie -H "Content-Type: application/json" \
  -d '{"username":"editor01","password":"123456"}' \
  http://127.0.0.1:8080/api/auth/login
curl -i -s -b /tmp/ed.cookie http://127.0.0.1:8080/api/articles/pending
curl -i -s -b /tmp/ed.cookie -X POST http://127.0.0.1:8080/api/articles/1/approve

# 审核员对已发布/已驳回词条重复调用 approve/reject -> 返回 409
curl -s -c /tmp/rv.cookie -H "Content-Type: application/json" \
  -d '{"username":"reviewer01","password":"123456"}' \
  http://127.0.0.1:8080/api/auth/login
curl -i -s -b /tmp/rv.cookie -X POST http://127.0.0.1:8080/api/articles/1/approve
```

### 6. 重启后端，已发布词条与审核结果仍保留
在运行后端的终端按 `Ctrl + C` 停止服务并重新启动后，刷新页面并重新登录 `editor01` 与游客检索，确认之前通过的新词条、已驳回记录和驳回原因全部持久保留在 MySQL 中。
