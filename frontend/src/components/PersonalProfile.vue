<template>
  <section>
    <h2 class="serif-heading">资料与密码</h2>
    <div class="profile-layout">
      <el-form v-loading="busy.load" label-position="top" @submit.prevent="saveProfile">
        <h3 class="serif-heading">个人资料</h3>
        <el-form-item label="用户名"><el-input v-model="profile.username" disabled /></el-form-item>
        <el-form-item label="显示名称"><el-input v-model="profile.displayName" maxlength="64" /></el-form-item>
        <el-form-item label="电子邮箱"><el-input :model-value="profile.email" type="email" disabled /></el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy.profile"
          :disabled="!profile.displayName.trim() || busy.emailChange">保存资料</el-button>
      </el-form>
      <el-form label-position="top" @submit.prevent="savePassword">
        <h3 class="serif-heading">修改密码</h3>
        <el-form-item label="当前密码"><el-input v-model="password.currentPassword" type="password" show-password autocomplete="current-password" /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="password.newPassword" type="password" show-password autocomplete="new-password" /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="password.confirm" type="password" show-password autocomplete="new-password" /></el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy.password" :disabled="!password.currentPassword || !password.newPassword">更新密码</el-button>
      </el-form>
    </div>
    <section class="profile-card">
      <h3 class="serif-heading">换绑邮箱（模拟验证码）</h3>
      <el-form v-if="appState.demoEmailCodeEnabled" class="email-change-form" label-position="top" @submit.prevent="saveEmail">
        <el-form-item label="新邮箱">
          <el-input v-model.trim="emailChange.email" type="email" autocomplete="email" maxlength="254" />
        </el-form-item>
        <el-form-item label="模拟验证码">
          <el-input v-model.trim="emailChange.code" maxlength="6" inputmode="numeric" autocomplete="one-time-code">
            <template #append>
              <el-button :loading="busy.emailSend" :disabled="!emailChange.email || remaining > 0 || busy.emailChange"
                @click="requestEmailCode">{{ remaining > 0 ? `${remaining} 秒后重试` : '获取模拟验证码' }}</el-button>
            </template>
          </el-input>
        </el-form-item>
        <p v-if="demoCode?.email === emailChange.email.toLowerCase()" class="meta">
          模拟验证码：{{ demoCode.code }}（仅独立演示环境可用，5 分钟内有效）
        </p>
        <el-button native-type="submit" type="primary" :loading="busy.emailChange"
          :disabled="!emailChange.email || !/^\d{6}$/.test(emailChange.code) || busy.emailSend || busy.profile">确认换绑</el-button>
      </el-form>
      <p v-else class="meta">当前环境未开启模拟邮箱验证码服务，暂不支持在线换绑邮箱。</p>
    </section>
    <section class="profile-card">
      <div class="section-head">
        <h3 class="serif-heading">本机历史登录账号</h3>
        <el-button v-if="history.length" link type="danger" @click="history = clearLoginHistory()">清空本机记录</el-button>
      </div>
      <p class="meta">删除或清空只会清理本机快捷列表，服务端账号仍可使用。</p>
      <LoginHistoryList v-if="history.length" :items="history" action-label="切换此账号"
        @select="openLogin($event.username)" @remove="history = removeLoginHistory($event)" />
      <p v-else class="meta">本机暂无历史登录账号</p>
    </section>
    <section class="profile-card danger-card">
      <h3 class="serif-heading">账号注销</h3>
      <ul class="rule-list">
        <li>注销后无法再登录，也无法继续使用原有权限。</li>
        <li>已发布词条与历史版本会保留，贡献者与评论显示名会匿名化为「已注销用户」。</li>
        <li>未完成的草稿、待审投稿与待审资格申请会关闭。</li>
      </ul>
      <p v-if="appState.isAdmin" class="meta">管理员须先完成管理权限交接。</p>
      <el-form v-else class="deactivate-form" label-position="top" @submit.prevent="deactivate">
        <el-form-item label="当前密码">
          <el-input v-model="deactivationPassword" type="password" show-password autocomplete="current-password" :disabled="appState.busy.auth" />
        </el-form-item>
        <el-button native-type="submit" type="danger" plain :loading="appState.busy.auth" :disabled="!deactivationPassword">注销账号</el-button>
      </el-form>
    </section>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import LoginHistoryList from './LoginHistoryList.vue';
