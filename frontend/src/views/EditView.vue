<template>
  <section class="view writing-view">
    <header class="section-head writing-head">
      <h1>{{ revision ? '修改并重提词条' : '新建词条投稿' }}</h1>
      <div v-if="appState.isEditor" class="row-actions">
        <el-button :disabled="appState.busy.submit || uploading" @click="startBlank">新建空白</el-button>
        <el-button plain type="primary" :disabled="!hasContent || appState.busy.submit || uploading" @click="save">保存草稿</el-button>
        <el-button type="primary" :loading="appState.busy.submit" :disabled="uploading" @click="handleSubmit">提交审核</el-button>
      </div>
    </header>

    <el-skeleton v-if="!appState.authReady" :rows="5" animated aria-label="正在加载登录状态" />
    <RolePrompt v-else-if="!appState.isEditor" label="编辑者" @login="openLogin" />
    <el-form v-else ref="articleForm" :model="draft" :rules="articleRules" label-position="top" :disabled="appState.busy.submit" @submit.prevent="handleSubmit">
      <div v-if="revision" class="revision-note">
        <el-alert type="error" title="原驳回意见" :description="revision.rejectNote" :closable="false" show-icon />
        <p class="meta">审核员 {{ revision.reviewerName || '—' }} · 审核于 {{ dateText(revision.reviewedAt) }}</p>
      </div>
      <el-form-item label="词条标题" prop="title">
        <el-input v-model="draft.title" class="title-input" maxlength="180" show-word-limit size="large" placeholder="输入词条标题" />
      </el-form-item>
      <el-form-item label="所属分类" prop="categoryId">
        <el-select v-model="draft.categoryId" class="category-select" placeholder="选择分类" size="large">
          <el-option v-for="category in appState.categories" :key="category.id" :label="category.name" :value="category.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="词条摘要" prop="summary">
        <el-input v-model="draft.summary" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="概括词条的主要内容" />
      </el-form-item>
      <el-form-item label="正文内容" prop="body">
        <div class="body-editor">
          <div class="editor-tools" aria-label="正文排版">
            <el-button text @mousedown.prevent @click="formatLine('## ')">小标题</el-button>
            <el-button text @mousedown.prevent @click="formatBold">加粗</el-button>
            <el-button text @mousedown.prevent @click="formatLine('> ')">引用</el-button>
            <el-button text @mousedown.prevent @click="formatLine('- ')">列表</el-button>
            <el-upload accept=".png,.jpg,.jpeg,.gif,.webp" :show-file-list="false" :http-request="uploadImage" :disabled="uploading">
              <el-button text :loading="uploading">上传配图</el-button>
            </el-upload>
            <el-button text type="primary" :disabled="!draft.body.trim()" @click="preview">预览</el-button>
          </div>
          <el-input v-model="draft.body" ref="bodyInput" aria-label="词条正文" type="textarea" :rows="9" maxlength="20000" show-word-limit placeholder="在这里撰写词条正文" />
        </div>
      </el-form-item>
      <section v-if="images.length" class="draft-gallery" aria-label="词条图库">
        <h2 class="serif-heading">词条图库</h2>
        <ul>
          <li v-for="(image, index) in images" :key="image.line">
            <el-image :src="image.url" :alt="image.alt" fit="cover" :preview-src-list="imageUrls" :initial-index="index" preview-teleported />
            <el-button link type="danger" :aria-label="`移除${image.alt || '配图'}`" @click="removeImage(image.line)">移除</el-button>
          </li>
        </ul>
      </section>
      <div class="editor-actions row-actions">
        <el-button :disabled="!hasContent || uploading" @click="clearContent">清空内容</el-button>
        <el-button v-if="saved" type="danger" plain :disabled="uploading" @click="removeCurrentDraft">删除当前草稿</el-button>
      </div>
      <p class="meta">{{ draftIsSaved ? '草稿已保存在当前浏览器。' : '提交后将进入审核队列。' }}</p>
    </el-form>
  </section>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, shallowRef, watch } from 'vue';
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { submitArticle, uploadArticleImage } from '@/api/article';
import RolePrompt from '@/components/RolePrompt.vue';
import { appState, openLogin, openRecordDetail } from '@/stores/appState';
import { articleImages, imageMarkdown } from '@/utils/articleBody';
import { articleFields, clearSubmittedDraft, deleteDraft, readDraft, storeDraft } from '@/utils/draftStorage';
import { dateText } from '@/utils/format';
import { confirmAction, requiredText, runGuarded } from '@/utils/validation';

const router = useRouter();
const route = useRoute();
const articleForm = ref(null);
const bodyInput = ref(null);
const draft = reactive(articleFields());
const saved = shallowRef(null);
const revision = shallowRef(null);
const uploading = ref(false);
const hasContent = computed(() => Object.values(draft).some((value) => typeof value === 'string' ? value.trim() : value != null));
const draftIsSaved = computed(() => saved.value && Object.keys(draft)
  .every((field) => saved.value[field] === draft[field]));
