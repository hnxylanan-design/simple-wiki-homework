<template>
  <AppHeader />
  <main id="main-content" class="page-main">
    <router-view />
  </main>
  <LoginDialog />
  <ArticleDetailDialog />
</template>

<script setup>
import { onMounted } from 'vue';
import AppHeader from '@/components/AppHeader.vue';
import ArticleDetailDialog from '@/components/ArticleDetailDialog.vue';
import LoginDialog from '@/components/LoginDialog.vue';
import { initApp } from '@/stores/appState';

onMounted(initApp);
</script>
