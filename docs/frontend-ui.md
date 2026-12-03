# 前端页面与组件

全站沿用暖纸白（`#F8F7F2`）、黛青（`#4A6B62`）、宋体标题和细分隔线。设计稿和视觉说明存于[简易百科 UI 设计文件夹](https://drive.google.com/drive/folders/1SFNtMb7wXYnWRS7Gt5D1bamgzPIjRduJ)。色板和通用样式集中在 `frontend/src/assets/main.css`。布局样式跟随各自的 Vue 文件。

| 页面 | 路由 | 维护入口 |
| --- | --- | --- |
| 首页 | `/#/browse` | `BrowseView.vue` 将关键词、分类、页码和每页条数写入地址。根分类包含后代，有子类时可继续筛选 |
| 词条详情 | `/#/article/:id` | `ArticleView.vue`、`ArticleText.vue`、`ArticleSource.vue`、`VersionHistory.vue`、`ArticleDiscussion.vue` |
| 创作中心 | `/#/edit`、`/#/edit/submissions` | `EditView.vue`、`SubmissionsView.vue`。详情入口附带 `revise`，账号内修订草稿附带 `revisionDraft` |
| 注册和登录 | `/#/register`、全站弹窗 | `RegisterView.vue`、`LoginDialog.vue` |
| 个人中心 | `/#/me` | `PersonalView.vue` 按 `section` 显示收藏、通知、历史、编辑资格、反馈进度和资料 |
| 审核工作台 | `/#/review`、`/#/review/reports`、`/#/review/qualifications` | `ReviewView.vue`、`ReviewQueue.vue`、`ReviewReportsView.vue`、`ReviewApplicationsView.vue` |
| 后台维护 | `/#/admin`、`/#/admin/merge`、`/#/admin/logs` | `AdminView.vue`、`CategoryPanel.vue`、`AdminCategorize.vue`、`MaintenanceActions.vue`、`MaintenanceLog.vue` |

## 词条阅读和创作

- 桌面阅读区由侧边目录、正文和可选信息卡组成。窄屏按标题和操作栏、折叠目录、全宽信息卡、正文、讨论区排列。
- 正文和预览共用组件，支持小标题、加粗、引用、列表、普通链接和配图。创作工具栏可搜索并插入站内词条链接，正文保存为 `[文字](#/article/词条编号)`。阅读时指向链接可预览摘要，打开后进入目标词条。历史版本和讨论区共用原词条页。
- 「历史版本」可以单看或对比两个版本。归档词条通过历史窗口的下拉选择器切换。审核工作台用同一个差异组件展示修订前后字段。
- 修订草稿由服务端按账号保存。公开版本更新时，提交前可查看差异并更新修订基准。原有新词条草稿仍保存在本浏览器的账号草稿箱，先前保存的草稿可以继续编辑。「我的投稿」同时列出投稿、修订稿和对应的审核结果。

## 账号和权限

导航按照会话角色显示。正式权限由后端检查。编辑资格的授予和撤销会在后续请求中生效，申请人可点「刷新进度」更新当前界面。收藏可移入一个自定义分组，也可留在未分组。每项收藏有独立备注。删除分组时，收藏移到未分组。

## 构建

沿用锁文件中的 Vue 3、Element Plus 和 Axios。执行 `npm --prefix frontend run build` 后，Vite 将静态资源写入 `src/main/resources/static/`。开发模式在 `frontend/` 运行 `npm run dev`，Vite 将 `/api` 和 `/uploads` 代理到本机 8080。

## 2026-12-02 验证

- 在隔离的 MySQL 8.0.35 实例先导入旧结构和演示数据，再依次应用 008、010、012 与相应权限脚本。用彼此独立的会话跑通三个阶段的接口验收。重新启动应用后，确认原词条编号、归档正文、旧链接和历史版本可读。
- 后台 Chrome 实测桌面阅读、摘要悬浮、修订送审与历史对比，以及注册、申请编辑资格、审批、修订发布、收藏备注、评论点赞删除和举报反馈。管理员实测分类树、重新归类、合并影响、旧链接跳转、回退以及归档正文阅读。
- 在 390 像素模拟视口检查手机阅读、个人中心与后台分类布局。Vite 生产构建和 JDK 17 Maven Wrapper 打包均通过。手机布局记录来自 Chrome 模拟视口。
