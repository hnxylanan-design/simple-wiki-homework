<template>
  <ul class="rule-list history-list">
    <li v-for="item in items" :key="item.username">
      <div>
        <strong>{{ item.displayName }}</strong>
        <p class="meta">{{ item.username }} · {{ roleLabels[item.role] || item.role }} · {{ loginTime(item.lastLoginAt) }}</p>
      </div>
      <div class="row-actions">
        <el-button link type="primary" :aria-label="`${actionLabel} ${item.username}`" @click="$emit('select', item)">{{ actionLabel }}</el-button>
        <el-button link type="danger" :aria-label="`删除 ${item.username} 的本机记录`" @click="$emit('remove', item.username)">删除记录</el-button>
      </div>
    </li>
  </ul>
</template>

<script setup>
import { roleLabels } from '@/utils/format';

defineProps({ items: { type: Array, required: true }, actionLabel: { type: String, required: true } });
defineEmits(['select', 'remove']);
const loginTime = (value) => new Date(value).toLocaleString('zh-CN', { hour12: false });
</script>

<style scoped>
.history-list { width: 100%; max-height: 240px; overflow: auto; }
.history-list li > div { min-width: 0; }
.history-list li { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 5px 12px; overflow-wrap: anywhere; }
</style>
