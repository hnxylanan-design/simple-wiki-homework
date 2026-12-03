<template>
  <section class="discussion" aria-labelledby="discussion">
    <h2 id="discussion" tabindex="-1" class="serif-heading">讨论区<span v-if="page.total">（{{ page.total }}）</span></h2>
    <form v-if="appState.user.authenticated" class="discussion-form" @submit.prevent="publish">
      <el-input v-model="content" type="textarea" :autosize="{ minRows: 2, maxRows: 5 }" maxlength="500" aria-label="评论内容" placeholder="写下你的补充或讨论…" />
      <el-button type="primary" native-type="submit" :disabled="!content.trim()" :loading="busy.action">发表评论</el-button>
    </form>
    <el-button v-else link type="primary" @click="openLogin">登录后发表评论</el-button>
    <ul v-loading="page.loading" class="rule-list">
      <li v-for="comment in page.records" :key="comment.id">
        <div class="comment-byline"><strong>{{ comment.displayName }}</strong><time class="meta">{{ dateText(comment.createdAt) }}</time></div>
        <p>{{ comment.content }}</p>
        <div class="row-actions">
          <el-button link type="primary" :aria-pressed="comment.liked" :disabled="busy.action" @click="like(comment)">
            {{ comment.liked ? '已点赞' : '点赞' }} {{ comment.likes }}
          </el-button>
          <el-button v-if="comment.owned" link type="danger" :disabled="busy.action" @click="remove(comment)">删除</el-button>
          <el-button v-else link type="danger" :disabled="busy.report" @click="openReport(comment)">举报</el-button>
        </div>
      </li>
    </ul>
    <p v-if="!page.loading && !page.total" class="meta">暂无评论</p>
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    <el-dialog v-model="reportVisible" title="举报评论" width="min(460px, 94vw)" :close-on-click-modal="!busy.report">
      <el-form ref="reportForm" :model="report" :rules="reportRules" label-position="top" @submit.prevent="submitReport">
        <el-form-item label="举报原因" prop="kind">
          <el-select v-model="report.kind" placeholder="请选择举报原因">
            <el-option v-for="(label, kind) in commentReportKinds" :key="kind" :value="kind" :label="label" />
          </el-select>
        </el-form-item>
        <el-form-item label="举报说明" prop="description">
          <el-input v-model="report.description" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
        <el-button native-type="submit" type="primary" :disabled="!report.kind || !report.description.trim()" :loading="busy.report">提交举报</el-button>
      </el-form>
    </el-dialog>
  </section>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { addComment, deleteComment, fetchComments, likeComment, reportComment } from '@/api/activity';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin } from '@/stores/appState';
import { commentReportKinds, dateText } from '@/utils/format';
import { confirmAction, requiredText, runGuarded } from '@/utils/validation';
import WikiPager from './WikiPager.vue';

const props = defineProps({ id: { type: Number, required: true } });
const content = ref('');
const busy = reactive({ action: false, report: false });
const reportVisible = ref(false);
const reportForm = ref(null);
const report = reactive({ id: null, kind: '', description: '' });
const reportRules = {
  kind: [{ required: true, message: '请选择举报原因', trigger: 'change' }],
  description: requiredText('举报说明', 500)
};
const { page, load, turn, reset } = usePagedList((params) => fetchComments(props.id, params));

watch([() => props.id, () => appState.sessionVersion], () => {
  content.value = '';
  reportVisible.value = false;
  reset();
  load();
}, { immediate: true });

function openReport(comment) {
  if (!appState.user.authenticated) return openLogin();
  Object.assign(report, { id: comment.id, kind: '', description: '' });
  reportForm.value?.clearValidate();
  reportVisible.value = true;
}

function submitReport() {
  const { id, kind, description } = report;
  const session = appState.sessionVersion;
  return runGuarded(busy, 'report', async () => {
    if (session !== appState.sessionVersion) return;
    await reportComment(id, { kind, description: description.trim() });
    reportVisible.value = false;
    ElMessage.success('举报已提交，等待审核员处理');
  }, { form: reportForm.value });
}

function publish() {
  if (!content.value.trim()) return;
  const id = props.id;
  const session = appState.sessionVersion;
  const submitted = content.value;
  return runGuarded(busy, 'action', async () => {
    await addComment(id, submitted);
    if (id !== props.id || session !== appState.sessionVersion) return;
    if (content.value === submitted) content.value = '';
    page.current = 1;
    await load();
  });
}
function like(comment) {
  if (!appState.user.authenticated) return openLogin();
  return runGuarded(busy, 'action', async () => {
    await likeComment(comment.id, !comment.liked);
    await load();
  }, { onStale: load });
}
function remove(comment) {
  const id = props.id;
  const session = appState.sessionVersion;
  return runGuarded(busy, 'action', async () => {
    if (!(await confirmAction('删除这条评论？'))) return;
    if (id !== props.id || session !== appState.sessionVersion) return;
    await deleteComment(comment.id);
    await load();
  }, { onStale: load });
}
</script>

<style scoped>
.discussion { clear: both; padding-top: 16px; border-top: 1px solid var(--rule); margin-top: 22px; }
.discussion h2 { margin: 0 0 10px; scroll-margin-top: 25px; }
.discussion-form { display: flex; align-items: end; gap: 10px; margin-bottom: 14px; }
.comment-byline { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 12px; overflow-wrap: anywhere; }
li p { margin-block: 5px; white-space: pre-wrap; overflow-wrap: anywhere; font-size: .94em; }
.row-actions { gap: 6px 14px; }
.row-actions .el-button { min-height: 32px; }
@media (max-width: 480px) {
  .discussion-form { flex-direction: column; }
  .row-actions .el-button { min-height: 40px; }
}
</style>