const hasChanges = computed(() => saved.value ? !draftIsSaved.value : hasContent.value || Boolean(revision.value));
const images = computed(() => articleImages(draft.body));
const imageUrls = computed(() => images.value.map(({ url }) => url));
let formVersion = 0;

const articleRules = {
  title: requiredText('标题', 180),
  summary: requiredText('摘要', 500),
  body: requiredText('正文', 20000),
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }]
};

function fillDraft(next, metadata = null) {
  formVersion += 1;
  saved.value = next;
  const source = metadata || next;
  revision.value = source?.sourceArticleId ? {
    sourceArticleId: source.sourceArticleId,
    rejectNote: source.rejectNote,
    reviewerName: source.reviewerName,
    reviewedAt: source.reviewedAt
  } : null;
  Object.assign(draft, articleFields(source || undefined));
  nextTick(() => articleForm.value?.clearValidate());
}

watch([() => appState.authReady, () => appState.sessionVersion, () => route.query.draft], () => {
  if (route.name !== 'edit' || !appState.authReady) return;
  const id = typeof route.query.draft === 'string' ? route.query.draft : null;
  const stored = appState.isEditor && id ? readDraft(appState.user.username, id) : null;
  const pendingRevision = appState.isEditor && !id ? appState.revisionDraft : null;
  appState.revisionDraft = null;
  fillDraft(stored, pendingRevision);
  if (appState.isEditor && id && !stored) {
    ElMessage.info('这份草稿已不存在，请新建或从草稿箱继续编辑');
    router.replace({ name: 'edit' });
  }
}, { immediate: true });

watch([() => appState.categories, () => draft.categoryId], () => {
  if (!appState.categoriesReady || draft.categoryId == null) return;
  if (!appState.categories.some(({ id }) => id === draft.categoryId)) {
    draft.categoryId = null;
    ElMessage.info('原分类已删除，请重新选择分类');
  }
}, { immediate: true });

function confirmLeave() {
  return !appState.isEditor || !hasChanges.value || confirmAction('表单有未保存的变更，确定离开吗？');
}

function beforeUnload(event) {
  if (!appState.isEditor || !hasChanges.value) return;
  event.preventDefault();
  event.returnValue = '';
}

onBeforeRouteLeave(confirmLeave);
onBeforeRouteUpdate((to, from) => to.query.draft === from.query.draft || confirmLeave());
onMounted(() => window.addEventListener('beforeunload', beforeUnload));
onUnmounted(() => {
  formVersion += 1;
  window.removeEventListener('beforeunload', beforeUnload);
});

async function save() {
  try {
    saved.value = storeDraft(appState.user.username, { ...draft, ...revision.value, id: saved.value?.id });
    ElMessage.success('草稿已保存');
    await router.replace({ name: 'edit', query: { draft: saved.value.id } });
  } catch {
    ElMessage.error('此浏览器无法保存草稿');
  }
}

async function startBlank() {
  if (!(await confirmLeave())) return;
  fillDraft(null);
  await router.replace({ name: 'edit' });
}

async function clearContent() {
  if (!(await confirmAction('清空当前表单的标题、分类、摘要和正文？'))) return;
  Object.assign(draft, articleFields());
  articleForm.value?.clearValidate();
}

async function removeCurrentDraft() {
  const target = saved.value;
  const username = appState.user.username;
  if (!target || !(await confirmAction('删除当前草稿及表单中的内容？'))) return;
  if (!appState.isEditor || username !== appState.user.username || saved.value?.id !== target.id) return;
  try {
    deleteDraft(username, target.id);
    fillDraft(null);
    await router.replace({ name: 'edit' });
    ElMessage.success('草稿已删除');
  } catch {
    ElMessage.error('此浏览器无法删除草稿');
  }
}

function handleSubmit() {
  if (uploading.value) return;
  const session = appState.sessionVersion;
  const version = formVersion;
  const username = appState.user.username;
  const submittedDraft = saved.value;
  return runGuarded(appState.busy, 'submit', async () => {
    if (version !== formVersion || session !== appState.sessionVersion) return;
    await submitArticle(articleFields(draft));
    clearSubmittedDraft(username, submittedDraft);
    ElMessage.success('已提交审核');
    if (version !== formVersion || session !== appState.sessionVersion) return;
    fillDraft(null);
    await router.push({ name: 'submissions' });
  }, { form: articleForm.value });
}

function preview() {
  openRecordDetail({
    ...articleFields(draft),
    title: draft.title.trim() || '未命名词条',
    categoryName: appState.categories.find((category) => category.id === draft.categoryId)?.name
  });
}

