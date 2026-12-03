<template>
  <div class="maintenance-actions">
    <section>
      <header class="section-head"><h2 class="serif-heading">重复词条合并</h2></header>
      <div class="merge-grid">
        <section class="article-choice source-choice">
          <h3 class="serif-heading">被合并词条</h3>
          <PublishedArticleSelect v-model="source" label="被合并词条" />
          <p v-if="source" class="meta">{{ label(source.categoryId) }} · v{{ source.version }} · <RouterLink :to="articleLink(source.id)">原词条 #{{ source.id }}</RouterLink></p>
        </section>
        <section class="article-choice target-choice">
          <h3 class="serif-heading">保留主词条</h3>
          <PublishedArticleSelect v-model="target" label="保留主词条" />
          <p v-if="target" class="meta">{{ label(target.categoryId) }} · v{{ target.version }} · <RouterLink :to="articleLink(target.id)">主词条 #{{ target.id }}</RouterLink></p>
        </section>
      </div>
      <el-button plain type="primary" :disabled="!source?.id || !target?.id || source.id === target.id"
        :loading="busy.mergePreview" @click="previewMerge">查看合并影响</el-button>
      <aside v-if="mergePreview" class="impact" aria-label="合并影响">
        <h3 class="serif-heading">合并影响确认</h3>
        <p>《{{ mergePreview.source.title }}》归档，原地址{{ mergePreview.oldLinks > 1 ? `及其 ${mergePreview.oldLinks - 1} 个已有旧地址` : '' }}跳转至《{{ mergePreview.target.title }}》。</p>
        <p>合并后的别名：{{ mergePreview.aliases || '无' }}</p>
        <p>保留 {{ mergePreview.references }} 篇站内词条的引用及 {{ mergePreview.favoriteUsers }} 位用户的收藏链接。主词条讨论区将显示来源词条的 {{ mergePreview.discussionComments }} 条评论。</p>
        <el-button type="primary" :loading="busy.merge" @click="merge">确认合并词条</el-button>
      </aside>
    </section>

    <section class="rollback">
      <header class="section-head"><h2 class="serif-heading">版本回退</h2></header>
      <div class="rollback-pickers">
        <PublishedArticleSelect v-model="rollbackTarget" label="回退目标词条" />
        <el-select v-model="rollbackVersion" placeholder="选择历史版本" aria-label="回退至版本" :disabled="!versions.length">
          <el-option v-for="row in versions" :key="row.version" :label="`v${row.version} · ${dayText(row.reviewedAt)}`" :value="row.version" />
        </el-select>
        <el-button plain type="primary" :disabled="!rollbackVersion" :loading="busy.rollbackPreview" @click="previewRollback">查看回退影响</el-button>
      </div>
      <p v-if="rollbackTarget && !versions.length && !loadingVersions" class="meta">此词条暂无可回退的历史版本。</p>
      <aside v-if="rollbackPreview" class="impact" aria-label="回退影响">
        <h3 class="serif-heading">回退影响确认</h3>
        <p>《{{ rollbackPreview.article.title }}》当前为 v{{ rollbackPreview.article.version }}。系统会将 v{{ rollbackPreview.selectedVersion }} 的《{{ rollbackPreview.restoredTitle }}》内容发布为 v{{ rollbackPreview.newVersion }}。</p>
        <p>继续使用原地址。{{ rollbackPreview.references }} 篇站内词条的引用和 {{ rollbackPreview.favoriteUsers }} 位用户的收藏会打开回退后的公开页，已有版本均可对比。</p>
        <div class="row-actions">
          <el-button link type="primary" :loading="busy.diff" @click="compareRollback">{{ comparison ? '收起内容差异' : '查看内容差异' }}</el-button>
          <el-button plain type="danger" :loading="busy.rollback" @click="rollback">确认回退至 v{{ rollbackPreview.selectedVersion }}</el-button>
        </div>
        <ArticleDiff v-if="comparison" :before="comparison[0]" :after="comparison[1]" />
      </aside>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import PublishedArticleSelect from './PublishedArticleSelect.vue';
import ArticleDiff from './ArticleDiff.vue';
import { fetchPublicDetail, fetchVersion, fetchVersions } from '@/api/article';
import { checkMerge, checkRollback, mergeArticles, rollbackArticle } from '@/api/maintenance';
import { appState } from '@/stores/appState';
import { categoryLabel } from '@/utils/categories';
import { dayText } from '@/utils/format';
import { runGuarded } from '@/utils/validation';

