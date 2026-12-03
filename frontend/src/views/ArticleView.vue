<template>
  <div v-loading="loading" class="page-width article-page">
    <aside class="contents" aria-label="词条目录">
      <template v-if="row">
        <h2>目录</h2>
        <button class="contents-link" :class="{ active: activeSection === 'overview' }" @click="jump('overview')">词条概述</button>
        <button v-for="section in sections" :key="section.id" class="contents-link" :class="{ active: section.id === activeSection }" @click="jump(section.id)">
          {{ section.title }}
        </button>
        <button class="contents-link" :class="{ active: activeSection === 'discussion' }" @click="jump('discussion')">讨论区</button>
      </template>
      <RouterLink class="back-link" :to="backLink"><el-icon><ArrowLeft /></el-icon> 返回词条列表</RouterLink>
    </aside>

    <el-empty v-if="error" :description="error" />
    <article v-else-if="row" class="reading-column">
      <nav class="breadcrumb meta" aria-label="当前位置">
        <RouterLink :to="backLink">首页</RouterLink>
        <template v-for="category in breadcrumbs" :key="category.id">
          <span aria-hidden="true">/</span>
          <RouterLink :to="{ name: 'browse', query: { category: category.id } }">{{ category.name }}</RouterLink>
        </template>
        <span aria-hidden="true">/</span><span aria-current="page">{{ row.title }}</span>
      </nav>
      <header class="article-head">
        <div class="article-title">
          <h1 id="overview" tabindex="-1">{{ row.title }}</h1>
          <div class="article-actions row-actions">
            <ArticleActions :id="row.id" :title="row.title" />
            <RouterLink v-if="appState.isEditor" class="el-button" :to="{ name: 'edit', query: { revise: row.id } }">发起修订</RouterLink>
            <el-button @click="historyVisible = true">历史版本 v{{ row.version }}</el-button>
          </div>
        </div>
        <div class="title-line meta">
          <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
          <span v-if="row.aliases">常用别名：{{ row.aliases }}</span>
          <span v-if="row.authorName">作者 {{ row.authorName }}</span>
          <span v-if="row.reviewedAt">发布于 {{ dayText(row.reviewedAt) }}</span>
          <el-button v-if="appState.isReviewer" type="danger" link :disabled="appState.busy.action" @click="offline">
            下架词条
          </el-button>
        </div>
      </header>
      <details v-if="sections.length" class="mobile-toc" open>
        <summary>目录</summary>
        <button class="filter-button" :aria-pressed="activeSection === 'overview'" @click="jump('overview')">词条概述</button>
        <button v-for="section in sections" :key="section.id" class="filter-button" :aria-pressed="section.id === activeSection"
          @click="jump(section.id)">{{ section.title }}</button>
        <button class="filter-button" :aria-pressed="activeSection === 'discussion'" @click="jump('discussion')">讨论区</button>
      </details>
      <aside v-if="Object.keys(row.basicInfo || {}).length" class="info-card" aria-label="基础信息">
        <h2 class="serif-heading">基础信息</h2>
        <dl><div v-for="(text, key) in row.basicInfo" :key="key"><dt>{{ key }}</dt><dd>{{ text }}</dd></div></dl>
      </aside>
      <p v-if="hasSeparateSummary(row)" class="overview-text">{{ row.summary }}</p>
      <ArticleText :sections="sections" />
      <ArticleSource :url="row.sourceUrl" />
      <ArticleDiscussion :id="row.id" />
      <VersionHistory v-model="historyVisible" :id="row.id" :compare-from="historyFrom" :compare-to="historyTo" />
    </article>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ArrowLeft } from '@element-plus/icons-vue';
import { fetchPublicDetail } from '@/api/article';
import ArticleActions from '@/components/ArticleActions.vue';
import ArticleDiscussion from '@/components/ArticleDiscussion.vue';
import VersionHistory from '@/components/VersionHistory.vue';
import ArticleText from '@/components/ArticleText.vue';
import ArticleSource from '@/components/ArticleSource.vue';
import { appState, takeArticleOffline } from '@/stores/appState';
import { articleSections, hasSeparateSummary } from '@/utils/articleBody';
import { categoryTrail } from '@/utils/categories';
import { dayText } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const row = ref(null);
const historyVisible = ref(false);
const loading = ref(false);
const error = ref('');
const activeSection = ref('overview');
const breadcrumbs = computed(() => categoryTrail(appState.categories, row.value?.categoryId));
const sections = computed(() => articleSections(row.value?.body));
const backLink = computed(() => {
  const { q, category, page, size } = route.query;
  return { name: 'browse', query: { q, category, page, size } };
});
function queryVersion(value) {
  const number = typeof value === 'string' && /^\d+$/.test(value) ? Number(value) : 0;
  return Number.isSafeInteger(number) && number > 0 ? number : undefined;
}
const historyFrom = computed(() => route.query.history === '1' ? queryVersion(route.query.from) : undefined);
const historyTo = computed(() => route.query.history === '1' ? queryVersion(route.query.to) : undefined);
let frame = 0;

