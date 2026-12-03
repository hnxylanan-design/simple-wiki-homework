<template>
  <section class="view">
    <header class="section-head"><h1>纠错与举报处理</h1></header>
    <el-skeleton v-if="!appState.authReady" :rows="4" animated />
    <RolePrompt v-else-if="!appState.isReviewer" label="审核员" @login="openLogin" />
    <template v-else>
      <div class="filter-bar report-targets" aria-label="切换举报对象">
        <button class="filter-button" :aria-pressed="!showComments" @click="switchTarget(false)">词条纠错与举报（{{ appState.pendingReports }} 待处理）</button>
        <button class="filter-button" :aria-pressed="showComments" @click="switchTarget(true)">评论举报审核（{{ appState.pendingCommentReports }} 待处理）</button>
      </div>
      <div class="filter-bar" aria-label="筛选处理状态">
        <button v-for="item in statuses" :key="item.id" class="filter-button" :aria-pressed="status === item.id" @click="filter(item.id)">
          {{ item.label }}<span v-if="item.id === 'PENDING' && pendingCount">（{{ pendingCount }}）</span>
        </button>
      </div>
      <ul v-loading="page.loading" class="rule-list">
        <li v-for="row in page.records" :key="showComments ? row.lastReportId : row.id" class="report-row">
          <template v-if="showComments">
            <div class="report-head">
              <h2 class="serif-heading"><RouterLink :to="{ name: 'article', params: { id: row.articleId } }">{{ row.articleTitle }}</RouterLink></h2>
              <div class="title-line">
                <span class="chip" :class="{ 'chip--pending': row.status === 'PENDING' }">{{ commentStates[row.status] }}</span>
                <span v-if="row.commentDeleted" class="chip chip--rejected">评论已删除</span>
              </div>
            </div>
            <blockquote class="report-description">
              <p class="comment-byline"><strong>{{ row.commentAuthorName || row.commentAuthorUsername }}</strong>
                <span class="meta">{{ dateText(row.commentCreatedAt) }}</span>
              </p>
              <p>{{ row.commentContent }}</p>
            </blockquote>
            <details class="report-details" :open="selected === targetId(row) || undefined">
              <summary>查看 {{ row.reportCount }} 条举报明细</summary>
              <ul class="group-items">
                <li v-for="item in details[row.lastReportId]?.records || row.reports" :key="item.id">
                  <div class="title-line"><span class="chip">{{ commentReportKinds[item.kind] }}</span>
                    <strong>{{ item.username }}</strong><time class="meta">{{ dateText(item.createdAt) }}</time>
                  </div>
                  <p>{{ item.description }}</p>
                </li>
              </ul>
              <div v-if="row.reportCount > 5" class="row-actions detail-pager">
                <el-button size="small" :disabled="!(details[row.lastReportId]?.current > 1) || loadingDetails" @click="loadDetails(row, details[row.lastReportId].current - 1)">上一页</el-button>
                <span class="meta">{{ details[row.lastReportId]?.current || 1 }} / {{ Math.ceil(row.reportCount / 5) }}</span>
                <el-button size="small" :disabled="(details[row.lastReportId]?.current || 1) * 5 >= row.reportCount || loadingDetails" @click="loadDetails(row, (details[row.lastReportId]?.current || 1) + 1)">下一页</el-button>
              </div>
            </details>
          </template>
          <template v-else>
            <div class="report-head">
              <div class="title-line">
                <span class="chip" :class="row.status === 'PENDING' ? 'chip--pending' : ''">{{ reportKinds[row.kind] }}</span>
                <h2 class="serif-heading">{{ row.title }}</h2>
              </div>
              <RouterLink :to="{ name: 'article', params: { id: row.articleId } }">打开词条 →</RouterLink>
            </div>
            <p class="meta">{{ row.username }} · {{ dateText(row.createdAt) }} · {{ reportStates[row.status] }}</p>
            <p class="report-description">{{ row.description }}</p>
          </template>
          <el-button v-if="row.status === 'PENDING' && selected !== targetId(row)" link type="primary" @click="open(row)">展开处理</el-button>
          <el-form v-if="selected === targetId(row) && row.status === 'PENDING'" label-position="top" @submit.prevent="handle(row, 'RESOLVED')">
            <el-form-item label="处理结论（将通知提交人）">
              <el-input v-model="feedback" type="textarea" :rows="3" maxlength="500" show-word-limit />
            </el-form-item>
            <div class="row-actions">
              <el-button plain :disabled="!feedback.trim()" :loading="busy.action" @click="handle(row, 'DISMISSED')">{{ showComments ? '举报无效（保留评论）' : '标记无效关闭' }}</el-button>
              <el-button native-type="submit" :type="showComments ? 'danger' : 'primary'" :disabled="!feedback.trim()" :loading="busy.action">{{ showComments ? '确认违规并删除评论' : '记录处理并反馈' }}</el-button>
            </div>
          </el-form>
          <p v-if="row.feedback">处理结论：{{ row.feedback }}</p>
        </li>
      </ul>
      <el-empty v-if="!page.total && !page.loading" :description="showComments ? '暂无评论举报' : '暂无反馈单'" :image-size="78" />
      <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    </template>
  </section>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { fetchCommentReportDetails, fetchCommentReports, fetchReports, handleCommentReports, handleReport } from '@/api/activity';
