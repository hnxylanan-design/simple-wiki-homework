<template>
  <section>
    <header class="section-head">
      <h2 class="serif-heading">分组收藏</h2>
      <el-button plain type="primary" @click="editGroup()">＋ 新建分组</el-button>
    </header>
    <div class="filter-bar">
      <button v-for="tab in tabs" :key="tab.id ?? 'all'" class="filter-button" :aria-pressed="groupId === tab.id" @click="filter(tab.id)">{{ tab.name }}</button>
    </div>
    <div v-if="groupId" class="row-actions group-actions">
      <el-button link type="primary" @click="editGroup(groups.find((group) => group.id === groupId))">重命名分组</el-button>
      <el-button link type="danger" @click="removeGroup">删除分组</el-button>
    </div>
    <ul v-loading="page.loading" class="rule-list">
      <li v-for="row in page.records" :key="row.articleId">
        <div class="favorite-line">
          <div class="title-line">
            <h3 class="serif-heading"><RouterLink :to="articleLink(row.articleId)">{{ row.title }}</RouterLink></h3>
            <span v-if="row.categoryName" class="chip">{{ row.categoryName }}</span>
          </div>
          <div class="row-actions">
            <el-button link type="primary" @click="openFavorite(row)">编辑分组与备注</el-button>
            <el-button link type="danger" :disabled="busy.action" @click="remove(row)">取消收藏</el-button>
          </div>
        </div>
        <p v-if="row.note" class="favorite-note">个人备注：{{ row.note }}</p>
      </li>
    </ul>
    <el-empty v-if="!page.loading && !page.total" description="这个分组还没有收藏" :image-size="70" />
    <WikiPager v-if="page.total" :page="page" @turn="turn(...$event)" />
    <el-dialog v-model="groupVisible" :title="groupForm.id ? '重命名分组' : '新建分组'" width="440px">
      <el-form label-position="top" @submit.prevent="saveGroup">
        <el-form-item label="分组名称"><el-input v-model="groupForm.name" maxlength="64" /></el-form-item>
        <el-button native-type="submit" type="primary" :disabled="!groupForm.name.trim()" :loading="busy.action">保存分组</el-button>
      </el-form>
    </el-dialog>
    <el-dialog v-model="favoriteVisible" title="编辑收藏" width="460px">
      <el-form label-position="top" @submit.prevent="saveFavorite">
        <el-form-item label="所属分组">
          <el-select v-model="favoriteForm.groupId" placeholder="未分组" clearable>
            <el-option v-for="group in groups" :key="group.id" :label="group.name" :value="group.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="个人备注">
          <el-input v-model="favoriteForm.note" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy.action">保存收藏</el-button>
      </el-form>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { addGroup, deleteGroup, editFavorite, fetchFavorites, fetchGroups, removeFavorite, renameGroup } from '@/api/activity';
import { usePagedList } from '@/composables/usePagedList';
import { confirmAction, runGuarded } from '@/utils/validation';
import WikiPager from './WikiPager.vue';

const groups = ref([]);
const groupId = ref(null);
const groupVisible = ref(false);
const favoriteVisible = ref(false);
const groupForm = reactive({ id: null, name: '' });
const favoriteForm = reactive({ articleId: null, groupId: null, note: '' });
const busy = reactive({ action: false });
const tabs = computed(() => [{ id: null, name: '全部' }, { id: 0, name: '未分组' }, ...groups.value]);
const { page, load, reset, turn } = usePagedList((params) => fetchFavorites({ ...params, groupId: groupId.value }));
const articleLink = (id) => ({ name: 'article', params: { id } });

async function loadGroups() {
  try { groups.value = await fetchGroups(); } catch { /* 请求层已提示。 */ }
}
onMounted(() => Promise.all([loadGroups(), load()]));
function filter(id) {
  groupId.value = id;
  reset();
  return load();
}
function editGroup(group) {
  Object.assign(groupForm, { id: group?.id || null, name: group?.name || '' });
  groupVisible.value = true;
}
function saveGroup() {
  return runGuarded(busy, 'action', async () => {
    const { id, name } = groupForm;
    await (id ? renameGroup(id, name) : addGroup(name));
    groupVisible.value = false;
    await loadGroups();
  });
}
async function removeGroup() {
  const id = groupId.value;
  if (!(await confirmAction('删除此分组？其中的收藏会移动到未分组。'))) return;
  return runGuarded(busy, 'action', async () => {
    await deleteGroup(id);
    await Promise.all([loadGroups(), filter(null)]);
  });
}
function openFavorite(row) {
  Object.assign(favoriteForm, { articleId: row.articleId, groupId: row.groupId, note: row.note });
  favoriteVisible.value = true;
}
function saveFavorite() {
  return runGuarded(busy, 'action', async () => {
    const { articleId, groupId, note } = favoriteForm;
    await editFavorite(articleId, { groupId: groupId || null, note });
    favoriteVisible.value = false;
    await load();
  }, { onStale: load });
}
function remove(row) {
  return runGuarded(busy, 'action', async () => {
    await removeFavorite(row.articleId);
    await load();
  });
}
</script>

<style scoped>
.favorite-line { display: flex; align-items: baseline; justify-content: space-between; gap: 6px 12px; flex-wrap: wrap; }
.favorite-note { background: var(--paper-shade); border-radius: 5px; padding: 6px 9px; margin-top: 7px; white-space: pre-wrap; overflow-wrap: anywhere; }
.group-actions { margin-top: 8px; }
</style>
