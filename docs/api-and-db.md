# 最小接口与数据库改动约定（首版）

## 一、数据库升级与权限

### 1. 升级顺序
- **已初始化过旧库（已有 `001_articles.sql` 和 `demo-data.sql`）**：
  1. 执行 `database/002_articles_workflow.sql`（给 `articles` 表追加提交人、审核人、驳回原因与时间戳字段）
  2. 使用 MySQL `root` 执行 `database/003_wiki_privileges.sql`（为 `wiki` 账号授予 `SELECT, INSERT, UPDATE` 权限）
  3. （可选，推荐演示前执行）执行 `database/004_demo_workflow_data.sql` 补充各状态演示词条
- **全新建库**：
  1. `database/001_articles.sql`
  2. `database/002_articles_workflow.sql`
  3. `database/demo-data.sql`
  4. `database/004_demo_workflow_data.sql`（可选，补充完整演示词条）
  5. 创建 `wiki` 账号并执行 `database/003_wiki_privileges.sql`

### 2. 新增字段说明（`articles` 表）
- `author_username` / `author_name`：提交人账号与显示名称（由服务端从已登录会话写入）
- `reviewer_username` / `reviewer_name`：审核员账号与显示名称（审核时由服务端从已登录会话写入）
- `reject_reason`：驳回原因（仅驳回时写入，审核通过时为 `NULL`）
- `created_at` / `updated_at` / `reviewed_at`：提交时间、更新时间、审核时间

---

## 二、本地演示账号与角色

后端通过 `HttpSession`（`JSESSIONID` Cookie）维护登录状态，支持 3 种角色：

| 账号 | 密码 | 显示名称 | 角色 | 权限范围 |
| --- | --- | --- | --- | --- |
| 未登录 | - | 游客 | `GUEST` | 仅可搜索与查看已发布词条（`PUBLISHED`） |
| `editor01` | `123456` | 词条编辑01 | `EDITOR` | 公开查阅 + 提交词条 + 查看本人提交结果 |
| `editor02` | `123456` | 词条编辑02 | `EDITOR` | 公开查阅 + 提交词条 + 查看本人提交结果 |
| `reviewer01` | `123456` | 内容审核01 | `REVIEWER` | 公开查阅 + 查看待审列表 + 审核通过 / 驳回 |

---

## 三、接口清单

### 1. 登录与身份接口

#### `GET /api/auth/me`
获取当前会话用户（未登录返回 `GUEST`，状态码 `200`）。
```json
{
  "authenticated": false,
  "username": "guest",
  "displayName": "游客",
  "role": "GUEST"
}
```

#### `POST /api/auth/login`
使用演示账号登录并建立服务端会话。
- 请求：
```json
{
  "username": "editor01",
  "password": "123456"
}
```
- 成功响应 `200 OK`：
```json
{
  "authenticated": true,
  "username": "editor01",
  "displayName": "词条编辑01",
  "role": "EDITOR"
}
```
- 失败：缺参数返回 `400`，账号或密码错误返回 `401`。

#### `POST /api/auth/logout`
退出登录并销毁服务端会话，返回 `200 OK`（游客信息）。

---

### 2. 公开查阅接口（游客可用，仅返回 `PUBLISHED`）

- `GET /api/articles?q=关键词`：按标题或摘要检索已发布词条，返回 `[{ "id", "title", "summary" }]`。
- `GET /api/articles/published`：列出已发布词条摘要列表，用于首页浏览区展示。
- `GET /api/articles/{id}`：获取单条已发布词条详情 `{ "id", "title", "summary", "body" }`；不存在或非 `PUBLISHED`（含 `PENDING` / `REJECTED`）一律返回 `404`。

---

### 3. 提交与审核接口

#### (1) 提交词条 `POST /api/articles`
- 权限：仅 `EDITOR`（游客 `401`，审核员 `403`）。
- 规则：后端校验字段合法性，强制写入 `status = PENDING`，自动生成唯一 `slug`，提交人从已登录会话获取。
- 请求：
```json
{
  "title": "光合作用",
  "summary": "植物利用光能将二氧化碳和水转化为有机物并释放氧气的过程。",
  "body": "光合作用主要发生在叶绿体中，分为光反应和暗反应两个阶段。"
}
```
- 响应 `201 Created`：
```json
{
  "id": 2,
  "slug": "art-7d4f2e1c9b3a4012",
  "title": "光合作用",
  "summary": "植物利用光能将二氧化碳和水转化为有机物并释放氧气的过程。",
  "body": "光合作用主要发生在叶绿体中，分为光反应和暗反应两个阶段。",
  "status": "PENDING",
  "authorUsername": "editor01",
  "authorName": "词条编辑01",
  "reviewerUsername": null,
  "reviewerName": null,
  "rejectReason": null,
  "createdAt": "2026-11-30T14:35:00",
  "updatedAt": "2026-11-30T14:35:00",
  "reviewedAt": null
}
```

#### (2) 查看本人提交结果 `GET /api/articles/mine`
- 权限：仅 `EDITOR`（游客 `401`，审核员 `403`）。
- 行为：仅返回 `author_username` 等于当前登录用户的词条列表，按 `created_at DESC, id DESC` 排序。
- 响应 `200 OK`：上述词条对象数组（含 `status`、`rejectReason`、`reviewerName`、`reviewedAt`）。

#### (3) 查看待审列表 `GET /api/articles/pending`
- 权限：仅 `REVIEWER`（游客 `401`，编辑者 `403`）。
- 行为：返回所有 `status = 'PENDING'` 的词条，按 `created_at ASC, id ASC` 排序。
- 响应 `200 OK`：上述词条对象数组。

#### (4) 审核通过 `POST /api/articles/{id}/approve`
- 权限：仅 `REVIEWER`（游客 `401`，编辑者 `403`）。
- 请求：无请求体（或空 `{}`）。
- 行为：仅当 `status = 'PENDING'` 时更新为 `PUBLISHED`，记录当前审核员与 `reviewed_at`，清空 `reject_reason`。
- 响应：
  - 成功：`200 OK`，返回更新后的词条对象（`status = "PUBLISHED"`）。
  - 词条不存在：`404 Not Found`。
  - 词条已处于 `PUBLISHED` 或 `REJECTED`：`409 Conflict`（不允许重复审核并改写结果）。

#### (5) 审核驳回 `POST /api/articles/{id}/reject`
- 权限：仅 `REVIEWER`（游客 `401`，编辑者 `403`）。
- 请求：
```json
{
  "reason": "定义不够准确，请补充作用机理与示例后再提交。"
}
```
- 校验：`reason` 去除空白后须为 1~500 字，否则 `400 Bad Request`。
- 行为：仅当 `status = 'PENDING'` 时更新为 `REJECTED`，保存 `reject_reason`，记录审核员与 `reviewed_at`。
- 响应：
  - 成功：`200 OK`，返回更新后的词条对象（`status = "REJECTED"`）。
  - 词条不存在：`404 Not Found`。
  - 词条已处理：`409 Conflict`（不允许重复审核并改写结果）。
