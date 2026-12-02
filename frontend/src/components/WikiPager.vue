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
  overflow-x: auto;
  padding-bottom: 4px;
}
</style>
