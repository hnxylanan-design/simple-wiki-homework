<template>
  <section class="view">
    <header class="section-head"><h1>编辑者资格审批</h1></header>
    <el-skeleton v-if="!appState.authReady" :rows="5" animated aria-label="正在加载登录状态" />
    <RolePrompt v-else-if="!appState.isReviewer" label="审核员" @login="openLogin" />
    <div v-else class="approval-grid">
      <section class="applications">
      <form class="application-search" role="search" @submit.prevent="search">
        <el-input
          v-model="keyword"
          :prefix-icon="Search"
          aria-label="搜索申请人"
          placeholder="搜索账号或昵称"
          maxlength="100"
          :count-graphemes="countCodePoints"
          clearable
          @clear="search"
        />
        <el-button native-type="submit" type="primary" plain>搜索</el-button>
      </form>
      <div class="filter-bar application-filters" aria-label="按申请状态筛选">
        <button
          v-for="filter in filters"
          :key="filter.value"
          type="button"
          class="filter-button"
          :aria-pressed="status === filter.value"
          @click="selectStatus(filter.value)"
        >
          {{ filter.label }}
        </button>
      </div>
      <div v-loading="page.loading">
        <ul class="rule-list">
          <li v-for="row in page.records" :key="row.id" class="application-row">
            <div class="title-line">
              <h2 class="serif-heading">{{ row.displayName }}</h2>
              <span class="meta">{{ row.username }}</span>
              <span class="chip" :class="APPLICATION_STATUSES[row.status].className">{{ APPLICATION_STATUSES[row.status].label }}</span>
            </div>
            <p class="meta">提交于 {{ dateText(row.createdAt) }}</p>
            <p v-if="row.quizScore != null" class="meta">知识测试：{{ row.quizScore }} 分 · {{ dateText(row.quizPassedAt) }}通过</p>
            <p class="application-text">{{ row.reason }}</p>
            <p v-if="row.reviewedAt" class="meta">
              审核员 {{ row.reviewerName }}（{{ row.reviewerUsername }}） · {{ dateText(row.reviewedAt) }}
            </p>
            <p v-if="row.reviewNote" class="application-text"><strong>审核意见</strong> {{ row.reviewNote }}</p>
            <div v-if="row.status === 'PENDING'" class="row-actions">
              <el-button type="primary" plain :disabled="busy.action" @click="approve(row)">通过</el-button>
              <el-button type="danger" plain :disabled="busy.action" @click="openReject(row)">驳回</el-button>
            </div>
          </li>
        </ul>
        <el-empty v-if="!page.loading && !page.records.length" description="暂无符合条件的编辑者申请" :image-size="82" />
      </div>
      <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
      </section>
      <section class="authorized-editors">
        <header class="section-head"><h2 class="serif-heading">已授权编辑者</h2></header>
        <ul v-loading="editors.page.loading" class="rule-list">
          <li v-for="editor in editors.page.records" :key="editor.username" class="editor-line">
            <span>{{ editor.displayName }} <span class="meta">{{ editor.username }}</span></span>
            <el-button link type="danger" @click="openRevoke(editor)">撤销资格</el-button>
          </li>
        </ul>
        <p v-if="!editors.page.loading && !editors.page.total" class="meta">暂无已授权编辑者</p>
        <WikiPager v-if="editors.page.total" :page="editors.page" @turn="editors.turn(...$event)" />
      </section>
      <RejectDialog
        v-model="rejectVisible"
        :title="rejection.username ? '撤销编辑资格' : '驳回编辑者申请'"
        :rejection="rejection"
        :loading="busy.action"
        @confirm="reject"
      />
    </div>
  </section>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Search } from '@element-plus/icons-vue';
import { approveEditorApplication, fetchActiveEditors, fetchEditorApplications, rejectEditorApplication, revokeEditor } from '@/api/application';
import RejectDialog from '@/components/RejectDialog.vue';
import RolePrompt from '@/components/RolePrompt.vue';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin, refreshGovernanceCounts } from '@/stores/appState';
import { APPLICATION_STATUSES, dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

const status = ref('PENDING');
const keyword = ref('');
let submittedKeyword = '';
const countCodePoints = (value) => Array.from(value || '').length;
const filters = [
  { value: '', label: '全部' },
  ...Object.entries(APPLICATION_STATUSES).map(([value, { label }]) => ({ value, label }))
];
const rejectVisible = ref(false);
const rejection = reactive({ id: null, title: '', reason: '', username: null });
const busy = reactive({ action: false });

const { page, load, turn, reset } = usePagedList(
  ({ current, size }) => fetchEditorApplications({ current, size, status: status.value, q: submittedKeyword }),
  { canLoad: () => appState.authReady && appState.isReviewer }
);

const editors = usePagedList(fetchActiveEditors, { canLoad: () => appState.isReviewer });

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

function reload() {
  return Promise.all([load(), editors.load(), refreshGovernanceCounts()]);
}

function approve(row) {
  const session = appState.sessionVersion;
  return runGuarded(busy, 'action', async () => {
    if (!(await confirmAction(`通过 ${row.displayName}（${row.username}）的申请并授予编辑权限？`))) return;
    if (session !== appState.sessionVersion) return;
    await approveEditorApplication(row.id);
    ElMessage.success('申请已通过');
    await reload();
  }, { onStale: reload });
}

function openReject(row) {
  Object.assign(rejection, { username: null, id: row.id, title: `${row.displayName}（${row.username}）`, reason: '' });
  rejectVisible.value = true;
}

function openRevoke(editor) {
  Object.assign(rejection, { id: null, username: editor.username, title: editor.displayName, reason: '' });
  rejectVisible.value = true;
}

function reject(form) {
  if (!form) return;
  const session = appState.sessionVersion;
  const { id, reason, username } = rejection;
  return runGuarded(busy, 'action', async () => {
    if (session !== appState.sessionVersion) return;
    if (username) await revokeEditor(username, reason.trim());
    else await rejectEditorApplication(id, reason.trim());
    rejectVisible.value = false;
    ElMessage.success(username ? '已撤销编辑资格' : '申请已驳回');
    await reload();
  }, { form, onStale: () => {
    rejectVisible.value = false;
    return reload();
  } });
}

watch([() => appState.authReady, () => appState.sessionVersion], () => {
  status.value = 'PENDING';
  keyword.value = '';
  submittedKeyword = '';
  rejectVisible.value = false;
  reset();
  editors.reset();
  reload();
}, { immediate: true });
</script>

<style scoped>
.approval-grid { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(280px, 1fr); gap: 24px; }
.authorized-editors { background: white; border: 1px solid var(--rule); border-radius: 5px; padding: 13px; align-self: start; }
.editor-line { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 4px 12px; }
.editor-line > span { min-width: 0; overflow-wrap: anywhere; }
.authorized-editors .rule-list > li { padding-block: 10px; }
.applications .rule-list { display: grid; gap: 12px; border-top: 0; }
.applications .application-row { border: 1px solid var(--rule); border-radius: 6px; padding: 12px; }
@media (max-width: 760px) { .approval-grid { grid-template-columns: minmax(0, 1fr); } }
.application-search { display: flex; gap: 6px; width: min(100%, 330px); margin-bottom: 12px; }
.application-filters { margin-bottom: 16px; }
.application-row { display: grid; gap: 6px; overflow-wrap: anywhere; }
.application-text { white-space: pre-wrap; }
.application-row .row-actions { margin-top: 4px; }
</style>