import { ElMessage } from 'element-plus';
import { changeEmail, deactivateAccount, fetchProfile, sendEmailCode, updatePassword, updateProfile } from '@/api/auth';
import { appState, changeUser, createGuestUser, openLogin, refreshIdentity } from '@/stores/appState';
import { useEmailCodeCooldown } from '@/utils/emailCodeCooldown';
import { clearLoginHistory, loadLoginHistory, recordLoginHistory, removeLoginHistory } from '@/utils/loginHistory';
import { confirmAction, runGuarded } from '@/utils/validation';

const router = useRouter();
const history = ref(loadLoginHistory());
const deactivationPassword = ref('');
watch(() => appState.loginVisible, (visible) => {
  if (!visible) history.value = loadLoginHistory();
});
const profile = reactive({ username: '', displayName: '', email: '' });
const password = reactive({ currentPassword: '', newPassword: '', confirm: '' });
const emailChange = reactive({ email: '', code: '' });
const demoCode = ref(null);
const { remaining, start } = useEmailCodeCooldown();
const busy = reactive({ load: false, profile: false, password: false, emailSend: false, emailChange: false });

onMounted(() => runGuarded(busy, 'load', async () => Object.assign(profile, await fetchProfile())));
function saveProfile() {
  if (busy.emailChange) return;
  return runGuarded(busy, 'profile', async () => {
    const session = appState.sessionVersion;
    const { role } = appState.user;
    const updated = await updateProfile({ displayName: profile.displayName });
    if (appState.sessionVersion !== session) return;
    Object.assign(profile, updated);
    history.value = recordLoginHistory({ ...profile, role }, { preserveLoginTime: true });
    await refreshIdentity();
    ElMessage.success('资料已保存');
  });
}
function requestEmailCode() {
  if (!appState.demoEmailCodeEnabled || !emailChange.email || remaining.value || busy.emailChange) return;
  return runGuarded(busy, 'emailSend', async () => {
    const session = appState.sessionVersion;
    const result = await sendEmailCode(emailChange.email);
    if (appState.sessionVersion !== session) return;
    demoCode.value = result;
    start(result.resendCooldown || 60);
  });
}
function saveEmail() {
  if (!appState.demoEmailCodeEnabled || !emailChange.email || !/^\d{6}$/.test(emailChange.code)
      || busy.emailSend || busy.profile) return;
  return runGuarded(busy, 'emailChange', async () => {
    const session = appState.sessionVersion;
    const updated = await changeEmail({ ...emailChange });
    if (appState.sessionVersion !== session) return;
    profile.email = updated.email;
    Object.assign(emailChange, { email: '', code: '' });
    demoCode.value = null;
    ElMessage.success('邮箱已换绑');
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
function deactivate() {
  return runGuarded(appState.busy, 'auth', async () => {
    const session = appState.sessionVersion;
    const username = appState.user.username;
    if (!(await confirmAction(`确认永久注销账号「${username}」？注销后无法恢复登录。`))) return;
    if (session !== appState.sessionVersion) return;
    try {
      await deactivateAccount(deactivationPassword.value);
    } finally {
      deactivationPassword.value = '';
    }
    history.value = removeLoginHistory(username);
    if (session !== appState.sessionVersion) return;
    changeUser(createGuestUser());
    await router.replace({ name: 'browse' });
    ElMessage.success('账号已注销');
  });
}
</script>

<style scoped>
.profile-layout { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px; margin-top: 16px; }
.profile-card { margin-top: 22px; padding: 15px; background: var(--paper); border: 1px solid var(--rule); border-radius: 6px; }
.profile-card .section-head { margin-bottom: 7px; flex-wrap: wrap; }
.profile-card .section-head h3 { min-width: 0; overflow-wrap: anywhere; }
.danger-card { border-color: var(--el-color-danger-light-5); }
.danger-card > h3 { color: var(--el-color-danger); }
.deactivate-form { max-width: 340px; margin-top: 14px; }
.email-change-form { max-width: 420px; margin-top: 14px; }
form h3 { margin-bottom: 10px; }
@media (max-width: 650px) { .profile-layout { grid-template-columns: minmax(0, 1fr); } }
</style>
