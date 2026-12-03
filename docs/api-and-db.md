# API 与数据库约定

API 使用 JSON 封装 `{code, message, data}`，HTTP 状态与 `code` 相同。浏览器通过 Axios 携带服务端签发的 JSESSIONID。分页接口以 `current` 和 `size` 指定页码和大小，`current` 从 1 开始，`size` 为 1 至 100。返回 `records, total, size, current, pages`。示例均以项目的 `/api` 为前缀。

权限包括游客、普通用户（`USER`）、编辑者（`EDITOR`）、审核员（`REVIEWER`）和管理员（`ADMIN`）。后端按请求同步会话中的用户角色，因此已登录的账号在资格撤销后无法继续调用编辑接口。

## 词条检索、修订和审核

| 方法与路径 | 身份 | 请求与行为 |
| --- | --- | --- |
| GET `/articles`、`/articles/page` | 公开 | 支持按 `q` 搜词条标题、别名、摘要或正文。优先级依次为标题精确匹配、标题包含、别名、摘要、正文。结果含 `matchField`，正文命中时可返回 `matchSnippet`。分页支持 `categoryId`、`current`、`size`，分类包括所选节点及其子类 |
| GET `/articles/published` | 公开 | 获取公开词条摘要数组 |
| GET `/articles/recent-changes` | 公开 | 按发布时间倒序列出公开主词条版本。支持分页、`range`（空值、`24h`、`7d`）、`categoryId`（含子类）及编辑者显示名 `author`。每行含 `articleId, title, categoryId, categoryName, version, authorName, reviewedAt, changeNote` |
| GET `/articles/{id}` | 公开 | 返回当前详情、别名、键值对象 `basicInfo`、`version`。旧链接的返回编号为保留主词条的编号。前端据此替换路由 |
| GET `/articles/{id}/versions`、`/articles/{id}/versions/{version}` | 公开 | 版本列表或快照。传入归档词条编号时读取该词条自己的旧快照 |
| GET `/articles/{id}/archives` | 公开 | 查看主词条下的归档词条编号和标题 |
| POST `/articles` | EDITOR | 新建投稿，`title, summary, body` 必填，`categoryId, aliases, basicInfo` 可选。成功返回 201。缺少分类时使用原默认分类 5 |
| POST `/articles/{id}/revisions` | EDITOR | `baseVersion, draft, content`，可传 `draftId` 更新本人已有草稿。送审时 `changeNote` 必填。`content` 与新词条字段一致 |
| GET / DELETE `/articles/drafts/{id}` | EDITOR | 查看或删除本人的服务端修订草稿 |
| GET `/articles/mine` | EDITOR | 本人分页，可按 `status, q, categoryId` 筛选。包括 `DRAFT, PENDING, PUBLISHED, REJECTED` |
| POST `/articles/{id}/withdraw` | EDITOR | 撤回本人待审投稿或修订 |
| GET `/articles/pending`、`/articles/review`、`/articles/review/{id}/base` | REVIEWER | 待审、审核历史与修订基准快照。审核列表支持状态、关键词和分类，草稿对审核员不可见 |
| POST `/articles/{id}/approve`、`/articles/{id}/reject` | REVIEWER | 通过发布或驳回，驳回需提供 `reason`，两种处理均发送站内通知 |
| POST `/articles/{id}/offline`、`/articles/{id}/restore` | REVIEWER | 下架或恢复已下架记录。已合并来源独立归档 |
| POST `/uploads/image` | EDITOR | multipart 字段 `file` 上传不超过 5 MB 的 PNG、JPEG、GIF 或 WebP，返回 `url, name` |

投稿和修订的提交记录与当前公开正文分开查询。保存或驳回修订不会改公开数据。审核通过时，在事务中检查基准版本、更新原词条并登记新快照。同一基准被其他变更替换后，旧待审修订的通过请求返回 409。新投稿驳回重提仍创建一条新的投稿记录。

正文上限 20000 字，标题 180，摘要、别名和修改说明 500。基础信息最多 12 项，键和值上限分别为 40 和 200 字。收录内容保留原文来源。配图从 `/uploads/**` 读取，目录可用 `WIKI_UPLOAD_DIR` 配置。

## 账号与个人中心

