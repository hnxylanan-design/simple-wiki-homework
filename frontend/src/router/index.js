import { createRouter, createWebHashHistory } from 'vue-router';
import BrowseView from '@/views/BrowseView.vue';
import RecentChangesView from '@/views/RecentChangesView.vue';
import ArticleView from '@/views/ArticleView.vue';
import EditView from '@/views/EditView.vue';
import SubmissionsView from '@/views/SubmissionsView.vue';
import ReviewView from '@/views/ReviewView.vue';
import AdminView from '@/views/AdminView.vue';
import RegisterView from '@/views/RegisterView.vue';
import PersonalView from '@/views/PersonalView.vue';
import ReviewReportsView from '@/views/ReviewReportsView.vue';
import ReviewApplicationsView from '@/views/ReviewApplicationsView.vue';

const routes = [
  { path: '/', redirect: () => {
    const id = new URLSearchParams(window.location.search).get('id');
    return /^\d+$/.test(id || '') ? { name: 'article', params: { id } } : { name: 'browse' };
  } },
  { path: '/recent-changes', name: 'recent-changes', component: RecentChangesView, meta: { title: '最近更改' } },
  { path: '/browse', name: 'browse', component: BrowseView, meta: { title: '词条浏览' } },
  { path: '/article/:id(\\d+)', name: 'article', component: ArticleView, meta: { title: '词条详情' } },
  { path: '/edit', name: 'edit', component: EditView, meta: { title: '新建词条投稿', workspace: '创作中心' } },
  { path: '/edit/submissions', name: 'submissions', component: SubmissionsView, meta: { title: '我的投稿', workspace: '创作中心' } },
  { path: '/review', name: 'review', component: ReviewView, meta: { title: '审核管理', workspace: '审核工作台' } },
  { path: '/register', name: 'register', component: RegisterView, meta: { title: '注册新账号' } },
  { path: '/me', name: 'personal', component: PersonalView, meta: { title: '个人中心', workspace: '个人中心' } },
  { path: '/review/reports', name: 'review-reports', component: ReviewReportsView, meta: { title: '纠错举报', workspace: '审核工作台' } },
  { path: '/review/qualifications', name: 'review-qualifications', component: ReviewApplicationsView, meta: { title: '资格审批', workspace: '审核工作台' } },
  { path: '/admin', name: 'admin', component: AdminView, meta: { title: '分类与归类', workspace: '后台维护' } },
  { path: '/admin/merge', name: 'admin-merge', component: AdminView, meta: { title: '合并与回退', workspace: '后台维护' } },
  { path: '/admin/logs', name: 'admin-logs', component: AdminView, meta: { title: '维护记录', workspace: '后台维护' } },
  { path: '/:pathMatch(.*)*', redirect: { name: 'browse' } }
];

const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    return savedPosition || (to.path === from.path ? false : { top: 0 });
  }
});

router.afterEach((to) => { document.title = `${to.meta.title} · 简易百科`; });

export default router;
