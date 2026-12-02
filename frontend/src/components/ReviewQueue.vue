<template>
  <section class="queue" aria-labelledby="review-heading">
    <header class="section-head">
      <h1 id="review-heading">词条审核队列</h1>
      <form class="queue-search" role="search" @submit.prevent="search">
        <el-input v-model="keyword" :prefix-icon="Search" aria-label="搜索词条或投稿人" placeholder="搜索词条或投稿人" maxlength="100" clearable @clear="search" />
        <el-button plain type="primary" native-type="submit">搜索</el-button>
      </form>
    </header>

    <div class="queue-controls">
      <div class="filter-bar" aria-label="筛选待审与历史记录">
        <button v-for="filter in filters" :key="filter.value" class="filter-button" :aria-pressed="status === filter.value" @click="selectStatus(filter.value)">
          {{ filter.label }}
        </button>
      </div>
      <el-select v-model="categoryId" aria-label="按分类筛选" placeholder="全部分类" clearable @change="reloadFromStart">
        <el-option v-for="category in appState.categories" :key="category.id" :label="category.name" :value="category.id" />
      </el-select>
    </div>
    <div class="review-columns" :class="{ 'has-selection': selected }">
    <div v-loading="page.loading" class="queue-results">
      <ul class="rule-list">
        <li v-for="row in page.records" :key="row.id" class="queue-row" :class="{ selected: row.id === selected?.id }">
          <div>
            <div class="title-line">
              <h2 class="serif-heading"><button class="review-title" @click="selectRow(row)">{{ row.title }}</button></h2>
              <span class="chip">{{ row.revisionOf ? `修订 v${row.baseVersion} → v${row.baseVersion + 1}` : '新词条' }}</span>
              <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
            </div>
            <p class="row-summary">{{ row.summary }}</p>
            <div class="meta row-meta">
              <span>投稿人 {{ row.authorName || row.authorUsername || '—' }}</span>
              <span>提交于 {{ dateText(row.createdAt) }}</span>
              <template v-if="row.reviewedAt || row.reviewerName">
                <span>审核员 {{ row.reviewerName || row.reviewerUsername || '—' }}</span>
                <span>审核于 {{ dateText(row.reviewedAt) }}</span>
              </template>
            </div>
          </div>
          <span v-if="row.offline" class="chip chip--draft">已下架</span>
          <span v-else-if="ARTICLE_STATUSES[row.status]" class="chip" :class="ARTICLE_STATUSES[row.status].className">
            {{ ARTICLE_STATUSES[row.status].label }}
          </span>
          <div class="row-actions">
            <template v-if="!row.offline && row.status === 'PENDING'">
              <el-button type="primary" size="small" :disabled="appState.busy.action" @click="handleApprove(row)">通过</el-button>
              <el-button type="danger" size="small" plain :disabled="appState.busy.action" @click="openReject(row)">驳回</el-button>
            </template>
            <el-button type="primary" link @click="preview(row)">预览</el-button>
            <el-button v-if="!row.offline && (row.status === 'PENDING' || (row.status === 'PUBLISHED' && !row.revisionOf))" type="danger" link :disabled="appState.busy.action" @click="takeArticleOffline(row, load)">下架</el-button>
            <el-button v-if="row.offline" type="primary" link :disabled="appState.busy.action" @click="restore(row)">恢复上架</el-button>
          </div>
          <p v-if="row.status === 'REJECTED' && row.rejectReason" class="review-note"><strong>驳回意见</strong> {{ row.rejectReason }}</p>
        </li>
      </ul>
      <el-empty v-if="!page.loading && !page.records.length" description="没有符合条件的审核记录" :image-size="82" />
    </div>
    <article v-if="selected" class="audit-preview">
      <header class="section-head">
        <h2 class="serif-heading">{{ selected.title }}</h2>
        <el-button link @click="selected = null">关闭详情</el-button>
      </header>
      <p v-if="selected.changeNote" class="change-note">修改说明：{{ selected.changeNote }}</p>
      <div v-if="selected.revisionOf" class="filter-bar">
        <button class="filter-button" :aria-pressed="diffMode" @click="diffMode = true">前后差异对比</button>
        <button class="filter-button" :aria-pressed="!diffMode" @click="diffMode = false">全文预览</button>
      </div>
      <div v-if="selected.revisionOf && diffMode" v-loading="baseLoading">
        <ArticleDiff v-if="base" :before="base" :after="selected" />
        <p v-if="baseError" role="alert">{{ baseError }}</p>
      </div>
      <template v-else>
        <p v-if="hasSeparateSummary(selected)">{{ selected.summary }}</p>
        <ArticleText :sections="articleSections(selected.body)" id-prefix="review-" />
      </template>
      <div v-if="!selected.offline && selected.status === 'PENDING'" class="row-actions audit-actions">
        <el-button plain type="danger" :disabled="appState.busy.action" @click="openReject(selected)">填写理由驳回</el-button>
        <el-button type="primary" :loading="appState.busy.action" @click="handleApprove(selected)">
          通过并发布{{ selected.revisionOf ? ` v${selected.baseVersion + 1}` : '' }}
        </el-button>
      </div>
    </article>
    </div>
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    <RejectDialog v-model="rejectVisible" :rejection="rejection" :loading="appState.busy.action" @confirm="handleReject" />
  </section>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { Search } from '@element-plus/icons-vue';
