<template>
  <el-dialog v-model="shown" title="历史版本" width="780px" destroy-on-close>
    <p v-if="error" role="alert">{{ error }}</p>
    <el-select v-if="archives.length" v-model="articleId" class="archive-picker" aria-label="选择要查看的词条版本">
      <el-option label="当前主词条" :value="id" />
      <el-option v-for="entry in archives" :key="entry.id" :label="`归档 · ${entry.title}`" :value="entry.id" />
    </el-select>
    <ul v-loading="loading" class="rule-list version-list">
      <li v-for="entry in versions" :key="entry.version">
        <div><strong>v{{ entry.version }} · {{ entry.title }}</strong><p class="meta">{{ dateText(entry.reviewedAt) }} · {{ entry.authorName || '—' }} · {{ entry.changeNote }}</p></div>
        <el-button link type="primary" @click="read(entry.version)">查看</el-button>
      </li>
    </ul>
    <div v-if="versions.length > 1" class="row-actions">
      <el-select v-model="from" aria-label="较早版本"><el-option v-for="entry in versions" :key="entry.version" :label="`v${entry.version}`" :value="entry.version" /></el-select>
      <el-select v-model="to" aria-label="对比版本"><el-option v-for="entry in versions" :key="entry.version" :label="`v${entry.version}`" :value="entry.version" /></el-select>
      <el-button type="primary" plain :disabled="!from || !to || from === to" @click="compare">对比</el-button>
    </div>
    <ArticleDiff v-if="before && after" :before="before" :after="after" />
    <div v-else-if="after" class="historical-text">
      <h2 class="serif-heading">{{ after.title }} · v{{ after.version }}</h2>
      <p v-if="hasSeparateSummary(after)">{{ after.summary }}</p>
      <ArticleText :sections="articleSections(after.body)" id-prefix="historical-" />
      <ArticleSource :url="after.sourceUrl" />
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue';
import { fetchArchivedArticles, fetchVersion, fetchVersions } from '@/api/article';
import ArticleDiff from './ArticleDiff.vue';
import ArticleText from './ArticleText.vue';
import ArticleSource from './ArticleSource.vue';
import { articleSections, hasSeparateSummary } from '@/utils/articleBody';
import { dateText } from '@/utils/format';

const shown = defineModel({ type: Boolean, required: true });
const props = defineProps({
  id: { type: [Number, String], required: true },
  compareFrom: Number,
  compareTo: Number
});
const versions = ref([]);
const archives = ref([]);
const articleId = ref(props.id);
const from = ref(null);
const to = ref(null);
const before = ref(null);
const after = ref(null);
const loading = ref(false);
const error = ref('');
let requestNumber = 0;

async function load(task, apply) {
  const number = ++requestNumber;
  loading.value = true;
  error.value = '';
  try {
    const data = await task();
    if (number === requestNumber) apply(data);
  } catch {
    if (number === requestNumber) error.value = '版本加载失败，请重试。';
  } finally {
    if (number === requestNumber) loading.value = false;
  }
}

watch([shown, () => props.id, () => props.compareFrom, () => props.compareTo], ([visible, id], _, onCleanup) => {
  archives.value = [];
  articleId.value = id;
  if (!visible) return;
  let current = true;
  onCleanup(() => { current = false; });
  fetchArchivedArticles(id).then((rows) => { if (current) archives.value = rows; }).catch(() => {});
}, { immediate: true });

watch([shown, articleId, () => props.compareFrom, () => props.compareTo], ([visible, id]) => {
  requestNumber += 1;
  if (!visible) {
    loading.value = false;
    return;
  }
  versions.value = [];
  before.value = after.value = null;
  load(() => fetchVersions(id), (history) => {
    versions.value = history;
    to.value = history[0]?.version;
    from.value = history[1]?.version;
    if (id === props.id && props.compareFrom < props.compareTo
        && history.some(({ version }) => version === props.compareFrom)
        && history.some(({ version }) => version === props.compareTo)) {
      from.value = props.compareFrom;
      to.value = props.compareTo;
      compare();
    }
  });
}, { immediate: true });
const read = (version) => load(() => fetchVersion(articleId.value, version), (row) => {
  before.value = null;
  after.value = row;
});
const compare = () => load(() => Promise.all([fetchVersion(articleId.value, from.value), fetchVersion(articleId.value, to.value)]),
  (rows) => { [before.value, after.value] = rows; });
</script>

<style scoped>
.version-list li { display: flex; align-items: start; justify-content: space-between; gap: 12px; }
.row-actions { margin-top: 16px; }
.el-select { width: 110px; }
.el-select.archive-picker { width: min(100%, 320px); margin-bottom: 10px; }
.historical-text { padding-top: 18px; }
</style>