async function replaceText(start, end, text, selectionStart, selectionEnd = selectionStart) {
  const body = draft.body.slice(0, start) + text + draft.body.slice(end);
  if (body.length > 20000) {
    ElMessage.warning('正文最多 20000 个字符');
    return;
  }
  draft.body = body;
  await nextTick();
  bodyInput.value?.focus();
  bodyInput.value?.textarea?.setSelectionRange(selectionStart, selectionEnd);
}

function formatLine(prefix) {
  const input = bodyInput.value?.textarea;
  if (!input) return;
  const start = input.selectionStart === 0 ? 0 : draft.body.lastIndexOf('\n', input.selectionStart - 1) + 1;
  const last = Math.max(start, input.selectionEnd - Number(input.selectionEnd > input.selectionStart));
  const nextBreak = draft.body.indexOf('\n', last);
  const end = nextBreak === -1 ? draft.body.length : nextBreak;
  const lines = draft.body.slice(start, end).split('\n');
  const remove = lines.every((line) => line.startsWith(prefix));
  const text = lines.map((line) => remove ? line.slice(prefix.length) : prefix + line.replace(/^(## |> |- )/, '')).join('\n');
  return replaceText(start, end, text, lines.length > 1 ? start : start + text.length, start + text.length);
}

function formatBold() {
  const input = bodyInput.value?.textarea;
  if (!input) return;
  const { selectionStart: start, selectionEnd: end } = input;
  const selected = draft.body.slice(start, end);
  if (!selected) {
    const text = '**加粗文字**';
    return replaceText(start, end, text, start + 2, start + text.length - 2);
  }
  if (!selected.includes('\n') && start >= 2 && draft.body.slice(start - 2, start) === '**' && draft.body.slice(end, end + 2) === '**') {
    return replaceText(start - 2, end + 2, selected, start - 2, end - 2);
  }
  const lines = selected.split('\n');
  const remove = lines.every((line) => !line || /^\*\*[^*]+\*\*$/.test(line));
  const text = lines.map((line) => line ? (remove ? line.slice(2, -2) : `**${line}**`) : '').join('\n');
  return replaceText(start, end, text, start, start + text.length);
}

async function uploadImage({ file }) {
  if (!file.size || file.size > 5 * 1024 * 1024 || !/\.(png|jpe?g|gif|webp)$/i.test(file.name)) {
    ElMessage.warning('请选择 5 MB 以内的 PNG、JPEG、GIF 或 WebP 图片');
    throw new Error('图片格式或大小有误');
  }
  const version = formVersion;
  const session = appState.sessionVersion;
  const before = draft.body;
  const cursor = bodyInput.value?.textarea?.selectionStart ?? before.length;
  uploading.value = true;
  try {
    const { name, url } = await uploadArticleImage(file);
    if (version !== formVersion || session !== appState.sessionVersion || route.name !== 'edit') return;
    const position = before === draft.body ? cursor : (bodyInput.value?.textarea?.selectionStart ?? draft.body.length);
    const leading = position > 0 && draft.body[position - 1] !== '\n' ? '\n' : '';
    const trailing = draft.body[position] === '\n' ? '' : '\n';
    const text = leading + imageMarkdown(name, url) + trailing;
    await replaceText(position, position, text, position + text.length);
  } finally {
    uploading.value = false;
  }
}

function removeImage(index) {
  const lines = draft.body.split(/\r?\n/);
  lines.splice(index, 1);
  draft.body = lines.join('\n');
}
</script>

<style scoped>
.writing-view { max-width: 760px; }
.writing-head { padding-bottom: 15px; border-bottom: 1px solid var(--rule); }
.writing-head h1 { font-size: clamp(27px, 4vw, 36px); }
.writing-view :deep(.el-form-item) { margin-bottom: 22px; }
.title-input :deep(.el-input__inner) { font: 700 21px/1.35 var(--serif); }
.category-select { max-width: 365px; }
.body-editor { width: 100%; border: 1px solid var(--el-border-color); border-radius: 6px; overflow: hidden; background: white; }
.body-editor:focus-within { border-color: var(--accent); }
.body-editor :deep(.el-textarea__inner) { box-shadow: none; border-radius: 0; line-height: 1.7; }
.editor-tools { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; padding: 5px 8px; border-bottom: 1px solid var(--rule); }
.editor-tools .el-button { margin: 0; padding-inline: 8px; }
.revision-note { margin-bottom: 18px; }
.revision-note :deep(.el-alert__description) { white-space: pre-wrap; overflow-wrap: anywhere; }
.revision-note .meta { margin-top: 6px; }
.editor-actions { justify-content: flex-start; margin-bottom: 10px; }
.draft-gallery { margin-bottom: 18px; }
.draft-gallery ul { display: flex; flex-wrap: wrap; gap: 10px; list-style: none; padding: 8px 0 0; }
.draft-gallery li { display: grid; justify-items: center; }
.draft-gallery .el-image { width: 90px; height: 64px; border: 1px solid var(--rule); }
</style>
