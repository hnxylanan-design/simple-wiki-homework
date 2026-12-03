<template>
  <section class="view">
    <header class="section-head">
      <h1>我的投稿</h1>
      <RouterLink v-if="appState.isEditor" :to="{ name: 'edit' }" class="el-button el-button--primary">
        <el-icon><Plus /></el-icon> 新建词条
      </RouterLink>
    </header>
    <el-skeleton v-if="!appState.authReady" :rows="5" animated aria-label="正在加载登录状态" />
    <RolePrompt v-else-if="!appState.isEditor" label="编辑者" @login="openLogin" />
    <template v-else>
      <section v-if="!active || active === 'DRAFT'" class="draft-box" aria-labelledby="draft-box-title">
        <h2 id="draft-box-title" class="serif-heading">草稿箱</h2>
        <p v-if="!drafts.length && active !== 'DRAFT'" class="meta">暂无本地草稿</p>
        <ul v-else class="rule-list">
          <li v-for="draft in drafts" :key="draft.id" class="draft-row">
            <div>
              <h3 class="serif-heading">{{ draft.title.trim() || '未命名草稿' }}</h3>
              <p class="meta">保存于 {{ dateText(draft.savedAt) }}</p>
            </div>
            <div class="row-actions">
              <RouterLink :to="{ name: 'edit', query: { draft: draft.id } }">继续编辑</RouterLink>
              <el-button link type="danger" @click="removeDraft(draft)">删除草稿</el-button>
            </div>
          </li>
        </ul>
      </section>
      <div class="submission-tools">
        <form class="submission-search" role="search" @submit.prevent="search">
          <el-input v-model="keyword" :prefix-icon="Search" aria-label="搜索投稿" placeholder="搜索标题或摘要" maxlength="100" clearable @clear="search" />
          <el-button native-type="submit" type="primary" plain>搜索</el-button>
        </form>
        <el-select v-model="categoryId" aria-label="按分类筛选" placeholder="全部分类" clearable @change="reloadFromStart">
          <el-option v-for="category in appState.categories" :key="category.id" :label="category.name" :value="category.id" />
        </el-select>
      </div>
      <div class="filter-bar submission-filters" aria-label="按审核状态筛选">
        <button v-for="filter in filters" :key="filter.value" class="filter-button" :aria-pressed="active === filter.value" @click="select(filter.value)">
          {{ filter.label }}
        </button>
      </div>
      <div v-loading="page.loading">
        <ul class="rule-list">
          <li v-for="row in page.records" :key="row.id" class="submission-row">
            <div>
              <div class="title-line">
                <h2 class="serif-heading">{{ row.title }}</h2>
                <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
                <span class="meta">{{ row.revisionOf ? `修订 v${row.baseVersion} → v${row.baseVersion + 1}` : '新词条' }}</span>
              </div>
              <p class="result-summary">{{ row.summary }}</p>
            </div>
            <span v-if="ARTICLE_STATUSES[row.status]" class="chip" :class="ARTICLE_STATUSES[row.status].className">
              {{ row.status === 'PUBLISHED' ? '已通过' : ARTICLE_STATUSES[row.status].label }}
            </span>
            <div class="meta submission-meta">
              <span>{{ row.status === 'DRAFT' ? '保存于' : '提交于' }} {{ dateText(row.status === 'DRAFT' ? row.updatedAt : row.createdAt) }}</span>
              <span v-if="row.reviewedAt">审核于 {{ dateText(row.reviewedAt) }}</span>
              <span v-if="row.reviewerName">审核员 {{ row.reviewerName }}</span>
            </div>
            <div class="row-actions submission-action">
              <RouterLink v-if="row.status === 'DRAFT'" :to="{ name: 'edit', query: { revisionDraft: row.id } }">继续编辑</RouterLink>
              <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="removeServerDraft(row)">删除草稿</el-button>
              <el-button v-else link type="primary" @click="openRecordDetail(row)">查看详情</el-button>
              <RouterLink v-if="row.status === 'PUBLISHED'" :to="{ name: 'article', params: { id: row.revisionOf || row.id } }">查看词条</RouterLink>
              <RouterLink v-if="row.status === 'PUBLISHED'" :to="{ name: 'article', params: { id: row.revisionOf || row.id }, query: { history: '1' } }">历史对比</RouterLink>
              <RouterLink v-if="row.status === 'PUBLISHED'" :to="{ name: 'edit', query: { revise: row.revisionOf || row.id } }">发起修订</RouterLink>
              <el-button v-if="row.status === 'REJECTED'" link type="primary" @click="refill(row)">修改并重提</el-button>
              <el-button v-if="row.status === 'PENDING'" link type="danger" :disabled="appState.busy.action" @click="withdraw(row)">撤回</el-button>
            </div>
            <p v-if="row.changeNote" class="change-note">修改说明：{{ row.changeNote }}</p>
            <p v-if="row.rejectReason" class="review-note"><strong>审核意见</strong> {{ row.rejectReason }}</p>
          </li>
        </ul>
        <el-empty v-if="!page.loading && !page.records.length" description="暂无符合条件的投稿" :image-size="82" />
      </div>
      <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    </template>
  </section>
