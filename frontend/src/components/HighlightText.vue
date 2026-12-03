<template>
  <template v-for="(part, index) in parts" :key="index"><mark v-if="part.matched">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({ text: String, query: String });
const parts = computed(() => {
  const text = props.text || '';
  const query = props.query?.trim();
  if (!query) return [{ text, matched: false }];

  const literal = query.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  return text.split(new RegExp(`(${literal})`, 'iu')).map((part, index) => ({
    text: part, matched: index % 2 === 1
  }));
});
</script>

<style scoped>
mark { background: #e3ead7; color: var(--ink); border-radius: 2px; }
</style>
