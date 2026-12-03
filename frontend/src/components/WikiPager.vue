<template>
  <div class="pager">
    <el-pagination
      background
      layout="total, sizes, prev, pager, next"
      :pager-count="5"
      :current-page="page.current"
      :page-size="page.size"
      :total="page.total"
      :page-sizes="[5, 10, 20, 50]"
      @update:current-page="$emit('turn', [$event, page.size])"
      @update:page-size="$emit('turn', [1, $event])"
    />
  </div>
</template>

<script setup>
defineProps({
  page: {
    type: Object,
    required: true
  }
});

defineEmits(['turn']);
</script>

<style scoped>
.pager {
  margin-top: 18px;
  container-type: inline-size;
  padding-bottom: 4px;
}
@container (max-width: 430px) {
  .pager :deep(.el-pagination) {
    display: grid;
    grid-template-columns: auto minmax(0, max-content) auto;
    justify-content: start;
    gap: 6px 3px;
  }
  .pager :deep(.el-pagination__total) { grid-area: 1 / 1; }
  .pager :deep(.el-pagination__sizes) { grid-area: 1 / 2 / 2 / 4; }
  .pager :deep(.el-pagination__total),
  .pager :deep(.el-pagination__sizes) { margin: 0; }
  .pager :deep(.btn-prev) { grid-area: 2 / 1; }
  .pager :deep(.el-pager) { grid-area: 2 / 2; }
  .pager :deep(.btn-next) { grid-area: 2 / 3; justify-self: start; }
  .pager :deep(.el-pager li), .pager :deep(.btn-prev), .pager :deep(.btn-next) {
    min-width: 27px;
    margin-inline: 1px;
  }
}
</style>
