<template>
  <section v-if="compact && pending" class="qualification overview-qualification">
    <header class="section-head">
      <div class="title-line"><h2 class="serif-heading">编辑者资格申请</h2><span class="chip chip--pending">待审批</span></div>
      <RouterLink :to="{ name: 'personal', query: { section: 'qualification' } }">查看进度 →</RouterLink>
    </header>
    <p class="meta">{{ dateText(pending.createdAt) }} · {{ pending.reason }}</p>
    <el-button link type="danger" :disabled="busy.action" @click="withdraw(pending)">撤回申请</el-button>
  </section>
  <section v-else-if="!compact" class="qualification">
    <header class="section-head">
      <h2 class="serif-heading">编辑者资格</h2>
      <el-button link type="primary" :loading="busy.refresh" :disabled="busy.quiz || busy.action" @click="load">刷新进度</el-button>
    </header>
    <p v-if="appState.isEditor" class="permission-note">当前账号具有编辑者资格。<RouterLink :to="{ name: 'edit' }">进入创作中心 →</RouterLink></p>
    <section v-if="canTakeQuiz" v-loading="busy.refresh" class="quiz-card">
      <h3 class="serif-heading">百科编辑规范知识测试</h3>
      <p>随机抽取 10 道单选题，每题 10 分，80 分及格。通过后可提交资格申请，仍需审核员审批。</p>
      <p v-if="quizStatus" class="meta">
        {{ quizStatus.hasPassed ? '已通过知识测试' : '尚未通过知识测试' }}
        <template v-if="quizStatus.latestScore != null"> · 最近一次得分 {{ quizStatus.latestScore }} 分</template>
        <template v-if="quizStatus.latestPassedAt"> · 通过时间 {{ dateText(quizStatus.latestPassedAt) }}</template>
      </p>
      <el-button v-if="quizStatus && (!attempt || graded)" :loading="busy.quiz" :disabled="busy.action || busy.refresh" @click="startQuiz">
        {{ attempt || quizStatus.latestAttemptId ? '重新参加测试' : '开始知识测试' }}
      </el-button>
      <form v-if="attempt && !graded" class="quiz-form" @submit.prevent="gradeQuiz">
        <ol class="rule-list">
          <li v-for="(item, index) in attempt.questions" :key="item.id" :ref="(node) => setQuestionNode(item.id, node)">
            <strong :id="`quiz-question-${item.id}`">{{ index + 1 }}. {{ item.question }}</strong>
            <el-radio-group v-model="answers[item.id]" :aria-labelledby="`quiz-question-${item.id}`" :disabled="busy.quiz">
              <el-radio v-for="option in options" :key="option" :value="option">{{ option }}. {{ item[`option${option}`] }}</el-radio>
            </el-radio-group>
          </li>
        </ol>
        <div class="quiz-toolbar">
          <span class="meta" aria-live="polite">已答 {{ answered }} / {{ attempt.totalQuestions }} 题</span>
          <el-button v-if="firstUnanswered" link type="primary" @click="goToUnanswered">跳到未答题</el-button>
          <el-button native-type="submit" type="primary" :loading="busy.quiz" :disabled="Boolean(firstUnanswered) || busy.action">提交答卷</el-button>
        </div>
      </form>
      <div v-if="graded" class="quiz-result">
        <p role="status"><strong>{{ graded.score }} 分</strong> · {{ graded.passed ? '通过' : '未通过' }} · 答对 {{ graded.correctCount }} / {{ graded.totalQuestions }} 题</p>
        <details>
          <summary>查看 {{ graded.totalQuestions }} 道逐题解析</summary>
          <ol class="rule-list">
          <li v-for="(detail, index) in graded.details" :key="detail.questionId">
            <div class="title-line">
              <strong>{{ index + 1 }}. {{ questionsById[detail.questionId]?.question }}</strong>
              <span class="chip" :class="detail.correct ? 'chip--published' : 'chip--rejected'">{{ detail.correct ? '正确' : '错误' }}</span>
            </div>
            <p class="meta">你的答案 {{ detail.selectedOption || '未作答' }} · 正确答案 {{ detail.correctOption }}. {{ questionsById[detail.questionId]?.[`option${detail.correctOption}`] }}</p>
            <p>{{ detail.explanation }}</p>
          </li>
          </ol>
        </details>
      </div>
    </section>
    <form v-if="canTakeQuiz && quizStatus?.hasPassed" class="qualification-form" @submit.prevent="apply">
      <el-input v-model="reason" aria-label="申请理由" placeholder="说明希望维护的词条领域和申请理由" type="textarea" :rows="3" maxlength="500" show-word-limit />
      <el-button native-type="submit" type="primary" :disabled="!reason.trim() || busy.quiz || busy.refresh" :loading="busy.action">提交编辑资格申请</el-button>
    </form>
    <h3 v-if="applications.length" class="serif-heading">申请记录</h3>
    <ul v-loading="busy.refresh" class="rule-list">
      <li v-for="row in visibleApplications" :key="row.id">
        <div class="title-line">
          <span class="chip" :class="APPLICATION_STATUSES[row.status].className">{{ APPLICATION_STATUSES[row.status].label }}</span>
          <span class="meta">{{ dateText(row.createdAt) }}</span>
          <el-button v-if="row.status === 'PENDING'" link type="danger" :disabled="busy.action" @click="withdraw(row)">撤回申请</el-button>
        </div>
        <p v-if="row.quizScore != null" class="meta">知识测试：{{ row.quizScore }} 分 · {{ dateText(row.quizPassedAt) }}通过</p>
        <p>申请理由：{{ row.reason }}</p>
        <p v-if="row.reviewNote" class="permission-note">审核意见：{{ row.reviewNote }}</p>
      </li>
    </ul>
    <el-button v-if="applications.length > 4" link type="primary" @click="showAllHistory = !showAllHistory">
      {{ showAllHistory ? '收起较早记录' : `查看全部 ${applications.length} 条记录` }}
    </el-button>
    <p v-if="!busy.refresh && !applications.length" class="meta">暂无申请记录</p>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { fetchEditorQuizStatus, fetchMyEditorApplications, startEditorQuiz, submitEditorQuiz, submitEditorApplication, withdrawEditorApplication } from '@/api/application';
