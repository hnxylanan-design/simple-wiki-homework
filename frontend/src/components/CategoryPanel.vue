<template>
  <aside class="category-panel" aria-labelledby="category-panel">
    <header class="section-head">
      <h2 id="category-panel" tabindex="-1" class="serif-heading">分类维护</h2>
      <el-button plain type="primary" :icon="Plus" :disabled="appState.busy.category" @click="edit()">新增分类</el-button>
    </header>
    <ul class="rule-list category-list">
      <li v-for="row in appState.categories" :key="row.id">
        <div>
          <strong>{{ row.name }}</strong>
          <p class="meta">排序 {{ row.sortOrder }}</p>
        </div>
        <div class="row-actions">
          <el-button link type="primary" :disabled="appState.busy.category" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" :disabled="appState.busy.category" @click="remove(row)">删除</el-button>
        </div>
      </li>
    </ul>
    <p v-if="!appState.categories.length" class="meta category-empty">暂无分类</p>

    <el-form v-if="editing" ref="form" class="category-form" :model="fields" :rules="rules" label-position="top" @submit.prevent="save">
      <h3 class="serif-heading">{{ editId === null ? '新增分类' : `编辑分类：${originalName}` }}</h3>
      <el-form-item label="分类名称" prop="name">
        <el-input ref="nameInput" v-model="fields.name" maxlength="64" placeholder="输入分类名称" />
      </el-form-item>
      <el-form-item label="排序值" prop="sortOrder">
        <el-input-number v-model="fields.sortOrder" :min="-2147483648" :max="2147483647" :precision="0" />
        <p class="meta category-sort-hint">{{ editId === null ? '留空时默认为 0。' : '留空时保留原排序值。' }} 数值越小越靠前。</p>
      </el-form-item>
      <div class="row-actions">
        <el-button type="primary" native-type="submit" :loading="appState.busy.category">{{ editId === null ? '添加' : '保存' }}</el-button>
        <el-button :disabled="appState.busy.category" @click="editing = false">取消</el-button>
      </div>
    </el-form>
  </aside>
</template>

<script setup>
import { nextTick, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { Plus } from '@element-plus/icons-vue';
import { createCategory, deleteCategory, updateCategory } from '@/api/category';
import { appState, loadCategories } from '@/stores/appState';
import { confirmAction, requiredText, runGuarded } from '@/utils/validation';

const emit = defineEmits(['changed']);
const form = ref(null);
const nameInput = ref(null);
const editing = ref(false);
const editId = ref(null);
const originalName = ref('');
const fields = reactive({ name: '', sortOrder: undefined });
const rules = { name: requiredText('分类名称', 64) };

async function edit(row) {
  editId.value = row?.id ?? null;
  originalName.value = row?.name ?? '';
  Object.assign(fields, { name: originalName.value, sortOrder: row?.sortOrder });
  editing.value = true;
  await nextTick();
  form.value?.clearValidate();
  nameInput.value?.focus();
}

function save() {
  return runGuarded(appState.busy, 'category', async () => {
    if (editId.value === null) {
      await createCategory(fields);
      ElMessage.success('分类已新增');
    } else {
      await updateCategory(editId.value, fields);
      ElMessage.success('分类已更新');
    }
    editing.value = false;
    await loadCategories();
    emit('changed');
  }, { form: form.value, onStale: loadCategories });
}

function remove(row) {
  return runGuarded(appState.busy, 'category', async () => {
    if (!(await confirmAction(`删除分类“${row.name}”？`))) return;
    await deleteCategory(row.id);
    if (editId.value === row.id) editing.value = false;
    ElMessage.success('分类已删除');
    await loadCategories();
    emit('changed');
  }, { onStale: loadCategories });
}
</script>

<style scoped>
.category-panel { min-width: 0; padding-left: clamp(15px, 2.4vw, 26px); border-left: 1px solid var(--rule); }
.category-panel .section-head { margin-bottom: 14px; }
.category-list li { display: flex; justify-content: space-between; align-items: center; gap: 8px; padding-block: 12px; }
.category-list strong { font-weight: 600; overflow-wrap: anywhere; }
.category-list .row-actions { flex: 0 0 auto; }
.category-form, .category-empty { margin-top: 14px; }
.category-form h3 { margin-bottom: 10px; overflow-wrap: anywhere; }
.category-sort-hint { flex-basis: 100%; line-height: 1.5; margin-top: 4px; }
@media (max-width: 770px) {
  .category-panel { padding-left: 0; border-left: none; }
}
</style>