import RolePrompt from '@/components/RolePrompt.vue';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin, refreshGovernanceCounts } from '@/stores/appState';
import { commentReportKinds, dateText, reportKinds, reportStates } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

const showComments = ref(false);
const status = ref('PENDING');
const selected = ref(null);
const selectedBatch = ref(null);
const details = ref({});
const loadingDetails = ref(false);
let detailRequest = 0;

async function loadDetails(row, current) {
  const token = ++detailRequest;
  loadingDetails.value = true;
  try {
    const result = await fetchCommentReportDetails(row.lastReportId, { status: row.status, current, size: 5 });
    if (token !== detailRequest) return;
    if (result.total === row.reportCount) details.value[row.lastReportId] = result;
    else await load();
  } catch {
    // The shared request handler reports errors.
  } finally {
    if (token === detailRequest) loadingDetails.value = false;
  }
}
const feedback = ref('');
const busy = reactive({ action: false });
const commentStates = { PENDING: '待处理', RESOLVED: '已确认违规', DISMISSED: '举报无效' };
const statuses = computed(() => Object.entries(showComments.value ? commentStates : reportStates)
  .map(([id, label]) => ({ id, label })));
const pendingCount = computed(() => showComments.value ? appState.pendingCommentReports : appState.pendingReports);
const { page, load, turn, reset } = usePagedList((params) => {
  const fetcher = showComments.value ? fetchCommentReports : fetchReports;
  return fetcher({ ...params, status: status.value });
}, { canLoad: () => appState.isReviewer, onLoaded(result) {
  const ids = new Set(result.records.map((row) => String(row.lastReportId)));
  details.value = Object.fromEntries(Object.entries(details.value).filter(([id]) => ids.has(id)));
} });

function switchTarget(comments) {
  if (showComments.value === comments) return;
  showComments.value = comments;
  return filter('PENDING');
}

function filter(id) {
  status.value = id;
  selected.value = null;
  details.value = {};
  ++detailRequest;
  loadingDetails.value = false;
  reset();
  return load();
}
const targetId = (row) => showComments.value ? row.commentId : row.id;
function open(row) {
  selected.value = targetId(row);
  selectedBatch.value = row.lastReportId;
  feedback.value = '';
}
function handle(row, status) {
  const note = feedback.value.trim();
  if (!note) return;
  const comments = showComments.value;
  const id = targetId(row);
  const lastReportId = selectedBatch.value;
  const session = appState.sessionVersion;
  return runGuarded(busy, 'action', async () => {
    if (comments && status === 'RESOLVED' && !(await confirmAction('确认违规并删除这条评论？本组待处理举报将一并结案。'))) return;
    if (session !== appState.sessionVersion) return;
    const handler = comments ? handleCommentReports : handleReport;
    await handler(id, { status, feedback: note, ...(comments ? { lastReportId } : {}) });
    if (showComments.value === comments && selected.value === id) selected.value = null;
    ElMessage.success('已记录处理结果并通知提交人');
    await Promise.all([load(), refreshGovernanceCounts()]);
  }, { onStale: () => {
    selected.value = null;
    return Promise.all([load(), refreshGovernanceCounts()]);
  } });
}
watch([() => appState.authReady, () => appState.sessionVersion], () => filter('PENDING'), { immediate: true });
</script>

<style scoped>
.report-targets { margin-bottom: 12px; }
.report-row { display: grid; gap: 9px; justify-items: start; overflow-wrap: anywhere; }
.report-head { display: flex; align-items: baseline; justify-content: space-between; gap: 7px; width: 100%; flex-wrap: wrap; }
.report-description { margin: 0; padding: 10px 12px; background: var(--paper-shade); border-left: 3px solid var(--accent); width: 100%; white-space: pre-wrap; }
.comment-byline { display: flex; flex-wrap: wrap; align-items: baseline; gap: 4px 10px; margin-bottom: 5px; }
.report-details, form { width: 100%; min-width: 0; }
.report-details summary { cursor: pointer; color: var(--accent); padding-block: 6px; }
.group-items { display: grid; gap: 8px; list-style: none; margin: 0; padding: 0; }
.group-items li { padding: 10px 12px; border: 1px solid var(--rule); border-radius: 6px; }
.group-items li p { margin-top: 5px; white-space: pre-wrap; }
.detail-pager { margin-top: 8px; }
@media (max-width: 480px) {
  form .row-actions { display: grid; grid-template-columns: minmax(0, 1fr); }
}
</style>
