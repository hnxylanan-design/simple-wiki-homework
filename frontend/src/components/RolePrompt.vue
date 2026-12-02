<template>
  <div class="role-prompt">
    <p class="muted">请使用{{ label }}账号登录后继续。</p>
    <el-button type="primary" @click="$emit('login')">登录账号</el-button>
  </div>
</template>

<script setup>
defineProps({ label: { type: String, required: true } });
defineEmits(['login']);
</script>

<style scoped>
.role-prompt { border-block: 1px solid var(--rule); padding: 25px 0; }
.role-prompt p { margin-bottom: 14px; }
</style>
