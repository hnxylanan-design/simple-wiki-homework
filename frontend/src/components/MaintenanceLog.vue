<template>
  <section>
    <header class="section-head">
      <h2 class="serif-heading">维护记录</h2>
      <RouterLink v-if="compact" :to="{ name: 'admin-logs' }">查看全部 →</RouterLink>
    </header>
    <ul v-loading="page.loading" class="rule-list operation-list">
      <li v-for="row in page.records" :key="row.id">
        <div class="title-line"><strong>{{ labels[row.operation] || row.operation }}</strong><span class="meta">{{ row.actor }} · {{ dateText(row.createdAt) }}</span></div>
        <p>{{ row.detail }}</p>
      </li>
    </ul>
    <p v-if="!page.loading && !page.total" class="meta">暂无维护记录</p>
    <WikiPager v-if="!compact && page.total" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { onMounted } from 'vue';
import { fetchMaintenanceHistory } from '@/api/maintenance';
import { usePagedList } from '@/composables/usePagedList';
import { dateText } from '@/utils/format';
import WikiPager from './WikiPager.vue';

const props = defineProps({ compact: Boolean });
const labels = {
  CATEGORY_CREATE: '新增分类', CATEGORY_UPDATE: '更新分类', CATEGORY_DELETE: '删除分类',
  ARTICLE_CATEGORIZE: '词条归类', ARTICLE_MERGE: '词条合并', ARTICLE_ROLLBACK: '版本回退',
  EDITOR_REVOKE: '撤销编辑资格'
};
const { page, load, turn } = usePagedList((params) => fetchMaintenanceHistory({ ...params, size: props.compact ? 5 : params.size }));
onMounted(load);
defineExpose({ refresh: load });
</script>

<style scoped>
li p { margin-top: 6px; overflow-wrap: anywhere; }
</style>
