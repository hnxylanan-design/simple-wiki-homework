<template>
  <p v-if="sourceLink" class="meta source">
    来源 <a :href="sourceLink" target="_blank" rel="noopener">查看原文及贡献者</a>
    <span> · 中文维基百科节选，按 </span>
    <a href="https://creativecommons.org/licenses/by-sa/4.0/deed.zh-hans" target="_blank" rel="noopener">CC BY-SA 4.0</a> 共享
  </p>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({ url: { type: String, default: null } });
const sourceLink = computed(() => {
  try {
    const url = new URL(props.url);
    return ['https:', 'http:'].includes(url.protocol) ? url.href : '';
  } catch {
    return '';
  }
});
</script>

<style scoped>
.source { margin-top: 24px; padding-top: 12px; border-top: 1px solid var(--rule); }
</style>
