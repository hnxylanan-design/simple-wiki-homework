<template>
  <section v-if="!appState.authReady || !appState.isReviewer" class="view">
    <header class="section-head"><h1>审核管理</h1></header>
    <el-skeleton v-if="!appState.authReady" :rows="5" animated aria-label="正在加载登录状态" />
    <RolePrompt v-else label="审核员" @login="openLogin" />
  </section>
  <section v-else class="page-width review-workspace" :key="appState.sessionVersion">
    <ReviewQueue ref="queue" />
    <CategoryPanel @changed="queue?.refreshCategories()" />
  </section>
</template>

<script setup>
import { ref } from 'vue';
import CategoryPanel from '@/components/CategoryPanel.vue';
import ReviewQueue from '@/components/ReviewQueue.vue';
import RolePrompt from '@/components/RolePrompt.vue';
import { appState, openLogin } from '@/stores/appState';

const queue = ref(null);
</script>

<style scoped>
.review-workspace { display: grid; grid-template-columns: minmax(0, 2.55fr) minmax(235px, 1fr); gap: clamp(19px, 3vw, 32px); }
@media (max-width: 770px) {
  .review-workspace { grid-template-columns: minmax(0, 1fr); gap: 32px; }
}
</style>
