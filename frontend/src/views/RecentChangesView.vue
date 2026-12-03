<template>
  <section class="view">
    <header class="section-head"><h1>最近更改</h1></header>
    <form class="filter-bar changes-filters" @submit.prevent="applyFilters">
      <el-select v-model="filters.range" aria-label="时间范围" placeholder="全部时间" @change="applyFilters">
        <el-option label="全部时间" value="" />
        <el-option label="最近 24 小时" value="24h" />
        <el-option label="最近 7 天" value="7d" />
      </el-select>
      <el-select v-model="filters.categoryId" placeholder="全部分类" aria-label="分类" clearable @change="applyFilters">
        <el-option v-for="item in appState.categories" :key="item.id" :label="categoryLabel(appState.categories, item.id)" :value="item.id" />
      </el-select>
      <el-input v-model="filters.author" aria-label="编辑者名称" placeholder="按编辑者名称筛选" maxlength="64" clearable @clear="applyFilters" />
      <el-button type="primary" native-type="submit">筛选</el-button>
      <el-button @click="resetFilters">重置</el-button>
    </form>

    <div v-loading="page.loading" class="recent-changes" aria-live="polite">
      <ul class="rule-list">
        <li v-for="row in page.records" :key="`${row.articleId}:${row.version}`">
          <div class="title-line">
            <h2 class="serif-heading"><RouterLink :to="articleLink(row)">{{ row.title }}</RouterLink></h2>
            <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
            <span class="chip">v{{ row.version }}</span>
          </div>
          <p class="meta">{{ row.authorName || '—' }} · {{ dateText(row.reviewedAt) }}</p>
          <p class="change-note">{{ row.changeNote || '—' }}</p>
          <div class="row-actions">
            <RouterLink :to="articleLink(row)">阅读词条</RouterLink>
            <RouterLink :to="articleLink(row, { history: '1' })">版本历史</RouterLink>
            <RouterLink v-if="row.version > 1" :to="articleLink(row, { history: '1', from: row.version - 1, to: row.version })">对比上一版</RouterLink>
          </div>
        </li>
      </ul>
      <el-empty v-if="!page.loading && !page.total" description="没有符合条件的更改记录" :image-size="82" />
    </div>
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { onMounted, reactive } from 'vue';
import { fetchRecentChanges } from '@/api/article';
import WikiPager from '@/components/WikiPager.vue';
import { usePagedList } from '@/composables/usePagedList';
import { appState } from '@/stores/appState';
import { categoryLabel } from '@/utils/categories';
import { dateText } from '@/utils/format';

const filters = reactive({ range: '', categoryId: null, author: '' });
const applied = reactive({ ...filters });
const { page, load, turn } = usePagedList((params) => fetchRecentChanges({ ...params, ...applied }));
page.size = 20;

function applyFilters() {
  Object.assign(applied, filters, { categoryId: filters.categoryId || null, author: filters.author.trim() });
  page.current = 1;
  return load();
}

function resetFilters() {
  Object.assign(filters, { range: '', categoryId: null, author: '' });
  return applyFilters();
}

const articleLink = (row, query = {}) => ({ name: 'article', params: { id: row.articleId }, query });
onMounted(load);
</script>

<style scoped>
.changes-filters .el-select { width: min(180px, 100%); }
.changes-filters .el-input { width: min(220px, 100%); }
.recent-changes { min-height: 90px; }
.recent-changes li { overflow-wrap: anywhere; }
.recent-changes .meta { margin-top: 4px; }
.change-note { white-space: pre-wrap; margin-block: 6px; }
@media (max-width: 480px) {
  .changes-filters { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .changes-filters .el-select, .changes-filters .el-input { width: 100%; }
  .changes-filters .el-input { grid-column: 1 / -1; }
  .changes-filters .el-button { margin-left: 0; }
}
</style>
