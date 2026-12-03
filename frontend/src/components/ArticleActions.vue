<template>
  <el-button :aria-pressed="saved" :loading="busy.favorite" @click="toggle">{{ saved ? '已收藏' : '收藏' }}</el-button>
  <el-button @click="openReport">纠错 / 举报</el-button>
  <el-dialog v-model="reportVisible" title="纠错与举报" width="460px" append-to-body>
    <p class="meta">词条：{{ title }}</p>
    <el-form label-position="top" @submit.prevent="send">
      <el-form-item label="反馈类型">
        <el-radio-group v-model="report.kind"><el-radio value="CORRECTION">内容纠错</el-radio><el-radio value="REPORT">举报词条</el-radio></el-radio-group>
      </el-form-item>
      <el-form-item label="问题描述">
        <el-input v-model="report.description" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <el-button native-type="submit" type="primary" :disabled="!report.description.trim()" :loading="busy.report">提交反馈</el-button>
    </el-form>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { addFavorite, fileReport, isFavorite, recordVisit, removeFavorite } from '@/api/activity';
import { appState, openLogin } from '@/stores/appState';
import { runGuarded } from '@/utils/validation';

const props = defineProps({ id: { type: Number, required: true }, title: { type: String, required: true } });
const saved = ref(false);
const reportVisible = ref(false);
const busy = reactive({ favorite: false, report: false });
const report = reactive({ kind: 'CORRECTION', description: '' });

watch([() => props.id, () => appState.sessionVersion, () => appState.authReady], async ([id], _, onCleanup) => {
  let current = true;
  onCleanup(() => { current = false; });
  saved.value = false;
  reportVisible.value = false;
  if (!appState.user.authenticated) return;
  await Promise.allSettled([
    recordVisit(id),
    isFavorite(id).then((value) => { if (current) saved.value = value; })
  ]);
}, { immediate: true });

function toggle() {
  if (!appState.user.authenticated) return openLogin();
  const wasSaved = saved.value;
  const id = props.id;
  const session = appState.sessionVersion;
  return runGuarded(busy, 'favorite', async () => {
    await (wasSaved ? removeFavorite(id) : addFavorite(id));
    if (id === props.id && session === appState.sessionVersion) saved.value = !wasSaved;
    ElMessage.success(wasSaved ? '已取消收藏' : '已收藏，可在个人中心分组和备注');
  });
}
function openReport() {
  if (!appState.user.authenticated) return openLogin();
  Object.assign(report, { kind: 'CORRECTION', description: '' });
  reportVisible.value = true;
}
function send() {
  return runGuarded(busy, 'report', async () => {
    await fileReport(props.id, report);
    reportVisible.value = false;
    ElMessage.success('已提交，可在个人中心查看处理进度');
  });
}
</script>
