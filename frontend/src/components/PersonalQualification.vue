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
      <el-button link type="primary" :loading="busy.refresh" @click="load">刷新进度</el-button>
    </header>
    <p v-if="appState.isEditor" class="permission-note">当前账号具有编辑者资格。<RouterLink :to="{ name: 'edit' }">进入创作中心 →</RouterLink></p>
    <form v-if="appState.user.role === 'USER' && !pending" class="qualification-form" @submit.prevent="apply">
      <el-input v-model="reason" aria-label="申请理由" placeholder="说明希望维护的词条领域和申请理由" type="textarea" :rows="3" maxlength="500" show-word-limit />
      <el-button native-type="submit" type="primary" :disabled="!reason.trim()" :loading="busy.action">提交编辑资格申请</el-button>
    </form>
    <ul v-loading="busy.refresh" class="rule-list">
      <li v-for="row in applications" :key="row.id">
        <div class="title-line">
          <span class="chip" :class="APPLICATION_STATUSES[row.status].className">{{ APPLICATION_STATUSES[row.status].label }}</span>
          <span class="meta">{{ dateText(row.createdAt) }}</span>
          <el-button v-if="row.status === 'PENDING'" link type="danger" :disabled="busy.action" @click="withdraw(row)">撤回申请</el-button>
        </div>
        <p>申请理由：{{ row.reason }}</p>
        <p v-if="row.reviewNote" class="permission-note">审核意见：{{ row.reviewNote }}</p>
      </li>
    </ul>
    <p v-if="!busy.refresh && !applications.length" class="meta">暂无申请记录</p>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { fetchMyEditorApplications, submitEditorApplication, withdrawEditorApplication } from '@/api/application';
import { appState, refreshIdentity } from '@/stores/appState';
import { APPLICATION_STATUSES, dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

defineProps({ compact: Boolean });
const reason = ref('');
const applications = ref([]);
const pending = computed(() => applications.value.find((row) => row.status === 'PENDING'));
const busy = reactive({ action: false, refresh: false });

function load() {
  return runGuarded(busy, 'refresh', async () => {
    const [rows] = await Promise.all([fetchMyEditorApplications(), refreshIdentity()]);
    applications.value = rows;
  });
}
onMounted(load);
function apply() {
  return runGuarded(busy, 'action', async () => {
    await submitEditorApplication(reason.value);
    reason.value = '';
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
.qualification-form { display: grid; gap: 10px; justify-items: start; margin-bottom: 12px; }
.permission-note { background: var(--paper-shade); border-left: 3px solid var(--accent); padding: 7px 11px; }
li p { margin: 6px 0; white-space: pre-wrap; overflow-wrap: anywhere; }
</style>