</template>

<script setup>
import { ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Plus, Search } from '@element-plus/icons-vue';
import { deleteRevisionDraft, fetchMinePage, withdrawArticle } from '@/api/article';
import RolePrompt from '@/components/RolePrompt.vue';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin, openRecordDetail } from '@/stores/appState';
import { articleFields, deleteDraft, listDrafts } from '@/utils/draftStorage';
import { ARTICLE_STATUSES, dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

const router = useRouter();
const active = ref('');
const keyword = ref('');
const categoryId = ref(null);
const drafts = ref([]);
let submittedKeyword = '';
const filters = [
  { value: '', label: '全部' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING', label: '待审核' },
  { value: 'PUBLISHED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' }
];
const { page, load, turn, reset } = usePagedList(
  ({ current, size }) => fetchMinePage({
    current, size, status: active.value || undefined, q: submittedKeyword, categoryId: categoryId.value || undefined
  }),
  { canLoad: () => appState.authReady && appState.isEditor }
);

function reloadFromStart() {
  page.current = 1;
  return load();
}

function search() {
  submittedKeyword = keyword.value.trim();
  return reloadFromStart();
}

function select(status) {
  if (active.value === status) return;
  active.value = status;
  return reloadFromStart();
}

function refill(row) {
  appState.revisionDraft = {
    ...articleFields(row),
    basicInfo: row.basicInfo,
    baseVersion: row.baseVersion,
    changeNote: row.changeNote,
    sourceArticleId: row.id,
    rejectNote: row.rejectReason,
    reviewerName: row.reviewerName,
    reviewedAt: row.reviewedAt
  };
  return router.push({ name: 'edit', query: row.revisionOf ? { revise: row.revisionOf } : {} });
}

function withdraw(row) {
  const session = appState.sessionVersion;
  return runGuarded(appState.busy, 'action', async () => {
    if (!(await confirmAction(`撤回《${row.title}》？撤回后将从投稿列表和审核队列移除。`))) return;
    if (session !== appState.sessionVersion) return;
    await withdrawArticle(row.id);
    ElMessage.success('已撤回投稿');
    await load();
  }, { onStale: load });
}

function removeServerDraft(row) {
  return runGuarded(appState.busy, 'action', async () => {
    if (!(await confirmAction('删除这份修订草稿？'))) return;
    await deleteRevisionDraft(row.id);
    await load();
  });
}

async function removeDraft(draft) {
  const session = appState.sessionVersion;
  if (!(await confirmAction(`删除草稿《${draft.title.trim() || '未命名草稿'}》？`))) return;
  if (session !== appState.sessionVersion) return;
  try {
    const username = appState.user.username;
    deleteDraft(username, draft.id);
    drafts.value = listDrafts(username);
    ElMessage.success('草稿已删除');
  } catch {
    ElMessage.error('此浏览器无法删除草稿');
  }
}

watch([() => appState.authReady, () => appState.sessionVersion], () => {
  active.value = '';
  keyword.value = '';
  submittedKeyword = '';
  categoryId.value = null;
  drafts.value = appState.isEditor ? listDrafts(appState.user.username) : [];
  reset();
  load();
}, { immediate: true });
</script>

<style scoped>
.draft-box { margin-bottom: 21px; padding-bottom: 12px; border-bottom: 1px solid var(--rule); }
.draft-box > .serif-heading { margin-bottom: 8px; }
.draft-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.draft-row .row-actions { flex-shrink: 0; }
.submission-tools { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.submission-tools .el-select { width: 150px; }
.submission-search { display: flex; gap: 5px; width: min(100%, 320px); }
.submission-filters { margin-bottom: 17px; }
.submission-row { display: grid; grid-template-columns: minmax(0, 1fr) 64px minmax(132px, auto) auto; align-items: center; gap: 10px 15px; }
.serif-heading { overflow-wrap: anywhere; }
.submission-action { justify-self: end; }
.submission-meta { display: grid; gap: 3px; }
.result-summary { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; margin-top: 4px; }
.review-note { grid-column: 1 / -1; border-left: 3px solid #a34842; background: #f7eae8; padding: 10px 13px; border-radius: 4px; overflow-wrap: anywhere; white-space: pre-wrap; }
.change-note { grid-column: 1 / -1; background: var(--paper-shade); padding: 7px 10px; overflow-wrap: anywhere; }
.review-note strong { margin-right: 6px; }
@media (max-width: 660px) {
  .submission-row { grid-template-columns: minmax(0, 1fr) auto; gap: 6px 10px; }
  .submission-row > .chip { justify-self: end; }
}
</style>
