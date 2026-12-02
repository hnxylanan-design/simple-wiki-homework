<template>
  <section class="page-width">
    <el-skeleton v-if="!appState.authReady" :rows="4" animated />
    <RolePrompt v-else-if="!appState.user.authenticated" label="登录用户" @login="openLogin" />
    <div v-else class="personal-workspace">
      <aside>
        <h1>{{ appState.user.displayName }}</h1>
        <p><span class="chip">{{ appState.roleLabel }}</span></p>
        <nav aria-label="个人中心">
          <RouterLink v-for="item in sections" :key="item.id" :class="{ active: section === item.id }"
            :to="{ name: 'personal', query: item.id === 'favorites' ? {} : { section: item.id } }">
            {{ item.label }}<span v-if="item.id === 'notifications' && appState.unread">（{{ appState.unread }}）</span>
          </RouterLink>
        </nav>
      </aside>
      <div class="personal-content" :key="`${appState.user.username}:${section}`">
        <template v-if="section === 'favorites'">
          <PersonalQualification v-if="appState.user.role === 'USER'" compact />
          <PersonalFavorites />
        </template>
        <PersonalQualification v-else-if="section === 'qualification'" />
        <PersonalProfile v-else-if="section === 'profile'" />
        <PersonalActivity v-else :mode="section" />
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, watch } from 'vue';
import { useRoute } from 'vue-router';
import RolePrompt from '@/components/RolePrompt.vue';
import PersonalFavorites from '@/components/PersonalFavorites.vue';
import PersonalQualification from '@/components/PersonalQualification.vue';
import PersonalProfile from '@/components/PersonalProfile.vue';
import PersonalActivity from '@/components/PersonalActivity.vue';
import { appState, openLogin, refreshUnread } from '@/stores/appState';

const route = useRoute();
const sections = [
  { id: 'favorites', label: '概览与收藏' }, { id: 'notifications', label: '站内通知' },
  { id: 'history', label: '浏览历史' }, { id: 'qualification', label: '编辑者资格' },
  { id: 'reports', label: '纠错与举报' }, { id: 'profile', label: '资料与密码' }
];
const section = computed(() => sections.some(({ id }) => id === route.query.section) ? route.query.section : 'favorites');
watch(() => appState.sessionVersion, refreshUnread, { immediate: true });
</script>

<style scoped>
.personal-workspace { display: grid; grid-template-columns: minmax(150px, .7fr) minmax(0, 3fr); gap: clamp(16px, 4vw, 42px); }
aside { border-right: 1px solid var(--rule); padding: 0 15px 10px 0; }
aside h1 { margin-bottom: 6px; font-size: clamp(23px, 3vw, 29px); overflow-wrap: anywhere; }
nav { display: grid; gap: 3px; margin-top: 15px; }
nav a { border-left: 3px solid transparent; border-radius: 3px; padding: 7px 9px; }
nav .active { background: var(--accent-pale); border-left-color: var(--accent); }
.personal-content { min-width: 0; }
@media (max-width: 680px) {
  .personal-workspace { grid-template-columns: minmax(0, 1fr); }
  aside { border-right: 0; border-bottom: 1px solid var(--rule); padding: 0 0 9px; }
  nav { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 9px; }
}
</style>