const emit = defineEmits(['changed']);
const source = ref(null);
const target = ref(null);
const mergePreview = ref(null);
const rollbackTarget = ref(null);
const rollbackVersion = ref(null);
const rollbackPreview = ref(null);
const comparison = ref(null);
const versions = ref([]);
const loadingVersions = ref(false);
const busy = reactive({ mergePreview: false, merge: false, rollbackPreview: false, rollback: false, diff: false });
const label = (id) => categoryLabel(appState.categories, id);
const articleLink = (id) => ({ name: 'article', params: { id } });

watch([source, target], () => { mergePreview.value = null; });
watch([rollbackTarget, rollbackVersion], () => {
  rollbackPreview.value = null;
  comparison.value = null;
});
async function loadVersions(id) {
  versions.value = [];
  rollbackVersion.value = null;
  loadingVersions.value = Boolean(id);
  if (!id) return;
  const selection = rollbackTarget.value;
  try {
    const history = await fetchVersions(id);
    if (selection === rollbackTarget.value) {
      versions.value = history.slice(1);
      rollbackVersion.value = versions.value[0]?.version || null;
    }
  } catch { /* 请求层已提示。 */ }
  finally { if (selection === rollbackTarget.value) loadingVersions.value = false; }
}
watch(rollbackTarget, (row) => loadVersions(row?.id));

function previewMerge() {
  const from = source.value.id;
  const into = target.value.id;
  return runGuarded(busy, 'mergePreview', async () => {
    const preview = await checkMerge(from, into);
    if (source.value?.id === from && target.value?.id === into) mergePreview.value = preview;
  });
}
function merge() {
  const preview = mergePreview.value;
  return runGuarded(busy, 'merge', async () => {
    await mergeArticles({
      sourceId: preview.source.id, targetId: preview.target.id,
      sourceVersion: preview.source.version, targetVersion: preview.target.version
    });
    source.value = null;
    target.value = null;
    if (rollbackTarget.value) rollbackTarget.value = null;
    emit('changed');
    ElMessage.success('词条已合并，旧链接现在指向主词条');
  }, { onStale: () => { mergePreview.value = null; } });
}
function previewRollback() {
  const id = rollbackTarget.value.id;
  const version = rollbackVersion.value;
  return runGuarded(busy, 'rollbackPreview', async () => {
    const preview = await checkRollback(id, version);
    if (rollbackTarget.value?.id === id && rollbackVersion.value === version) rollbackPreview.value = preview;
  });
}
function compareRollback() {
  if (comparison.value) { comparison.value = null; return; }
  const preview = rollbackPreview.value;
  const id = preview.article.id;
  return runGuarded(busy, 'diff', async () => {
    const [current, prior] = await Promise.all([fetchPublicDetail(id), fetchVersion(id, preview.selectedVersion)]);
    if (preview !== rollbackPreview.value) return;
    comparison.value = [current, { ...prior, categoryId: current.categoryId }];
  });
}
function rollback() {
  const preview = rollbackPreview.value;
  return runGuarded(busy, 'rollback', async () => {
    await rollbackArticle(preview.article.id, { currentVersion: preview.article.version, version: preview.selectedVersion });
    rollbackPreview.value = comparison.value = null;
    emit('changed');
    ElMessage.success(`已将回退内容发布为 v${preview.newVersion}`);
    if (rollbackTarget.value?.id === preview.article.id) await loadVersions(preview.article.id);
  }, { onStale: () => { rollbackPreview.value = null; } });
}
</script>

<style scoped>
.maintenance-actions { min-width: 0; }
.merge-grid, .rollback-pickers { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; margin-bottom: 12px; }
.article-choice { min-width: 0; background: white; border: 1px solid var(--accent); border-radius: 6px; padding: 13px; }
.source-choice { border-color: #a55a50; }
.article-choice h3 { font-size: 1.1rem; margin-bottom: 9px; }
.article-choice .meta { margin-top: 8px; overflow-wrap: anywhere; }
.impact { border-left: 3px solid #ad8142; background: var(--paper-shade); padding: 12px 15px; margin-top: 12px; border-radius: 4px; overflow-wrap: anywhere; }
.impact h3 { font-size: 1.1rem; }
.impact p { margin-block: 6px 9px; }
.rollback { margin-top: 24px; padding-top: 18px; border-top: 1px solid var(--rule); }
.rollback-pickers .el-button { justify-self: start; }
@media (max-width: 680px) { .merge-grid, .rollback-pickers { grid-template-columns: minmax(0, 1fr); } }
</style>
