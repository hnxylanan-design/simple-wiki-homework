<template>
  <div v-loading="loading" class="page-width article-page">
    <aside class="contents" aria-label="词条目录">
      <template v-if="row">
        <h2>目录</h2>
        <button class="contents-link" :class="{ active: activeSection === 'overview' }" @click="jump('overview')">词条概述</button>
        <button v-for="section in sections" :key="section.id" class="contents-link" :class="{ active: section.id === activeSection }" @click="jump(section.id)">
          {{ section.title }}
        </button>
      </template>
      <RouterLink class="back-link" :to="backLink"><el-icon><ArrowLeft /></el-icon> 返回词条列表</RouterLink>
    </aside>

    <el-empty v-if="error" :description="error" />
    <article v-else-if="row" class="reading-column">
      <nav class="breadcrumb meta" aria-label="当前位置">
        <RouterLink :to="backLink">首页</RouterLink>
        <template v-if="row.categoryName">
          <span aria-hidden="true">/</span>
          <RouterLink :to="{ name: 'browse', query: { category: row.categoryId } }">{{ row.categoryName }}</RouterLink>
        </template>
      </nav>
      <header class="article-head">
        <h1 id="overview" tabindex="-1">{{ row.title }}</h1>
        <div class="title-line meta">
          <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
          <span v-if="row.authorName">作者 {{ row.authorName }}</span>
          <span v-if="row.reviewedAt">发布于 {{ dayText(row.reviewedAt) }}</span>
          <el-button v-if="appState.isReviewer" type="danger" link :disabled="appState.busy.action" @click="offline">
            下架词条
          </el-button>
        </div>
      </header>
      <p v-if="hasSeparateSummary(row)" class="overview-text">{{ row.summary }}</p>
      <ArticleText :sections="sections" />
      <ArticleSource :url="row.sourceUrl" />
    </article>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ArrowLeft } from '@element-plus/icons-vue';
import { fetchPublicDetail } from '@/api/article';
import ArticleText from '@/components/ArticleText.vue';
import ArticleSource from '@/components/ArticleSource.vue';
import { appState, takeArticleOffline } from '@/stores/appState';
import { articleSections, hasSeparateSummary } from '@/utils/articleBody';
import { dayText } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const row = ref(null);
const loading = ref(false);
const error = ref('');
const activeSection = ref('overview');
const sections = computed(() => articleSections(row.value?.body));
const backLink = computed(() => ({ name: 'browse', query: route.query }));
let frame = 0;

watch(() => route.params.id, async (id, _, onCleanup) => {
  if (!id) return;
  let current = true;
  onCleanup(() => { current = false; });
  row.value = null;
  error.value = '';
  activeSection.value = 'overview';
  loading.value = true;
  try {
    const result = await fetchPublicDetail(id);
    if (current) row.value = result;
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
    const visible = sections.value.findLast(({ id }) => document.getElementById(id)?.getBoundingClientRect().top <= 48);
    activeSection.value = (atBottom ? sections.value.at(-1)?.id : visible?.id) || 'overview';
  });
}

function offline() {
  const target = row.value;
  return takeArticleOffline(target, () => {
    if (row.value?.id === target.id) return router.push({ name: 'browse' });
  });
}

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
.article-page { display: grid; grid-template-columns: minmax(135px, 1fr) minmax(0, 744px); align-items: start; gap: clamp(20px, 5vw, 76px); min-height: 220px; }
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
@media (max-width: 680px) {
  .article-page { grid-template-columns: minmax(0, 1fr); }
  .contents { position: static; display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
  .contents h2, .back-link { margin: 0; }
  .contents-link { padding: 5px 7px; }
  .back-link { margin-left: auto; }
}
</style>
