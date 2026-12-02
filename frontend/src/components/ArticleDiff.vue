<template>
  <div class="article-diff">
    <section v-for="field in fields" :key="field.label">
      <h3 class="serif-heading">{{ field.label }}</h3>
      <div v-for="(line, index) in field.lines" :key="index" :class="line.kind">
        <span v-if="line.kind" aria-hidden="true">{{ line.kind === 'added' ? '+ ' : '− ' }}</span>{{ line.text }}
      </div>
    </section>
    <p v-if="!fields.length" class="meta">所选版本的内容相同。</p>
  </div>
</template>

<script setup>
import { computed } from 'vue';
import { categoryLabel } from '@/utils/categories';
import { appState } from '@/stores/appState';

const props = defineProps({ before: { type: Object, required: true }, after: { type: Object, required: true } });
const category = (id) => categoryLabel(appState.categories, id) || id;
const info = (value) => Object.entries(value || {}).map(([key, text]) => `${key}：${text}`).join('\n');
const fields = computed(() => [
  ['标题', 'title'], ['常用别名', 'aliases'], ['分类', 'categoryId', category], ['摘要', 'summary'],
  ['基础信息', 'basicInfo', info], ['正文', 'body']
].flatMap(([label, key, format = (v) => v]) => {
  const before = String(format(props.before[key]) ?? '');
  const after = String(format(props.after[key]) ?? '');
  return before === after ? [] : [{ label, lines: compare(before, after) }];
}));

function compare(before, after) {
  const oldLines = before ? before.split('\n') : [];
  const newLines = after ? after.split('\n') : [];
  if ((oldLines.length + 1) * (newLines.length + 1) > 250000) {
    return [...oldLines.map((text) => ({ kind: 'removed', text })), ...newLines.map((text) => ({ kind: 'added', text }))];
  }
  const size = newLines.length + 1;
  const lengths = new Uint16Array((oldLines.length + 1) * size);
  for (let i = oldLines.length - 1; i >= 0; i -= 1) {
    for (let j = newLines.length - 1; j >= 0; j -= 1) {
      lengths[i * size + j] = oldLines[i] === newLines[j]
        ? 1 + lengths[(i + 1) * size + j + 1]
        : Math.max(lengths[(i + 1) * size + j], lengths[i * size + j + 1]);
    }
  }
  const lines = [];
  let i = 0;
  let j = 0;
  while (i < oldLines.length || j < newLines.length) {
    if (i < oldLines.length && j < newLines.length && oldLines[i] === newLines[j]) {
      lines.push({ text: oldLines[i++] });
      j += 1;
    } else if (i < oldLines.length && (j === newLines.length || lengths[(i + 1) * size + j] >= lengths[i * size + j + 1])) {
      lines.push({ kind: 'removed', text: oldLines[i++] });
    } else {
      lines.push({ kind: 'added', text: newLines[j++] });
    }
  }
  return lines;
}
</script>

<style scoped>
.article-diff section { margin-block: 14px; }
.article-diff h3 { margin-bottom: 5px; }
.article-diff section div { padding: 3px 8px; min-height: 1.4em; white-space: pre-wrap; overflow-wrap: anywhere; }
.removed { background: #f7eae8; color: #873b36; }
.added { background: #e9f0ed; color: #33534a; }
</style>
