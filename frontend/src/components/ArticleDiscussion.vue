<template>
  <section class="discussion" aria-labelledby="discussion">
    <h2 id="discussion" tabindex="-1" class="serif-heading">讨论区<span v-if="page.total">（{{ page.total }}）</span></h2>
    <form v-if="appState.user.authenticated" class="discussion-form" @submit.prevent="publish">
      <el-input v-model="content" maxlength="500" aria-label="评论内容" placeholder="写下你的补充或讨论…" />
      <el-button type="primary" native-type="submit" :disabled="!content.trim()" :loading="busy.action">发表评论</el-button>
    </form>
    <el-button v-else link type="primary" @click="openLogin">登录后发表评论</el-button>
    <ul v-loading="page.loading" class="rule-list">
      <li v-for="comment in page.records" :key="comment.id">
        <div class="comment-head">
          <span><strong>{{ comment.displayName }}</strong> <span class="meta">{{ dateText(comment.createdAt) }}</span></span>
          <div class="row-actions">
            <el-button link type="primary" :aria-pressed="comment.liked" :disabled="busy.action" @click="like(comment)">
              {{ comment.liked ? '已点赞' : '点赞' }} {{ comment.likes }}
            </el-button>
            <el-button v-if="comment.owned" link type="danger" :disabled="busy.action" @click="remove(comment)">删除</el-button>
          </div>
        </div>
        <p>{{ comment.content }}</p>
      </li>
    </ul>
    <p v-if="!page.loading && !page.total" class="meta">暂无评论</p>
    <WikiPager v-if="page.total > 10" :page="page" @turn="turn(...$event)" />
  </section>
</template>

<script setup>
import { reactive, ref, watch } from 'vue';
import { addComment, deleteComment, fetchComments, likeComment } from '@/api/activity';
import { usePagedList } from '@/composables/usePagedList';
import { appState, openLogin } from '@/stores/appState';
import { dateText } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';
import WikiPager from './WikiPager.vue';

const props = defineProps({ id: { type: Number, required: true } });
const content = ref('');
const busy = reactive({ action: false });
const { page, load, turn, reset } = usePagedList((params) => fetchComments(props.id, params));

watch([() => props.id, () => appState.sessionVersion], () => {
  content.value = '';
  reset();
  load();
}, { immediate: true });

function publish() {
  if (!content.value.trim()) return;
  return runGuarded(busy, 'action', async () => {
    await addComment(props.id, content.value);
    content.value = '';
    page.current = 1;
    await load();
  });
}
function like(comment) {
  if (!appState.user.authenticated) return openLogin();
  return runGuarded(busy, 'action', async () => {
    await likeComment(comment.id, !comment.liked);
    await load();
  }, { onStale: load });
}
async function remove(comment) {
  if (!(await confirmAction('删除这条评论？'))) return;
  return runGuarded(busy, 'action', async () => {
    await deleteComment(comment.id);
    await load();
  }, { onStale: load });
}
</script>

<style scoped>
.discussion { clear: both; padding-top: 16px; border-top: 1px solid var(--rule); margin-top: 22px; }
.discussion h2 { margin: 0 0 10px; scroll-margin-top: 25px; }
.discussion-form, .comment-head { display: flex; align-items: baseline; gap: 8px; }
.comment-head { justify-content: space-between; flex-wrap: wrap; }
li p { white-space: pre-wrap; overflow-wrap: anywhere; font-size: .9em; }
</style>
