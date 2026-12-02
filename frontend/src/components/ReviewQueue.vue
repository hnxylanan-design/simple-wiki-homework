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
    <div v-loading="page.loading" class="queue-results">
      <ul class="rule-list">
        <li v-for="row in page.records" :key="row.id" class="queue-row">
          <div>
            <div class="title-line">
              <h2 class="serif-heading">{{ row.title }}</h2>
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
            <el-button v-if="!row.offline && ['PENDING', 'PUBLISHED'].includes(row.status)" type="danger" link :disabled="appState.busy.action" @click="takeArticleOffline(row, load)">下架</el-button>
            <el-button v-if="row.offline" type="primary" link :disabled="appState.busy.action" @click="restore(row)">恢复上架</el-button>
          </div>
          <p v-if="row.status === 'REJECTED' && row.rejectReason" class="review-note"><strong>驳回意见</strong> {{ row.rejectReason }}</p>
        </li>
      </ul>
      <el-empty v-if="!page.loading && !page.records.length" description="没有符合条件的审核记录" :image-size="82" />
    </div>
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    <RejectDialog v-model="rejectVisible" :rejection="rejection" :loading="appState.busy.action" @confirm="handleReject" />
  </section>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { Search } from '@element-plus/icons-vue';
import { approveArticle, fetchReviewPage, rejectArticle, restoreArticle } from '@/api/article';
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
const rejection = reactive({ id: null, title: '', reason: '' });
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

function preview(row) {
  const actions = !row.offline && row.status === 'PENDING'
    ? { approve: handleApprove, reject: openReject }
    : {};
  openRecordDetail(row, actions);
}

function handleApprove(row) {
  return runGuarded(appState.busy, 'action', async () => {
    await approveArticle(row.id);
    dismissPreview(row.id);
    ElMessage.success('已审核通过并发布');
    await reloadQueue();
  }, { onStale: () => {
    dismissPreview(row.id);
    return reloadQueue();
  } });
}

function openReject(row) {
  Object.assign(rejection, { id: row.id, title: row.title, reason: '' });
  rejectVisible.value = true;
}

function handleReject(form) {
  const id = rejection.id;
  return runGuarded(appState.busy, 'action', async () => {
    await rejectArticle(id, rejection.reason.trim());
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