import { appState, refreshIdentity } from '@/stores/appState';
import { APPLICATION_STATUSES, dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

const props = defineProps({ compact: Boolean });
const reason = ref('');
const applications = ref([]);
const showAllHistory = ref(false);
const visibleApplications = computed(() => showAllHistory.value ? applications.value : applications.value.slice(0, 4));
const pending = computed(() => applications.value.find((row) => row.status === 'PENDING'));
const busy = reactive({ action: false, refresh: false, quiz: false });
const canTakeQuiz = computed(() => !props.compact && appState.user.role === 'USER' && !pending.value);
const quizStatus = ref(null);
const attempt = ref(null);
const answers = ref({});
const graded = ref(null);
const options = ['A', 'B', 'C', 'D'];
const answered = computed(() => Object.keys(answers.value).length);
const firstUnanswered = computed(() => attempt.value?.questions.find(({ id }) => !answers.value[id]));
const questionNodes = new Map();

function setQuestionNode(id, node) {
  if (node) questionNodes.set(id, node);
  else questionNodes.delete(id);
}

function goToUnanswered() {
  const node = questionNodes.get(firstUnanswered.value?.id);
  node?.scrollIntoView({ block: 'center' });
  node?.querySelector('[type="radio"]')?.focus({ preventScroll: true });
}
const questionsById = computed(() => Object.fromEntries((attempt.value?.questions || []).map((item) => [item.id, item])));

function load() {
  return runGuarded(busy, 'refresh', async () => {
    const [rows] = await Promise.all([fetchMyEditorApplications(), refreshIdentity()]);
    applications.value = rows;
    if (canTakeQuiz.value) await loadQuizStatus();
  });
}
onMounted(load);
async function loadQuizStatus() {
  const status = await fetchEditorQuizStatus();
  quizStatus.value = status;
}

function startQuiz() {
  return runGuarded(busy, 'quiz', async () => {
    attempt.value = await startEditorQuiz();
    answers.value = {};
    graded.value = null;
  });
}

function gradeQuiz() {
  if (!attempt.value || answered.value !== attempt.value.totalQuestions) return;
  return runGuarded(busy, 'quiz', async () => {
    graded.value = await submitEditorQuiz({ attemptId: attempt.value.attemptId, answers: answers.value });
    const result = graded.value;
    quizStatus.value = {
      ...quizStatus.value,
      hasPassed: result.passed || quizStatus.value.hasPassed,
      latestScore: result.score,
      latestAttemptId: result.attemptId,
      latestPassedAt: result.passed ? result.submittedAt : quizStatus.value.latestPassedAt
    };
    await loadQuizStatus();
  }, { onStale: () => {
    attempt.value = null;
    answers.value = {};
    return load();
  } });
}

function apply() {
  if (!canTakeQuiz.value || !quizStatus.value?.hasPassed || !reason.value.trim()) return;
  return runGuarded(busy, 'action', async () => {
    await submitEditorApplication({ reason: reason.value.trim() });
    reason.value = '';
    attempt.value = null;
    graded.value = null;
    answers.value = {};
    await load();
  }, { onStale: load });
}
async function withdraw(row) {
  if (!(await confirmAction('撤回这份待审核申请？'))) return;
  return runGuarded(busy, 'action', async () => {
    await withdrawEditorApplication(row.id);
    await load();
  }, { onStale: load });
}
</script>

<style scoped>
.overview-qualification { background: white; border: 1px solid var(--rule); border-radius: 6px; padding: 13px; margin-bottom: 20px; overflow-wrap: anywhere; }
.overview-qualification .section-head { margin-bottom: 6px; }
.quiz-card { background: var(--paper-shade); border: 1px solid var(--rule); border-radius: 6px; padding: 14px; margin-bottom: 16px; }
.quiz-card > p, .quiz-form > p { margin: 7px 0; }
.quiz-form, .quiz-result { margin-top: 12px; }
.quiz-form :deep(.el-radio-group) { display: grid; grid-template-columns: minmax(0, 1fr); gap: 4px; margin-top: 6px; }
.quiz-form :deep(.el-radio) { align-items: start; height: auto; min-height: 32px; margin: 0; padding-block: 6px; }
.quiz-form :deep(.el-radio__input) { flex: none; margin-top: 3px; }
.quiz-form :deep(.el-radio__label) { min-width: 0; line-height: 1.5; white-space: normal; overflow-wrap: anywhere; }
.quiz-toolbar { position: sticky; bottom: 0; z-index: 1; display: flex; flex-wrap: wrap; align-items: center; gap: 6px 10px; background: var(--paper-shade); padding-block: 9px; }
.quiz-toolbar :deep(.el-button) { margin-left: 0; }
summary { cursor: pointer; color: var(--accent); padding-block: 6px; }
@media (max-width: 480px) { .quiz-form :deep(.el-radio) { min-height: 42px; } }
.qualification-form { display: grid; gap: 10px; justify-items: start; margin-bottom: 12px; }
.permission-note { background: var(--paper-shade); border-left: 3px solid var(--accent); padding: 7px 11px; }
li p { margin: 6px 0; white-space: pre-wrap; overflow-wrap: anywhere; }
</style>
