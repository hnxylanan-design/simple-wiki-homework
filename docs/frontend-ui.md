# 前端页面与组件

页面采用暖纸白底、黛青交互色、宋体标题和细分隔线。颜色、字号和共用的列表、状态标签样式集中在 `frontend/src/assets/main.css`。页面的布局样式跟随各自的 Vue 文件。前端构建产物由 Spring Boot 从 `src/main/resources/static/` 提供。

| 页面 | 路由 | 维护入口 |
| --- | --- | --- |
| 游客首页 | `/#/browse` | `BrowseView.vue`，地址保存关键词、分类、页码和每页条数 |
| 词条详情 | `/#/article/:id` | `ArticleView.vue`，正文和来源分别由 `ArticleText.vue`、`ArticleSource.vue` 渲染 |
| 新建投稿 | `/#/edit` | `EditView.vue`，表单、草稿和正文工具条 |
| 我的投稿 | `/#/edit/submissions` | `SubmissionsView.vue`，状态筛选、审核意见和驳回重提 |
| 审核管理 | `/#/review` | `ReviewView.vue`，由 `ReviewQueue.vue` 和 `CategoryPanel.vue` 组成 |

## 使用与维护

- 草稿按账号保存在当前浏览器。“我的投稿 → 草稿箱”可继续编辑或删除，保存后可用地址中的 `draft` 恢复。重新提交保留原驳回意见供编辑者参考，待审投稿可撤回。
- 公开详情和工作台预览共用正文组件，支持小标题、加粗、引用、列表、行内链接和配图。详情可从纯文本小标题生成目录，并随滚动高亮。编辑区可上传配图，从图库放大查看或移除正文中的图片引用。
- 审核队列支持按分类、状态和关键词筛选，可从预览通过或驳回。审核员可在队列中下架待审或已发布词条，并恢复到原状态。分类增删改后队列同步刷新。

## 组件库

沿用锁文件中的 Element Plus 2.14.9 与 `@element-plus/icons-vue` 2.3.2。表单、输入框、分类选择、排序输入、分页、下拉菜单和弹窗使用组件库。顶部导航、按分类切换的按钮、词条细线列表、正文目录和审核双栏由 Vue 模板与 CSS 实现。组件样式和图标随 Vite 本地打包。[Element Plus 官方组件文档](https://element-plus.org/en-US/component/overview.html)

修改后在 `frontend/` 运行 `npm run build`，再启动 Spring Boot 查看打包页面。开发时可用 `npm run dev`，Vite 将 `/api` 和 `/uploads` 代理到本机 8080。

## 既有版本验证

2026-12-02 在独立 MySQL 8.0 测试库中验证了搜索、分类筛选、旧详情链接、保存草稿、投稿、驳回重提、发布、下架、分类增删改。Chrome 检查了五个页面的桌面和 390 像素手机布局。Vite 构建和 Java 17 Maven 打包均通过。
