<template>
  <section class="page-width admin-workspace">
    <el-skeleton v-if="!appState.authReady" :rows="5" animated />
    <RolePrompt v-else-if="!appState.isAdmin" label="管理员" @login="openLogin" />
    <div v-else-if="route.name === 'admin-merge'" class="admin-grid admin-merge">
      <MaintenanceActions @changed="log?.refresh()" />
      <MaintenanceLog ref="log" compact />
    </div>
    <MaintenanceLog v-else-if="route.name === 'admin-logs'" />
    <div v-else class="admin-grid">
      <CategoryPanel @select="category = $event" @changed="refreshCategories" />
      <AdminCategorize ref="categorize" :selected-category="category" />
    </div>
  </section>
</template>

<script setup>
import { ref } from 'vue';
import { useRoute } from 'vue-router';
import RolePrompt from '@/components/RolePrompt.vue';
import CategoryPanel from '@/components/CategoryPanel.vue';
import AdminCategorize from '@/components/AdminCategorize.vue';
import MaintenanceActions from '@/components/MaintenanceActions.vue';
import MaintenanceLog from '@/components/MaintenanceLog.vue';
import { appState, openLogin } from '@/stores/appState';

const category = ref(null);
const log = ref(null);
const categorize = ref(null);
const route = useRoute();

function refreshCategories() {
  if (category.value && !appState.categories.some(({ id }) => category.value === id)) category.value = null;
  else categorize.value?.refresh();
}
</script>

<style scoped>
.admin-grid { display: grid; grid-template-columns: minmax(250px, .95fr) minmax(0, 1.7fr); gap: clamp(18px, 3vw, 30px); align-items: start; }
.admin-merge { grid-template-columns: minmax(0, 1.8fr) minmax(215px, 1fr); }
@media (max-width: 770px) { .admin-grid { grid-template-columns: minmax(0, 1fr); } }
</style>