import { approveArticle, fetchReviewBase, fetchReviewPage, rejectArticle, restoreArticle } from '@/api/article';
import ArticleDiff from '@/components/ArticleDiff.vue';
import ArticleText from '@/components/ArticleText.vue';
import { articleSections, hasSeparateSummary } from '@/utils/articleBody';
import RejectDialog from '@/components/RejectDialog.vue';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState, closeRecordDetail, openRecordDetail, refreshPendingTotal, takeArticleOffline } from '@/stores/appState';
import { ARTICLE_STATUSES, dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

const filters = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待审核' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'OFFLINE', label: '已下架' }
];
const status = ref('');
const keyword = ref('');
const categoryId = ref(null);
let submittedKeyword = '';
const rejectVisible = ref(false);
const rejection = reactive({ id: null, title: '', reason: '', baseVersion: null });
const selected = ref(null);
const base = ref(null);
const diffMode = ref(true);
const baseError = ref('');
const baseLoading = ref(false);
let baseRequest = 0;
const { page, load, turn } = usePagedList(
  ({ current, size }) => fetchReviewPage({ current, size, status: status.value, q: submittedKeyword, categoryId: categoryId.value || undefined }),
  { canLoad: () => appState.isReviewer }
);

function reloadFromStart() {
  page.current = 1;
  return load();
}

function search() {
  submittedKeyword = keyword.value.trim();
  return reloadFromStart();
}

function selectStatus(value) {
  if (status.value === value) return;
  status.value = value;
  return reloadFromStart();
}

function reloadQueue() {
  return Promise.all([load(), refreshPendingTotal()]);
}

function refreshCategories() {
  if (categoryId.value && !appState.categories.some(({ id }) => id === categoryId.value)) {
    categoryId.value = null;
    return reloadFromStart();
  }
  return load();
}

function dismissPreview(id) {
  if (appState.detail.actions && (id == null || appState.detail.row?.id === id)) closeRecordDetail();
}

async function selectRow(row) {
  const number = ++baseRequest;
  selected.value = row;
  base.value = null;
  baseError.value = '';
  diffMode.value = Boolean(row.revisionOf);
  baseLoading.value = diffMode.value;
  if (!row.revisionOf) return;
  try {
    const result = await fetchReviewBase(row.id);
    if (number === baseRequest) base.value = result;
  } catch (err) {
    if (number === baseRequest) baseError.value = err.response?.data?.message || '基准版本加载失败';
  } finally {
    if (number === baseRequest) baseLoading.value = false;
  }
}

function preview(row) {
  if (row.revisionOf) return selectRow(row);
  const actions = !row.offline && row.status === 'PENDING'
    ? { approve: handleApprove, reject: openReject }
    : {};
  openRecordDetail(row, actions);
}

