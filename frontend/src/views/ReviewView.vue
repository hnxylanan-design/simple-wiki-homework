<template>
  <section v-if="!appState.authReady || !appState.isReviewer" class="view">
    <header class="section-head"><h1>审核工作台</h1></header>
    <el-skeleton v-if="!appState.authReady" :rows="5" animated aria-label="正在加载登录状态" />
    <RolePrompt v-else label="审核员" @login="openLogin" />
  </section>
  <section v-else class="page-width review-workspace" :key="appState.sessionVersion">
    <ReviewQueue />
  </section>
</template>

<script setup>
import ReviewQueue from '@/components/ReviewQueue.vue';
import RolePrompt from '@/components/RolePrompt.vue';
import { appState, openLogin } from '@/stores/appState';

</script>