watch(() => route.params.id, async (id, _, onCleanup) => {
  if (!id) return;
  let current = true;
  onCleanup(() => { current = false; });
  row.value = null;
  historyVisible.value = route.query.history === '1';
  error.value = '';
  activeSection.value = 'overview';
  loading.value = true;
  try {
    const result = await fetchPublicDetail(id);
    if (!current) return;
    if (String(result.id) !== String(id)) {
      await router.replace({ name: 'article', params: { id: result.id }, query: route.query });
      return;
    }
    row.value = result;
  } catch (err) {
    if (current) error.value = err.response?.status === 404
      ? '该词条尚未发布、已下架或不存在'
      : '正文加载失败，请稍后重试';
  } finally {
    if (current) loading.value = false;
  }
}, { immediate: true });

function jump(id) {
  const heading = document.getElementById(id);
  if (!heading) return;
  activeSection.value = id;
  heading.scrollIntoView({ block: 'start' });
  heading.focus({ preventScroll: true });
}

function updateActiveSection() {
  if (frame) return;
  frame = requestAnimationFrame(() => {
    frame = 0;
    if (!row.value) return;
    const atBottom = window.scrollY > 0
      && window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 2;
    const landmarks = [...sections.value, { id: 'discussion' }];
    const visible = landmarks.findLast(({ id }) => document.getElementById(id)?.getBoundingClientRect().top <= 48);
    activeSection.value = (atBottom ? 'discussion' : visible?.id) || 'overview';
  });
}

function offline() {
  const target = row.value;
  return takeArticleOffline(target, () => {
    if (row.value?.id === target.id) return router.push({ name: 'browse' });
  });
}

watch([() => route.query.history, historyFrom, historyTo], ([value]) => {
  historyVisible.value = value === '1';
});
watch(row, updateActiveSection, { flush: 'post' });
onMounted(() => {
  window.addEventListener('scroll', updateActiveSection, { passive: true });
  window.addEventListener('resize', updateActiveSection);
});
onUnmounted(() => {
  window.removeEventListener('scroll', updateActiveSection);
  window.removeEventListener('resize', updateActiveSection);
  cancelAnimationFrame(frame);
});
</script>

<style scoped>
.article-page { display: grid; grid-template-columns: minmax(135px, 1fr) minmax(0, 850px); align-items: start; gap: clamp(20px, 5vw, 76px); min-height: 220px; }
.contents { position: sticky; top: 25px; display: grid; align-content: start; min-width: 0; }
.contents h2 { margin-bottom: 15px; color: var(--muted); font-size: 15px; font-weight: 550; }
.contents-link { background: none; text-align: left; border: 0; border-left: 2px solid var(--rule); color: var(--ink); padding: 7px 11px; cursor: pointer; overflow-wrap: anywhere; }
.contents-link:hover, .contents-link.active { color: var(--accent-dark); border-left-color: var(--accent); }
.contents-link.active { font-weight: 650; }
.back-link { margin-top: 22px; display: inline-flex; gap: 4px; align-items: center; }
.reading-column { min-width: 0; font-size: clamp(16px, 1.7vw, 18px); line-height: 1.85; }
.breadcrumb { display: flex; flex-wrap: wrap; gap: 7px; margin-bottom: 12px; }
.article-head { border-bottom: 1px solid var(--rule); padding-bottom: 20px; margin-bottom: 20px; }
.article-head h1 { margin-bottom: 12px; font-size: clamp(33px, 5vw, 51px); overflow-wrap: anywhere; scroll-margin-top: 25px; }
.overview-text { white-space: pre-wrap; overflow-wrap: anywhere; }
.article-title { display: flex; align-items: start; justify-content: space-between; flex-wrap: wrap; gap: 8px 12px; }
.article-actions { margin: 7px 0 10px; }
.mobile-toc { display: none; }
.info-card { float: right; width: min(36%, 235px); background: var(--paper-shade); border: 1px solid var(--rule); border-radius: 6px; padding: 13px; margin: 0 0 14px 24px; font-size: .86em; }
.info-card h2 { margin: 0 0 8px; font-size: 1.15em; }
.info-card dl { margin: 0; }
.info-card dl div { display: grid; grid-template-columns: 42% 1fr; gap: 7px; padding: 4px 0; border-top: 1px solid var(--rule); overflow-wrap: anywhere; }
.info-card dd { margin: 0; }
@media (max-width: 680px) {
  .article-page { grid-template-columns: minmax(0, 1fr); }
  .contents { display: none; }
  .article-head { margin-bottom: 12px; padding-bottom: 12px; }
  .mobile-toc { display: block; border: 1px solid var(--rule); border-radius: 5px; padding: 5px 9px; margin-bottom: 12px; }
  .mobile-toc summary { cursor: pointer; }
  .info-card { float: none; width: 100%; margin: 0 0 17px; }
  .article-actions { width: 100%; margin-block: 0 4px; gap: 5px; }
  .article-actions .el-button { padding-inline: 8px; margin: 0; font-size: 13px; }
}
</style>
