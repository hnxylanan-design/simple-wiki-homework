<template>
  <el-select v-model="selection" value-key="id" :aria-label="label" filterable remote clearable :remote-method="search"
    :loading="loading" placeholder="按已发布词条标题或摘要搜索" style="width: 100%">
    <el-option v-if="selection && !results.some((row) => row.id === selection.id)" :label="selection.title" :value="selection" />
    <el-option v-for="article in results" :key="article.id" :label="article.title" :value="article">
      <span>{{ article.title }}</span><span v-if="article.categoryName" class="meta option-category">{{ article.categoryName }}</span>
    </el-option>
  </el-select>
</template>

<script setup>
import { ref } from 'vue';
import { fetchPublicPage } from '@/api/article';

defineProps({ label: { type: String, required: true } });
const selection = defineModel({ type: Object, default: null });
const results = ref([]);
const loading = ref(false);
let serial = 0;
async function search(keyword) {
  const number = ++serial;
  const q = keyword.trim().slice(0, 100);
  if (!q) {
    results.value = [];
    loading.value = false;
    return;
  }
  loading.value = true;
  try {
    const result = await fetchPublicPage({ q, size: 15 });
    if (number === serial) results.value = result.records;
  } catch {
    if (number === serial) results.value = [];
  } finally {
    if (number === serial) loading.value = false;
  }
}
</script>

<style scoped>
.option-category { margin-left: 9px; }
</style>
