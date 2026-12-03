<template>
  <header class="site-header">
    <div class="page-width header-inner">
      <RouterLink class="brand" :to="{ name: 'browse' }">简易百科</RouterLink>
      <span v-if="workspace" class="workspace-label">{{ workspace }}</span>

      <nav v-if="workspace === '创作中心'" class="header-nav" aria-label="创作中心">
        <RouterLink :to="{ name: 'edit' }">新建投稿</RouterLink>
        <RouterLink :to="{ name: 'submissions' }">我的投稿</RouterLink>
      </nav>
      <nav v-else-if="workspace === '审核工作台'" class="header-nav" aria-label="审核管理">
        <RouterLink :to="{ name: 'review' }">
          词条审核 <span v-if="appState.pendingTotal" class="pending-count">{{ appState.pendingTotal }}</span>
        </RouterLink>
        <RouterLink :to="{ name: 'review-reports' }">纠错举报<span v-if="pendingReportTotal" class="pending-count">{{ pendingReportTotal }}</span></RouterLink>
        <RouterLink :to="{ name: 'review-qualifications' }">资格审批<span v-if="appState.pendingApplications" class="pending-count">{{ appState.pendingApplications }}</span></RouterLink>
      </nav>
      <nav v-else-if="workspace === '后台维护'" class="header-nav" aria-label="后台维护">
        <RouterLink :to="{ name: 'admin' }">分类与归类</RouterLink>
        <RouterLink :to="{ name: 'admin-merge' }">合并与回退</RouterLink>
        <RouterLink :to="{ name: 'admin-logs' }">维护记录</RouterLink>
      </nav>
      <form v-else-if="route.name === 'article'" class="header-search" role="search" @submit.prevent="search">
        <el-input v-model="keyword" :prefix-icon="Search" aria-label="搜索词条" placeholder="搜索词条…" maxlength="100" clearable @clear="search" />
        <el-button type="primary" native-type="submit">搜索</el-button>
      </form>

      <RouterLink class="recent-link" :to="{ name: 'recent-changes' }">最近更改</RouterLink>
      <div class="account">
        <RouterLink v-if="workspace" class="return-home" :to="{ name: 'browse' }">返回首页</RouterLink>
        <RouterLink v-else-if="appState.isAdmin" :to="{ name: 'admin' }">后台维护</RouterLink>
        <RouterLink v-else-if="appState.isEditor" :to="{ name: 'edit' }">创作中心</RouterLink>
        <RouterLink v-else-if="appState.isReviewer" :to="{ name: 'review' }">
          审核工作台 <span v-if="appState.pendingTotal" class="pending-count">{{ appState.pendingTotal }}</span>
        </RouterLink>
        <RouterLink v-if="appState.user.authenticated && route.name !== 'personal'" :to="{ name: 'personal' }">个人中心</RouterLink>
        <el-dropdown v-if="appState.user.authenticated" trigger="click" @command="handleLogout">
          <button type="button" class="account-trigger">
            <span class="account-name">{{ appState.user.displayName }}</span><span class="account-role"> · {{ appState.roleLabel }}</span>
            <el-icon><ArrowDown /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu><el-dropdown-item command="logout">退出登录</el-dropdown-item></el-dropdown-menu>
          </template>
        </el-dropdown>
        <template v-else>
          <RouterLink v-if="route.name !== 'register'" :to="{ name: 'register' }">注册</RouterLink>
          <el-button plain type="primary" @click="openLogin">登录</el-button>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ArrowDown, Search } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';
import { logout } from '@/api/auth';
import { appState, changeUser, openLogin } from '@/stores/appState';
import { runGuarded } from '@/utils/validation';

const route = useRoute();
const router = useRouter();
const keyword = ref('');
const workspace = computed(() => route.meta.workspace);
const pendingReportTotal = computed(() => appState.pendingReports + appState.pendingCommentReports);

watch(() => route.query.q, (q) => { keyword.value = typeof q === 'string' ? q : ''; }, { immediate: true });

function search() {
  const q = keyword.value.trim();
  return router.push({ name: 'browse', query: q ? { q } : {} });
}

function handleLogout() {
  return runGuarded(appState.busy, 'auth', async () => {
    if (route.name === 'edit' && await router.push({ name: 'browse' })) return;
    changeUser(await logout());
    ElMessage.success('已退出登录');
    await router.push({ name: 'browse' });
  });
}
</script>

<style scoped>
.site-header { border-bottom: 1px solid var(--rule); }
.header-inner { min-height: 73px; display: flex; align-items: center; gap: clamp(12px, 2.3vw, 27px); }
.brand { font: 750 27px/1.1 var(--serif); white-space: nowrap; color: var(--ink); }
.brand:hover { text-decoration: none; color: var(--accent); }
.workspace-label { padding-left: clamp(10px, 1.7vw, 20px); border-left: 1px solid var(--rule); color: var(--muted); white-space: nowrap; }
.header-nav { display: flex; flex-wrap: wrap; gap: 6px 16px; align-self: stretch; }
.header-nav a { display: flex; align-items: center; gap: 5px; border-bottom: 2px solid transparent; margin-bottom: -1px; white-space: nowrap; }
.header-nav .router-link-exact-active { border-bottom-color: var(--accent); font-weight: 600; }
.header-search { flex: 1; max-width: 650px; display: flex; gap: 6px; min-width: 0; }
.recent-link { white-space: nowrap; }
.recent-link.router-link-exact-active { font-weight: 700; }
.account { display: flex; align-items: center; gap: 14px; margin-left: auto; white-space: nowrap; }
.account-trigger { display: inline-flex; align-items: center; gap: 5px; padding: 4px 0; color: var(--ink); background: none; border: 0; cursor: pointer; }
.account-name { max-width: 190px; overflow: hidden; text-overflow: ellipsis; }
.account-role { color: var(--muted); }
.pending-count { background: var(--accent-pale); border-radius: 5px; padding: 1px 5px; font-size: 12px; }
@media (max-width: 780px) {
  .header-inner { flex-wrap: wrap; padding-top: 12px; gap: 8px 12px; align-content: center; padding-bottom: 12px; }
  .header-search, .header-nav { flex: 0 0 100%; max-width: none; order: 2; }
  .header-nav a { padding: 4px 0; }
  .brand { font-size: 23px; }
  .account-role { display: none; }
  .account-name { max-width: 120px; }
}
@media (max-width: 410px) {
  .workspace-label { display: none; }
  .account { gap: 8px; }
}
</style>
