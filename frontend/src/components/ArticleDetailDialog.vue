<template>
  <el-dialog v-model="appState.detail.visible" title="词条预览" width="min(720px, 94vw)" @closed="clearClosedDetail">
    <article v-if="row" class="preview">
      <h2 class="serif-heading">{{ row.title }}</h2>
      <div class="title-line meta">
        <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
        <span v-if="status" class="chip" :class="status.className">{{ status.label }}</span>
      </div>
      <div v-if="row.status" class="detail-meta meta">
        <span>投稿人 {{ row.authorName || row.authorUsername || '—' }}</span>
        <span>提交于 {{ dateText(row.createdAt) }}</span>
        <span>审核员 {{ row.reviewerName || row.reviewerUsername || '—' }}</span>
        <span>审核于 {{ dateText(row.reviewedAt) }}</span>
      </div>
      <p v-if="row.aliases" class="meta">常用别名：{{ row.aliases }}</p>
      <dl v-if="Object.keys(row.basicInfo || {}).length"><div v-for="(value, key) in row.basicInfo" :key="key"><strong>{{ key }}</strong> {{ value }}</div></dl>
      <el-alert v-if="row.rejectReason" class="reject-note" type="error" title="驳回意见" :description="row.rejectReason" :closable="false" show-icon />
      <p v-if="hasSeparateSummary(row)" class="overview-text">{{ row.summary }}</p>
      <ArticleText :sections="sections" id-prefix="preview-" />
      <ArticleSource :url="row.sourceUrl" />
    </article>
    <template v-if="actions?.approve && actions?.reject && !row?.offline && row?.status === 'PENDING'" #footer>
      <el-button type="danger" plain :disabled="appState.busy.action" @click="actions.reject(row)">驳回</el-button>
      <el-button type="primary" :loading="appState.busy.action" @click="actions.approve(row)">通过并发布</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue';
import ArticleText from '@/components/ArticleText.vue';
import ArticleSource from '@/components/ArticleSource.vue';
import { appState, closeRecordDetail } from '@/stores/appState';
import { articleSections, hasSeparateSummary } from '@/utils/articleBody';
import { ARTICLE_STATUSES, dateText } from '@/utils/format';

const row = computed(() => appState.detail.row);
const actions = computed(() => appState.isReviewer ? appState.detail.actions : null);
const status = computed(() => ARTICLE_STATUSES[row.value?.offline ? 'OFFLINE' : row.value?.status]);
const sections = computed(() => articleSections(row.value?.body));

function clearClosedDetail() {
  if (!appState.detail.visible) closeRecordDetail();
}
</script>

<style scoped>
.preview { line-height: 1.8; overflow-wrap: anywhere; }
.title-line { margin-block: 8px 14px; }
.detail-meta { display: flex; flex-wrap: wrap; gap: 4px 16px; margin-bottom: 14px; }
.overview-text { white-space: pre-wrap; padding-top: 14px; border-top: 1px solid var(--rule); }
.reject-note { margin-bottom: 14px; white-space: pre-wrap; }
</style>
