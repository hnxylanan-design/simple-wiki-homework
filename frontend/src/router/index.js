import { createRouter, createWebHashHistory } from 'vue-router';
import BrowseView from '@/views/BrowseView.vue';
import ArticleView from '@/views/ArticleView.vue';
import EditView from '@/views/EditView.vue';
import SubmissionsView from '@/views/SubmissionsView.vue';
import ReviewView from '@/views/ReviewView.vue';

const routes = [
  { path: '/', redirect: () => {
    const id = new URLSearchParams(window.location.search).get('id');
    return /^\d+$/.test(id || '') ? { name: 'article', params: { id } } : { name: 'browse' };
  } },
  { path: '/browse', name: 'browse', component: BrowseView, meta: { title: '词条浏览' } },
  { path: '/article/:id(\\d+)', name: 'article', component: ArticleView, meta: { title: '词条详情' } },
  { path: '/edit', name: 'edit', component: EditView, meta: { title: '新建词条投稿', workspace: '创作中心' } },
  { path: '/edit/submissions', name: 'submissions', component: SubmissionsView, meta: { title: '我的投稿', workspace: '创作中心' } },
  { path: '/review', name: 'review', component: ReviewView, meta: { title: '审核管理', workspace: '审核管理' } },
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