| 方法与路径 | 请求与行为 |
| --- | --- |
| GET `/auth/me`、POST `/auth/login`、POST `/auth/logout` | 会话身份、登录和退出。`username` 支持账号或邮箱，密码保存为哈希 |
| POST `/auth/register` | `username, email, password`，创建普通账号并建立会话 |
| POST `/auth/deactivate` | 登录后传当前 `password`。注销后既有会话失效，可公开访问的词条与历史版本保留，贡献者与评论显示名匿名化，草稿、待审投稿和待审资格申请关闭。收藏、分组、浏览历史和通知会清理。管理员和最后一位审核员须先交接权限 |
| GET / PUT `/auth/profile` | 需要登录。返回昵称和当前邮箱，PUT 仅更新 `displayName`，请求中的 `email` 字段会被忽略 |
| PUT `/auth/password` | 需要登录，传 `currentPassword, newPassword` |
| POST `/auth/email/code`、PUT `/auth/email` | 需要登录和演示开关。传新 `email` 获取模拟验证码，换绑时传 `email, code` |
| POST `/auth/email/login/code`、POST `/auth/email/login` | 需要演示开关。传 `email` 获取模拟验证码，登录时传 `email, code` 并建立会话。已注销账号无法获取或使用验证码 |
| GET / POST `/me/favorite-groups`、PUT / DELETE `/me/favorite-groups/{id}` | 管理本人收藏分组，分组字段 `name` |
| GET `/me/favorites`、GET / POST / PUT / DELETE `/me/favorites/{id}` | 查看、检查、添加、更新及取消本人收藏，更新字段 `groupId, note`。查询传 `groupId=0` 表示未分组 |
| GET / DELETE `/me/history`、POST `/me/history/{id}` | 浏览历史与清空。阅读页已登录时记录访问 |
| GET `/me/notifications`、`/me/notifications/unread`、POST `/me/notifications/read` | 登录用户的站内通知、未读数和已读标记。传 `id` 标单条，省略标全部 |
| GET `/editor-applications/mine`、POST `/editor-applications`、POST `/editor-applications/{id}/withdraw` | 登录用户查看本人申请，普通用户通过知识测试后新建或撤回待审申请。申请传 `reason, quizAttemptId`，省略答卷 ID 时使用该用户最近通过且未关联申请的答卷。答卷仅可用于一次申请，资格撤销后旧通过记录不能再次申请。申请记录含 `quizScore, quizPassedAt` |
| GET `/editor-applications/quiz/status` | 仅 USER。返回 `hasPassed, latestScore, latestPassedAt, latestAttemptId, passScore, totalQuestions`。最新答卷 ID 可能属于未通过或未提交的测试 |
| POST `/editor-applications/quiz/start` | 仅 USER。继续尚未交卷的测试，或者随机抽取 10 道单选题。返回 `attemptId, totalQuestions, passScore, questions`，题目含 `id, topic, question, optionA, optionB, optionC, optionD` |
| POST `/editor-applications/quiz/submit` | 仅 USER。传 `attemptId, answers`，`answers` 为题目编号到 `A`～`D` 的对象，且必须恰好覆盖本次测试的全部题目。后端批改，每题 10 分，80 分通过，返回得分、是否通过和逐题答案与解析。只能提交本人尚未交卷的答卷 |
| GET `/editor-applications`、POST `/editor-applications/{id}/approve` 或 `/reject` | 审核员查阅和审批。驳回传 `reason` |
| GET `/editor-applications/editors`、POST `/editor-applications/editors/{username}/revoke` | 审核员查看已授权编辑者及撤销资格，撤销传 `reason` |

仅在显式设置 `WIKI_DEMO_EMAIL_CODE=true` 的独立演示环境中启用邮箱换绑和模拟验证码登录，默认关闭，启用后也只接受本机回环访问。会话响应中的 `demoEmailCodeEnabled` 表示开关状态。关闭时，四个邮箱验证码接口对有权调用的会话返回 403。开启时，获取验证码的响应包含 `email, expiresIn, resendCooldown, code`，其中 `code` 为直接展示的模拟验证码。验证码有效期 300 秒，同一会话内按用途限流 60 秒，输错 5 次后作废，成功校验后只能使用一次。

## 讨论、纠错和举报

