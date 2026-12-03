<template>
  <section class="view">
    <div class="search-panel">
      <h1>搜索你感兴趣的词条</h1>
      <form class="search-form" role="search" @submit.prevent="search">
        <el-input v-model="keyword" :prefix-icon="Search" aria-label="搜索词条" placeholder="输入词条标题、别名、摘要或正文关键词" maxlength="100" clearable size="large" @clear="search" />
        <el-button native-type="submit" type="primary" size="large">搜索</el-button>
        <el-button size="large" @click="resetFilters">重置</el-button>
      </form>
      <p class="meta search-hint">支持按词条标题、别名、摘要或正文关键词检索</p>
    </div>

    <div class="filter-bar categories" aria-label="按分类筛选">
      <button class="filter-button" :aria-pressed="!categoryId" @click="selectCategory(null)">全部</button>
      <button v-for="item in rootCategories" :key="item.id" class="filter-button" :aria-pressed="activeRoot === item.id" @click="selectCategory(item.id)">
        {{ item.name }}
      </button>
      <el-select v-if="branchCategories.length" :model-value="categoryId" aria-label="筛选子分类" @change="selectCategory">
        <el-option :label="`全部${categoryLabel(appState.categories, activeRoot)}`" :value="activeRoot" />
        <el-option v-for="item in branchCategories" :key="item.id" :label="categoryLabel(appState.categories, item.id)" :value="item.id" />
      </el-select>
    </div>

    <div class="results-heading">
      <h2>{{ route.query.q ? '搜索结果' : '浏览词条' }}</h2>
      <div class="result-meta">
        <span>共 {{ page.total }} 条</span>
        <el-button v-if="categoryId || route.query.q" link type="primary" @click="resetFilters">重置筛选</el-button>
      </div>
    </div>

    <div v-loading="page.loading" class="results" aria-live="polite">
      <ul v-if="page.records.length" class="rule-list">
        <li v-for="row in page.records" :key="row.id">
          <article>
            <div class="title-line">
              <h3 class="serif-heading"><RouterLink :to="articleLink(row.id)"><HighlightText :text="row.title" :query="queryText" /></RouterLink></h3>
              <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
              <span v-if="row.aliases" class="meta">别名：<HighlightText :text="row.aliases" :query="queryText" /></span>
              <span v-else class="meta">{{ row.sourceUrl ? '百科采集' : '原创投稿' }}</span>
            </div>
            <p class="result-summary"><HighlightText :text="row.summary" :query="queryText" /></p>
            <p v-if="queryText && row.matchSnippet" class="match-snippet meta">正文匹配片段：<HighlightText :text="row.matchSnippet" :query="queryText" /></p>
            <div class="row-actions">
              <RouterLink class="read-link" :to="articleLink(row.id)">阅读词条 <el-icon><ArrowRight /></el-icon></RouterLink>
              <el-button v-if="appState.isReviewer" link type="danger" :disabled="appState.busy.action" @click="takeArticleOffline(row, load)">下架</el-button>
            </div>
          </article>
        </li>
      </ul>
      <el-empty v-else-if="!page.loading" :description="queryText ? `未找到与「${queryText}」相关的词条` : '没有找到符合条件的词条'" :image-size="82">
        <p v-if="categoryId" class="meta">当前分类：{{ categoryLabel(appState.categories, categoryId) }}</p>
        <el-button v-if="categoryId || queryText" type="primary" @click="resetFilters">重置搜索与分类</el-button>
      </el-empty>
    </div>

    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ArrowRight, Search } from '@element-plus/icons-vue';
import { fetchPublicPage } from '@/api/article';
import HighlightText from '@/components/HighlightText.vue';
import WikiPager from '@/components/WikiPager.vue';
import { categoryLabel, categoryTrail } from '@/utils/categories';
import { usePagedList } from '@/composables/usePagedList';
import { appState, takeArticleOffline } from '@/stores/appState';

const route = useRoute();
const router = useRouter();
const keyword = ref('');
const queryText = computed(() => typeof route.query.q === 'string' ? Array.from(route.query.q.trim()).slice(0, 100).join('') : '');
const categoryId = computed(() => positiveInteger(route.query.category, null));
const rootCategories = computed(() => appState.categories.filter((item) => !item.parentId));
const activeRoot = computed(() => categoryTrail(appState.categories, categoryId.value)[0]?.id);
const branchCategories = computed(() => activeRoot.value ? appState.categories.filter(({ id, parentId }) =>
  parentId && categoryTrail(appState.categories, id)[0]?.id === activeRoot.value) : []);
