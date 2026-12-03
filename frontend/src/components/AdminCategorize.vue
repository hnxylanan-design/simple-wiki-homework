<template>
  <section class="reclassify">
    <header class="section-head">
      <h2 class="serif-heading">词条重新归类</h2>
      <span class="meta">{{ selectedCategory ? label(selectedCategory) : '全部分类' }}</span>
    </header>
    <form class="search-form" role="search" @submit.prevent="search">
      <el-input v-model="keyword" placeholder="搜索标题或摘要" maxlength="100" clearable aria-label="搜索要归类的词条" @clear="resetSearch" />
      <el-button native-type="submit" plain type="primary">搜索</el-button>
    </form>
    <div v-if="selected.size" class="group-preview">
      <p>已选 {{ selected.size }} 篇</p>
      <div class="row-actions">
        <el-select v-model="destination" aria-label="目标分类" placeholder="选择目标分类" filterable>
          <el-option v-for="item in appState.categories" :key="item.id" :label="label(item.id)" :value="item.id" />
        </el-select>
        <el-button type="primary" :disabled="!destination" :loading="busy.action" @click="submit">确认重新归类</el-button>
      </div>
    </div>
    <ul v-loading="page.loading" class="rule-list">
      <li v-for="row in page.records" :key="row.id">
        <div class="row-actions article-row">
          <el-checkbox :model-value="selected.has(row.id)" :aria-label="`选择${row.title}`" @change="(checked) => toggle(row, checked)" />
          <div>
            <h3 class="serif-heading"><RouterLink :to="{ name: 'article', params: { id: row.id } }">{{ row.title }}</RouterLink></h3>
            <p class="meta">{{ label(row.categoryId) || row.categoryName }} · v{{ row.version }}</p>
          </div>
        </div>
      </li>
    </ul>
    <el-empty v-if="!page.loading && !page.total" description="暂无符合条件的已发布词条" :image-size="77" />
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { fetchPublicPage } from '@/api/article';
import { categorizeArticles } from '@/api/maintenance';
import { usePagedList } from '@/composables/usePagedList';
import { appState } from '@/stores/appState';
import { categoryLabel } from '@/utils/categories';
import { confirmAction, runGuarded } from '@/utils/validation';
import WikiPager from './WikiPager.vue';

const props = defineProps({ selectedCategory: { type: Number, default: null } });
const keyword = ref('');
const submitted = ref('');
const destination = ref(null);
const selected = reactive(new Map());
const busy = reactive({ action: false });
const label = (id) => categoryLabel(appState.categories, id);
const { page, load, turn, reset } = usePagedList((params) => fetchPublicPage({
  ...params, q: submitted.value, categoryId: props.selectedCategory
}));
watch([() => props.selectedCategory, submitted], () => {
  selected.clear();
  reset();
  load();
}, { immediate: true });

function search() {
  if (submitted.value === keyword.value.trim()) return load();
  submitted.value = keyword.value.trim();
}
function resetSearch() { keyword.value = ''; search(); }
function toggle(row, checked) {
  if (checked) {
    if (selected.size === 100) return ElMessage.warning('每次最多选择 100 篇');
    selected.set(row.id, row.title);
  } else selected.delete(row.id);
}
function submit() {
  const ids = [...selected.keys()];
  const category = destination.value;
  const selectedTitles = [...selected.values()];
  const names = selectedTitles.slice(0, 4).join('、');
  return runGuarded(busy, 'action', async () => {
    if (!(await confirmAction(`将 ${names}${ids.length > 4 ? ' 等' : ''} 共 ${ids.length} 篇词条归入「${label(category)}」？`))) return;
    await categorizeArticles(ids, category);
    selected.clear();
    ElMessage.success('已重新归类');
    await load();
  }, { onStale: load });
}
defineExpose({ refresh: load });
</script>

<style scoped>
.reclassify { min-width: 0; }
.search-form { display: flex; gap: 8px; margin-bottom: 14px; }
.group-preview { padding: 12px; background: var(--paper-shade); border-radius: 6px; margin: 12px 0; }
.group-preview .row-actions { margin-top: 7px; }
.group-preview .el-select { width: min(100%, 295px); }
.article-row { gap: 12px; }
.article-row h3 { overflow-wrap: anywhere; }
</style>
