<template>
  <section>
    <header class="section-head">
      <h2 class="serif-heading">{{ title }}</h2>
      <el-button v-if="mode === 'history' && page.total" link type="danger" @click="clear">清空历史</el-button>
      <el-button v-if="mode === 'notifications' && page.total" link type="primary" @click="mark()">全部标为已读</el-button>
    </header>
    <ul v-loading="page.loading" class="rule-list">
      <li v-for="row in page.records" :key="row.id || row.articleId">
        <template v-if="mode === 'history'">
          <RouterLink :to="articleLink(row.articleId)">{{ row.title }}</RouterLink>
          <p class="meta">{{ dateText(row.viewedAt) }}</p>
        </template>
        <template v-else-if="mode === 'reports'">
          <div class="title-line">
            <RouterLink :to="articleLink(row.articleId)">{{ row.title }}</RouterLink>
            <span class="chip">{{ reportKinds[row.kind] }}</span><span class="chip">{{ reportStates[row.status] }}</span>
          </div>
          <p>{{ row.description }}</p>
          <p v-if="row.feedback" class="feedback-note">处理反馈：{{ row.feedback }}</p>
          <p class="meta">{{ dateText(row.createdAt) }}</p>
        </template>
        <template v-else>
          <div class="title-line"><span v-if="!row.readAt" class="chip">未读</span><p>{{ row.message }}</p></div>
          <div class="row-actions">
            <span class="meta">{{ dateText(row.createdAt) }}</span>
            <RouterLink :to="destination(row)" @click="mark(row.id)">查看相关内容</RouterLink>
            <el-button v-if="!row.readAt" link type="primary" @click="mark(row.id)">标为已读</el-button>
          </div>
        </template>
      </li>
    </ul>
    <el-empty v-if="!page.loading && !page.total" :description="`暂无${title}`" :image-size="68" />
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { computed, onMounted, reactive } from 'vue';
import { clearVisits, fetchMyReports, fetchNotifications, fetchVisits, markRead } from '@/api/activity';
import { usePagedList } from '@/composables/usePagedList';
import { appState, refreshUnread } from '@/stores/appState';
import { dateText, reportKinds, reportStates } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';
import WikiPager from './WikiPager.vue';

const props = defineProps({ mode: { type: String, required: true } });
const fetchers = { history: fetchVisits, notifications: fetchNotifications, reports: fetchMyReports };
const title = computed(() => ({ history: '浏览历史', notifications: '站内通知', reports: '纠错与举报进度' }[props.mode]));
const { page, load, turn } = usePagedList((params) => fetchers[props.mode](params));
const busy = reactive({ action: false });
onMounted(load);
const articleLink = (id) => ({ name: 'article', params: { id } });
function destination(row) {
  if (row.destination === 'ARTICLE' && row.articleId) return articleLink(row.articleId);
  if (row.destination === 'SUBMISSIONS' && appState.isEditor) return { name: 'submissions' };
  return { name: 'personal', query: { section: row.destination === 'REPORTS' ? 'reports' : 'qualification' } };
}
async function clear() {
  if (!(await confirmAction('清空自己的浏览历史？'))) return;
  return runGuarded(busy, 'action', async () => { await clearVisits(); await load(); });
}
function mark(id) {
  return runGuarded(busy, 'action', async () => {
    await markRead(id);
    await Promise.all([load(), refreshUnread()]);
  });
}
</script>

<style scoped>
li p { margin: 5px 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.feedback-note { background: var(--paper-shade); padding: 6px 9px; }
</style>