const currentPage = computed(() => positiveInteger(route.query.page, 1));
const pageSize = computed(() => {
  const size = positiveInteger(route.query.size, 10);
  return [5, 10, 20, 50].includes(size) ? size : 10;
});
const { page, load } = usePagedList(
  ({ current, size }) => fetchPublicPage({ current, size, q: queryText.value, categoryId: categoryId.value }),
  { canLoad: () => route.name === 'browse', onLoaded: syncPage }
);

function positiveInteger(value, fallback) {
  const number = typeof value === 'string' && /^\d+$/.test(value) ? Number(value) : NaN;
  return Number.isSafeInteger(number) && number > 0 ? number : fallback;
}

function syncPage({ current, size }) {
  if (route.name === 'browse' && (current !== currentPage.value || size !== pageSize.value)) {
    router.replace({ name: 'browse', query: { ...route.query, page: current, size } });
  }
}

function turn(current, size) {
  return router.push({ name: 'browse', query: { ...route.query, page: current, size } });
}

function articleLink(id) {
  return { name: 'article', params: { id }, query: route.query };
}

function setFilters(q, category) {
  const query = { page: 1, size: pageSize.value };
  if (q) query.q = q;
  if (category) query.category = category;
  return router.push({ name: 'browse', query });
}

function search() { return setFilters(keyword.value.trim(), categoryId.value); }
function selectCategory(category) { return setFilters(queryText.value, category); }
function resetFilters() {
  keyword.value = '';
  return setFilters('', null);
}

watch(queryText, () => {
  keyword.value = queryText.value;
}, { immediate: true });

watch([queryText, () => route.query.category, currentPage, pageSize, () => appState.categories], () => {
  if (route.name !== 'browse') return;
  if (route.query.category !== undefined && (!categoryId.value || (
    appState.categoriesReady && !appState.categories.some(({ id }) => id === categoryId.value)
  ))) {
    const query = { ...route.query, page: 1 };
    delete query.category;
    router.replace({ name: 'browse', query });
    return;
  }
  Object.assign(page, { current: currentPage.value, size: pageSize.value });
  load();
}, { immediate: true });
</script>

<style scoped>
.match-snippet { overflow-wrap: anywhere; margin-block: 5px 8px; }
.search-hint { margin-top: 7px; }
.categories .el-select { width: min(100%, 280px); }
.search-panel { padding: 20px clamp(16px, 4vw, 46px) 22px; border-radius: 6px; background: #f1ede4; }
.search-panel h1 { font-size: clamp(24px, 3.2vw, 32px); margin-bottom: 13px; }
.search-form { display: flex; }
.search-form :deep(.el-input__wrapper) { border-radius: 6px 0 0 6px; }
.search-form .el-button { border-radius: 0 6px 6px 0; min-width: 84px; }
.categories { justify-content: center; margin-block: 13px 22px; }
.results-heading, .result-meta { display: flex; justify-content: space-between; align-items: center; gap: 9px; color: var(--muted); }
.results-heading { padding-bottom: 9px; }
.results-heading h2 { font: inherit; }
.result-meta { font-size: 13px; }
.results { min-height: 90px; }
.result-summary {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  margin-block: 5px 8px;
}
.serif-heading a { color: var(--ink); }
.read-link { display: inline-flex; gap: 4px; align-items: center; font-size: 14px; }
@media (max-width: 650px) {
  .categories { justify-content: flex-start; margin-bottom: 16px; }
  .search-form { display: grid; grid-template-columns: minmax(0, 1fr) auto auto; gap: 7px; }
  .search-form .el-input { grid-column: 1 / -1; }
  .search-form .el-button { min-width: 63px; margin-left: 0; border-radius: 6px; }
  .search-form .el-button[type="submit"] { grid-column: 2; }
  .search-form :deep(.el-input__wrapper) { border-radius: 6px; }
  .result-summary { -webkit-line-clamp: 3; }
}
</style>
