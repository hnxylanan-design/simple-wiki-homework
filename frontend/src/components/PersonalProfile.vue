<template>
  <section>
    <h2 class="serif-heading">资料与密码</h2>
    <div class="profile-layout">
      <el-form v-loading="busy.load" label-position="top" @submit.prevent="saveProfile">
        <h3 class="serif-heading">个人资料</h3>
        <el-form-item label="用户名"><el-input v-model="profile.username" disabled /></el-form-item>
        <el-form-item label="显示名称"><el-input v-model="profile.displayName" maxlength="64" /></el-form-item>
        <el-form-item label="电子邮箱"><el-input v-model="profile.email" type="email" maxlength="254" /></el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy.profile" :disabled="!profile.displayName.trim()">保存资料</el-button>
      </el-form>
      <el-form label-position="top" @submit.prevent="savePassword">
        <h3 class="serif-heading">修改密码</h3>
        <el-form-item label="当前密码"><el-input v-model="password.currentPassword" type="password" show-password autocomplete="current-password" /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="password.newPassword" type="password" show-password autocomplete="new-password" /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="password.confirm" type="password" show-password autocomplete="new-password" /></el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy.password" :disabled="!password.currentPassword || !password.newPassword">更新密码</el-button>
      </el-form>
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive } from 'vue';
import { ElMessage } from 'element-plus';
import { fetchProfile, updatePassword, updateProfile } from '@/api/auth';
import { refreshIdentity } from '@/stores/appState';
import { runGuarded } from '@/utils/validation';

const profile = reactive({ username: '', displayName: '', email: '' });
const password = reactive({ currentPassword: '', newPassword: '', confirm: '' });
const busy = reactive({ load: false, profile: false, password: false });

onMounted(() => runGuarded(busy, 'load', async () => Object.assign(profile, await fetchProfile())));
function saveProfile() {
  return runGuarded(busy, 'profile', async () => {
    Object.assign(profile, await updateProfile({ displayName: profile.displayName, email: profile.email }));
    await refreshIdentity();
    ElMessage.success('资料已保存');
  });
}
function savePassword() {
  if (password.newPassword !== password.confirm) return ElMessage.error('两次输入的密码不一致');
  return runGuarded(busy, 'password', async () => {
    await updatePassword({ currentPassword: password.currentPassword, newPassword: password.newPassword });
    Object.assign(password, { currentPassword: '', newPassword: '', confirm: '' });
    ElMessage.success('密码已更新');
  });
}
</script>

<style scoped>
.profile-layout { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px; margin-top: 16px; }
form h3 { margin-bottom: 10px; }
@media (max-width: 650px) { .profile-layout { grid-template-columns: minmax(0, 1fr); } }
</style>