| 方法与路径 | 身份 | 请求与行为 |
| --- | --- | --- |
| GET / POST `/articles/{id}/comments` | 读公开，写需登录 | 评论分页，发表时传 `content` |
| PUT `/comments/{id}/like`、DELETE `/comments/{id}` | 登录 | 设置 `liked`，可删除自己的评论 |
| POST `/articles/{id}/reports`、GET `/me/reports` | 登录 | 提交内容纠错（`CORRECTION`）或举报（`REPORT`），传 `kind, description` 并查看本人处理结果 |
| GET `/reports`、POST `/reports/{id}/handle` | REVIEWER | 分页查询，按 `status` 筛选。处理传 `status`（`RESOLVED` 或 `DISMISSED`）和 `feedback`，结果同步写入通知 |
| POST `/comments/{id}/reports` | 登录 | 举报他人评论，`kind` 为 `SPAM, ABUSE, MISINFO, RIGHTS, OTHER` 之一，`description` 必填且最多 500 字。同一用户对同一评论只有一条待处理举报 |
| GET `/comment-reports`、GET `/comment-reports/pending-count` | REVIEWER | 按 `status` 分页查看评论，返回最新举报 ID `lastReportId` 和最多 5 条组内明细。角标按待处理的评论数统计 |
| GET `/comment-reports/{lastReportId}/details` | REVIEWER | 按 `status, current, size` 分页读取举报批次明细 |
| POST `/comment-reports/comments/{commentId}/handle` | REVIEWER | 传 `status, feedback, lastReportId`，集中处理核对过的待处理举报。处理反馈最多 500 字，批次有变动时返回 409。确认违规传 `RESOLVED` 并删除评论，判为无效传 `DISMISSED` 并保留评论 |

## 分类与后台维护

| 方法与路径 | 身份 | 请求与行为 |
| --- | --- | --- |
| GET `/categories` | 公开 | 有效分类的扁平数组，以 `parentId` 表示层级，根节点的 `parentId` 为空 |
| POST `/categories`、PUT `/categories/{id}`、POST `/categories/{id}/delete` | ADMIN | 新建传 `name, sortOrder, parentId`，编辑名称和排序，删除须无子类且无词条引用 |
| POST `/maintenance/categorize` | ADMIN | `articleIds, categoryId`，最多同时处理 100 篇公开主词条 |
| GET `/maintenance/merge/preview`、POST `/maintenance/merge` | ADMIN | 预览用 `sourceId, targetId`，确认时再传 `sourceVersion, targetVersion`。旧链接和站内引用继续可达，旧收藏保留原分组及备注，来源讨论在主词条下可见 |
| GET `/maintenance/articles/{id}/rollback/preview`、POST `/maintenance/articles/{id}/rollback` | ADMIN | 预览指定 `version` 的版本与影响。提交需 `version, currentVersion` |
| GET `/maintenance/operations` | ADMIN | 按倒序分页查看分类、归类、合并、回退及资格撤销记录 |

合并保留原编号与历史数据，并汇总来源词条的标题和别名。回退将历史内容作为一个新版本发布，保有当前分类和已合并词条的链接。归类、合并和回退都写版本快照和操作记录。预览后对象版本有变动时，提交返回 409，可重新预览。

## 数据和错误处理

- `articles` 保留旧版编号、slug、状态和来源。修订记录通过 `revision_of` 关联主词条，合并来源通过 `merged_into` 重定向，`article_versions` 记录公开快照。逻辑删除的 `is_deleted=1` 表示下架，`2` 表示投稿已撤回，已删除草稿也对外不可见。
- `users` 保留原账号和密码哈希。编辑资格、讨论与点赞、分组收藏、浏览历史、举报与通知分别写入迁移新增的业务表。维护记录在 `maintenance_operations`。
- 400 对应输入或参数无效，401 对应会话缺失或登录失败，403 对应越权，404 对应不可见或不存在。409 表示状态或版本冲突、重复数据或分类仍被引用。
- `014_feature_enhancements.sql` 接在 012 后，增加版本作者账号字段、答卷成绩字段、知识测试题库与答卷表和评论举报表。随后执行 `015_feature_enhancement_privileges.sql` 补齐评论举报、答卷及注销所需授权。
- 基础表、增量迁移、授权与启动流程见 [项目 README](../README.md)。DDL 用管理员账户运行，应用只用业务账号。