function handleApprove(row) {
  return runGuarded(appState.busy, 'action', async () => {
    await approveArticle(row.id);
    if (selected.value?.id === row.id) selected.value = null;
    dismissPreview(row.id);
    ElMessage.success('已审核通过并发布');
    await reloadQueue();
  }, { onStale: () => {
    dismissPreview(row.id);
    return reloadQueue();
  } });
}

function openReject(row) {
  Object.assign(rejection, { id: row.id, title: row.title, reason: '', baseVersion: row.baseVersion });
  rejectVisible.value = true;
}

function handleReject(form) {
  const id = rejection.id;
  return runGuarded(appState.busy, 'action', async () => {
    await rejectArticle(id, rejection.reason.trim());
    if (selected.value?.id === id) selected.value = null;
    dismissPreview(id);
    rejectVisible.value = false;
    ElMessage.success('已驳回，投稿人可查看意见');
    await reloadQueue();
  }, { form, onStale: () => {
    rejectVisible.value = false;
    dismissPreview(id);
    return reloadQueue();
  } });
}

function restore(row) {
  const session = appState.sessionVersion;
  return runGuarded(appState.busy, 'action', async () => {
    if (!(await confirmAction(`恢复《${row.title}》到下架前的状态？`))) return;
    if (session !== appState.sessionVersion) return;
    const restored = await restoreArticle(row.id);
    ElMessage.success(restored.status === 'PENDING' ? '已恢复为待审核' : '已恢复上架');
    await reloadQueue();
  }, { onStale: reloadQueue });
}

defineExpose({ refreshCategories });
onMounted(load);
onUnmounted(() => dismissPreview());
</script>

<style scoped>
 .queue { min-width: 0; }
.review-columns.has-selection { display: grid; grid-template-columns: minmax(200px, .95fr) minmax(0, 1.35fr); gap: 15px; align-items: start; }
.has-selection .queue-row { grid-template-columns: minmax(0, 1fr) auto; }
.has-selection .queue-row .row-actions { grid-column: 1 / -1; }
.review-title { border: 0; background: transparent; color: inherit; font: inherit; text-align: left; padding: 0; cursor: pointer; }
.review-title:hover { color: var(--accent); text-decoration: underline; }
.selected { background: #e9f0ed; }
.audit-preview { background: white; border: 1px solid var(--rule); border-radius: 6px; padding: 14px; overflow-wrap: anywhere; }
.change-note { background: var(--paper-shade); padding: 8px 10px; border-left: 3px solid var(--accent); margin-bottom: 10px; }
.audit-actions { margin-top: 14px; border-top: 1px solid var(--rule); padding-top: 10px; }
@media (max-width: 900px) { .review-columns.has-selection { grid-template-columns: minmax(0, 1fr); } }
.queue .section-head { margin-bottom: 12px; }
.queue h1 { font-size: clamp(25px, 3vw, 34px); }
.queue .serif-heading { font-size: clamp(19px, 2.4vw, 24px); }
.queue-search { display: flex; gap: 5px; width: min(100%, 265px); }
.queue-controls { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 14px; }
.queue-controls .el-select { width: 140px; }
.queue-results { min-height: 100px; }
.queue-row { display: grid; grid-template-columns: minmax(0, 1fr) 64px minmax(0, 216px); align-items: center; gap: 5px 9px; }
.row-meta { display: flex; flex-wrap: wrap; gap: 2px 9px; margin-top: 4px; overflow-wrap: anywhere; }
.row-summary { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; overflow: hidden; overflow-wrap: anywhere; margin-top: 4px; }
.review-note { grid-column: 1 / -1; border-left: 3px solid #a34842; background: #f7eae8; padding: 8px 11px; white-space: pre-wrap; overflow-wrap: anywhere; }
.review-note strong { margin-right: 6px; }
@media (max-width: 600px), (min-width: 771px) and (max-width: 950px) {
  .queue-row { grid-template-columns: minmax(0, 1fr) auto; }
  .queue-row > .chip { justify-self: end; }
  .queue-row .row-actions { grid-column: 1 / -1; }
}
</style>
