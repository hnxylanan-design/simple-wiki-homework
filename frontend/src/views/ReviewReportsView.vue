<template>
  <section class="view">
    <header class="section-head"><h1>纠错与举报处理</h1></header>
    <el-skeleton v-if="!appState.authReady" :rows="4" animated />
    <RolePrompt v-else-if="!appState.isReviewer" label="审核员" @login="openLogin" />
    <template v-else>
      <div class="filter-bar" aria-label="筛选处理状态">
        <button v-for="item in statuses" :key="item.id" class="filter-button" :aria-pressed="status === item.id" @click="filter(item.id)">
          {{ item.label }}<span v-if="item.id === 'PENDING' && appState.pendingReports">（{{ appState.pendingReports }}）</span>
        </button>
      </div>
      <ul v-loading="page.loading" class="rule-list">
        <li v-for="row in page.records" :key="row.id" class="report-row">
          <div class="report-head">
            <div class="title-line">
              <span class="chip" :class="row.status === 'PENDING' ? 'chip--pending' : ''">{{ reportKinds[row.kind] }}</span>
              <h2 class="serif-heading">{{ row.title }}</h2>
            </div>
            <RouterLink :to="{ name: 'article', params: { id: row.articleId } }">打开词条 →</RouterLink>
          </div>
          <p class="meta">{{ row.username }} · {{ dateText(row.createdAt) }} · {{ reportStates[row.status] }}</p>
          <p class="report-description">{{ row.description }}</p>
          <el-button v-if="row.status === 'PENDING' && selected !== row.id" link type="primary" @click="open(row)">展开处理</el-button>
          <el-form v-if="selected === row.id && row.status === 'PENDING'" label-position="top" @submit.prevent="handle(row, 'RESOLVED')">
            <el-form-item label="处理结论（将通知提交人）">
              <el-input v-model="feedback" type="textarea" :rows="3" maxlength="500" show-word-limit />
            </el-form-item>
            <div class="row-actions">
              <el-button plain :disabled="!feedback.trim()" :loading="busy.action" @click="handle(row, 'DISMISSED')">标记无效关闭</el-button>
              <el-button native-type="submit" type="primary" :disabled="!feedback.trim()" :loading="busy.action">记录处理并反馈</el-button>
            </div>
          </el-form>
          <p v-if="row.feedback">处理结论：{{ row.feedback }}</p>
        </li>
      </ul>
      <el-empty v-if="!page.total && !page.loading" description="暂无反馈单" :image-size="78" />
      <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    </template>
  </section>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { fetchReports, handleReport } from '@/api/activity';
import RolePrompt from '@/components/RolePrompt.vue';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin, refreshGovernanceCounts } from '@/stores/appState';
import { dateText, reportKinds, reportStates } from '@/utils/format';
import { runGuarded } from '@/utils/validation';

const status = ref('PENDING');
const selected = ref(null);
const feedback = ref('');
const busy = reactive({ action: false });
const statuses = [{ id: 'PENDING', label: '待处理' }, { id: 'RESOLVED', label: '已处理' }, { id: 'DISMISSED', label: '已关闭' }];
const { page, load, turn, reset } = usePagedList((params) => fetchReports({ ...params, status: status.value }),
  { canLoad: () => appState.isReviewer });

function filter(id) {
  status.value = id;
  selected.value = null;
  reset();
  return load();
}
function open(row) {
  selected.value = row.id;
  feedback.value = '';
}
function handle(row, status) {
  return runGuarded(busy, 'action', async () => {
    await handleReport(row.id, { status, feedback: feedback.value });
    selected.value = null;
    ElMessage.success('已记录处理结果并通知提交人');
    await Promise.all([load(), refreshGovernanceCounts()]);
  }, { onStale: load });
}
watch([() => appState.authReady, () => appState.sessionVersion], () => filter('PENDING'), { immediate: true });
</script>

<style scoped>
.report-row { display: grid; gap: 7px; justify-items: start; overflow-wrap: anywhere; }
.report-head { display: flex; align-items: baseline; justify-content: space-between; gap: 7px; width: 100%; flex-wrap: wrap; }
.report-description { padding: 10px; background: var(--paper-shade); border-left: 3px solid var(--accent); width: 100%; white-space: pre-wrap; }
form { width: 100%; }
</style>
