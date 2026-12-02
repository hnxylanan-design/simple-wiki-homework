# API 与数据库约定

## 响应和会话

API 使用 JSON。成功和失败共用 `{code, message, data}`，HTTP 状态与 code 相同。Axios 在页面内部解包 data；以下为浏览器 Network 中可见的原始响应示例。

```json
{"code":200,"message":"成功","data":{"records":[],"total":0,"size":10,"current":1,"pages":0}}
```

```json
{"code":404,"message":"词条不存在","data":null}
```

分页请求的 current、size 是正整数，默认 1、10。records 是当前页数组，total 是匹配数，pages 是总页数。请求体使用 `Content-Type: application/json`。登录后保留服务端签发的 JSESSIONID；浏览器通过 Axios 携带 Cookie。

## 身份

| 方法与路径 | 请求 | 成功结果 data |
| --- | --- | --- |
| GET /api/auth/me | 无 | authenticated、username、displayName、role。游客也返回 200 |
| POST /api/auth/login | username、password | 校验有效用户与 BCrypt 哈希，轮换会话编号，返回当前身份 |
| POST /api/auth/logout | 无 | 销毁会话，返回游客身份 |

## 词条

| 方法与路径 | 身份 | 参数与响应 |
| --- | --- | --- |
| GET /api/articles | 公开 | 必填 q，1～100 字，按标题或摘要匹配，返回已发布摘要数组（最多 50 条） |
| GET /api/articles/published | 公开 | 已发布摘要数组，按编号倒序，最多 100 条 |
| GET /api/articles/page | 公开 | current、size、可选 q 和 categoryId；按编号倒序返回已发布摘要分页 |
| GET /api/articles/{id} | 公开 | 已发布详情；待审、已驳回、已下架或不存在均返回 404 |
| POST /api/articles | EDITOR | title、summary、body 必填，最大分别为 180、500、20000 字；categoryId 可选，省略时校验并使用编号 5。成功返回 HTTP 201 和新提交记录 |
| GET /api/articles/mine | EDITOR | current、size、可选 status（PENDING、PUBLISHED、REJECTED）、q（标题或摘要）和 categoryId。本人有效提交按提交时间、编号倒序 |
| GET /api/articles/pending | REVIEWER | current、size；待审完整记录分页，按提交时间、编号升序 |
| GET /api/articles/review | REVIEWER | current、size、可选 q（标题、投稿人姓名或账号）、categoryId 和 status（PENDING、PUBLISHED、REJECTED、OFFLINE）。空状态含各类审核记录，待审排在前面 |
| POST /api/articles/{id}/approve | REVIEWER | 无请求体；待审记录变为 PUBLISHED，返回更新后的记录 |
| POST /api/articles/{id}/reject | REVIEWER | reason 必填，1～500 字；待审记录变为 REJECTED，返回更新后的记录 |
| POST /api/articles/{id}/offline | REVIEWER | 无请求体；逻辑删除已发布或待审记录，成功返回 200，data 为 null |
| POST /api/articles/{id}/withdraw | EDITOR | 无请求体。作者撤回本人的待审记录，成功返回 200，data 为 null。有效记录非本人返回 403，状态冲突返回 409，记录不可见或不存在返回 404 |
| POST /api/articles/{id}/restore | REVIEWER | 无请求体。恢复已下架词条并返回更新后的提交记录，保留下架前的审核状态。记录不存在或已撤回返回 404，未下架返回 409 |
| POST /api/uploads/image | EDITOR | multipart/form-data，file 为不超过 5 MB 的 PNG、JPEG、GIF 或 WebP，后缀需与 Content-Type 匹配。成功返回 url 和 name |

**摘要对象**包含 id、title、summary、categoryId、categoryName、sourceUrl。**详情对象**另含 body、authorName、reviewedAt。**提交记录**包含详情字段以及 slug、status、authorUsername、reviewerUsername、reviewerName、rejectReason、createdAt、updatedAt、offline。历史记录中的作者和审核信息可能为 null。受保护的提交记录已含正文，工作台可直接显示未发布全文。

投稿时后端取会话作者并写入 PENDING。通过或驳回使用包含 id 与 PENDING 的条件更新，已处理词条再次审核返回 409。驳回后重提调用普通投稿接口，旧驳回记录保留。下架后公开查询和本人投稿列表排除该记录。审核员可在审核列表的“已下架”查看。

配图通过 `/uploads/**` 公开读取，正文保存图片路径。上传目录默认是应用工作目录下的 `uploads`，可通过 `WIKI_UPLOAD_DIR` 指定。

## 分类

| 方法与路径 | 身份 | 参数与响应 |
| --- | --- | --- |
| GET /api/categories | 公开 | 有效分类数组，按 sortOrder、id 升序 |
| POST /api/categories | REVIEWER | name 必填，1～64 字；sortOrder 为可选整数，默认 0。返回新分类对象 |
| PUT /api/categories/{id} | REVIEWER | name 必填，1～64 字；sortOrder 为可选整数，省略时保留现值。返回更新后的分类 |
| POST /api/categories/{id}/delete | REVIEWER | 无请求体；存在有效词条引用时返回 409，成功返回 200，data 为 null |

分类对象包含 id、name、sortOrder、isDeleted、createdAt、updatedAt。名称受唯一约束，已逻辑删除的名称仍占用。分类编号 1～5 依次对应自然科学、物理天文、计算机科学、历史文化、综合百科。

## 错误处理

| HTTP / code | 常见情况 |
| --- | --- |
| 400 | 缺少必填字段，字段超长，参数类型错误，投稿分类无效 |
| 401 | 账号密码错误，或游客调用受限接口 |
| 403 | 当前登录角色缺少操作权限 |
| 404 | 资源不存在、已逻辑删除，或公开详情不可见 |
| 409 | 审核状态冲突、下架已驳回记录、分类重名或分类仍有引用 |
| 500 | 服务器异常；用操作时间和方法名关联后端日志 |

## 数据与迁移

users 保存账号、BCrypt 哈希、显示名称和角色。categories 管理分类与排序。articles 保存正文、分类、来源、作者、审核状态和时间。词条沿用 is_deleted 的 0（有效）和 1（下架），作者撤回使用 2，撤回记录从审核队列隐藏。无 source_url 的记录在界面显示为原创投稿，有来源的采集记录可跳转原文。采集记录的作者标识为 crawler，脚本按课程约定预置 reviewer01 和 PUBLISHED。

001、002 创建并扩展基础结构；003 是首版权限；demo-data 和 004 是可选演示数据。005 添加用户、分类、来源与逻辑删除字段，006 授予三表读写权限。007 由采集脚本生成，按 slug 或标题跳过重复记录。操作顺序和环境变量见 [项目 README](../README.md)。
