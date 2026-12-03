<template>
  <el-popover trigger="hover" :show-after="250" :width="260" popper-class="article-link-preview" @before-enter="preview">
    <template #reference>
      <RouterLink :to="{ name: 'article', params: { id } }" @focus="preview">{{ text }}</RouterLink>
    </template>
    <p v-if="row"><strong>{{ row.title }}</strong><br />{{ row.summary }}</p>
    <p v-else>{{ error ? '该词条目前不可用' : '正在加载摘要…' }}</p>
    <RouterLink :to="{ name: 'article', params: { id } }">查看词条 →</RouterLink>
  </el-popover>
</template>

<script setup>
import { ref, watch } from 'vue';
import { fetchPublicDetail } from '@/api/article';
const props = defineProps({ id: { type: String, required: true }, text: { type: String, required: true } });
const row = ref(null);
const error = ref(false);
let loading = null;
watch(() => props.id, () => { row.value = null; error.value = false; loading = null; });
async function preview() {
  if (row.value || loading) return;
  const id = props.id;
  const request = fetchPublicDetail(id);
  loading = request;
  try {
    const result = await request;
    if (loading === request) row.value = result;
  } catch {
    if (loading === request) error.value = true;
  } finally {
    if (loading === request) loading = null;
  }
}
</script>
