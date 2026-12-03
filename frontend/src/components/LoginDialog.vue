<template>
  <el-dialog v-model="appState.loginVisible" title="账号登录" width="min(520px, 94vw)" @open="prepareLogin" @opened="focusPrefilledPassword" @close="clearSecrets">
    <nav class="login-tabs" aria-label="登录与注册">
      <el-button v-if="appState.demoEmailCodeEnabled" link :class="{ active: !showEmailLogin }"
        :aria-pressed="!showEmailLogin" @click="loginMode = 'password'">账号登录</el-button>
      <span v-else class="active">账号登录</span>
      <el-button v-if="appState.demoEmailCodeEnabled" link :class="{ active: showEmailLogin }"
        :aria-pressed="showEmailLogin" @click="loginMode = 'email'">模拟验证码登录</el-button>
      <RouterLink :to="{ name: 'register' }" @click="appState.loginVisible = false">注册新账号</RouterLink>
    </nav>
    <el-form v-if="showEmailLogin" label-position="top" @submit.prevent="submitEmailLogin">
      <el-form-item label="邮箱">
        <el-input v-model.trim="emailLogin.email" type="email" autocomplete="email" maxlength="254" />
      </el-form-item>
      <el-form-item label="模拟验证码">
        <el-input v-model.trim="emailLogin.code" maxlength="6" inputmode="numeric" autocomplete="one-time-code">
          <template #append>
            <el-button :loading="emailBusy.send" :disabled="!emailLogin.email || remaining > 0 || appState.busy.auth" @click="requestEmailCode">
              {{ remaining > 0 ? `${remaining} 秒后重试` : '获取模拟验证码' }}
            </el-button>
          </template>
        </el-input>
      </el-form-item>
      <p v-if="demoCode?.email === emailLogin.email.toLowerCase()" class="meta">
        模拟验证码：{{ demoCode.code }}（仅独立演示环境可用，5 分钟内有效）
      </p>
      <el-button native-type="submit" type="primary" :loading="appState.busy.auth"
        :disabled="!emailLogin.email || !/^\d{6}$/.test(emailLogin.code) || emailBusy.send">登录</el-button>
    </el-form>
    <el-form v-else ref="loginForm" :model="credentials" :rules="loginRules" label-position="top" @submit.prevent="submitLogin">
      <el-form-item label="账号或邮箱" prop="username">
        <el-input v-model="credentials.username" autocomplete="username" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input ref="passwordInput" v-model="credentials.password" type="password" show-password autocomplete="current-password" />
      </el-form-item>
      <section v-if="history.length" class="history-section" aria-label="本机历史账号">
        <div class="section-head">
          <strong>本机历史账号</strong>
          <el-button link type="danger" @click="history = clearLoginHistory()">清空本机记录</el-button>
        </div>
        <LoginHistoryList :items="history" action-label="填入账号" @select="selectHistory" @remove="history = removeLoginHistory($event)" />
      </section>
      <div class="quick">
        <small>演示账号</small>
        <el-button v-for="name in DEMO_USERNAMES" :key="name" size="small" @click="fillLogin(name)">
          {{ name }}
        </el-button>
      </div>
      <el-divider />
      <el-button native-type="submit" type="primary" :loading="appState.busy.auth">登录</el-button>
    </el-form>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import LoginHistoryList from './LoginHistoryList.vue';
import { clearLoginHistory, loadLoginHistory, recordLoginHistory, removeLoginHistory } from '@/utils/loginHistory';
import { login, loginByEmail, sendEmailLoginCode } from '@/api/auth';
import { appState, changeUser, refreshGovernanceCounts, refreshPendingTotal, refreshUnread } from '@/stores/appState';
import { DEMO_USERNAMES } from '@/utils/format';
import { useEmailCodeCooldown } from '@/utils/emailCodeCooldown';
import { runGuarded } from '@/utils/validation';

const loginForm = ref(null);
const passwordInput = ref(null);
const history = ref([]);
const route = useRoute();
const router = useRouter();
const credentials = reactive({ username: '', password: '' });
const loginMode = ref('password');
const showEmailLogin = computed(() => appState.demoEmailCodeEnabled && loginMode.value === 'email');
const emailLogin = reactive({ email: '', code: '' });
const emailBusy = reactive({ send: false });
const demoCode = ref(null);
const { remaining, start } = useEmailCodeCooldown();

const loginRules = {
  username: [{ required: true, whitespace: true, message: '请输入账号' }],
  password: [{ required: true, message: '请输入密码' }]
};

function prepareLogin() {
  loginMode.value = 'password';
  emailLogin.email = '';
  Object.assign(credentials, { username: appState.loginPrefill, password: '' });
  appState.loginPrefill = '';
  history.value = loadLoginHistory();
  loginForm.value?.clearValidate();
}

function clearSecrets() {
  credentials.password = '';
  emailLogin.code = '';
  demoCode.value = null;
}

function focusPrefilledPassword() {
  if (credentials.username && !credentials.password) passwordInput.value?.focus();
}

function selectHistory(item) {
  Object.assign(credentials, { username: item.username, password: '' });
  loginForm.value?.clearValidate();
  passwordInput.value?.focus();
}

function fillLogin(username) {
  Object.assign(credentials, { username, password: '123456' });
  loginForm.value?.clearValidate();
}

function submitLogin() {
  return runGuarded(appState.busy, 'auth', async () => finishLogin(await login(credentials)), { form: loginForm.value });
}

function requestEmailCode() {
  if (!showEmailLogin.value || !emailLogin.email || remaining.value || appState.busy.auth) return;
  return runGuarded(emailBusy, 'send', async () => {
    const result = await sendEmailLoginCode(emailLogin.email);
    start(result.resendCooldown || 60);
    if (appState.loginVisible && showEmailLogin.value) demoCode.value = result;
  });
}

function submitEmailLogin() {
  if (!showEmailLogin.value || !emailLogin.email || !/^\d{6}$/.test(emailLogin.code) || emailBusy.send) return;
  return runGuarded(appState.busy, 'auth', async () => finishLogin(await loginByEmail({ ...emailLogin })));
}

async function finishLogin(identity) {
  recordLoginHistory(identity);
  changeUser(identity);
  clearSecrets();
  appState.loginVisible = false;
  ElMessage.success('登录成功');
  const requiredRole = { edit: 'EDITOR', submissions: 'EDITOR', review: 'REVIEWER', 'review-reports': 'REVIEWER', 'review-qualifications': 'REVIEWER', admin: 'ADMIN', 'admin-merge': 'ADMIN', 'admin-logs': 'ADMIN' }[route.name];
  if (requiredRole && identity.role !== requiredRole) {
    const destination = appState.isAdmin ? 'admin' : appState.isEditor ? 'edit' : appState.isReviewer ? 'review' : 'browse';
    const label = { edit: '创作中心', review: '审核工作台', admin: '后台维护', browse: '首页' }[destination];
    ElMessage.info(`当前账号无法进入此页面，已为你打开${label}`);
    await router.replace({ name: destination });
  }
  if (route.name === 'register') await router.replace({ name: 'personal' });
  await Promise.all([refreshUnread(), refreshGovernanceCounts(), refreshPendingTotal()]);
}
</script>

<style scoped>
.login-tabs { display: grid; grid-auto-columns: 1fr; grid-auto-flow: column; text-align: center; margin-bottom: 12px; border-bottom: 1px solid var(--rule); }
.login-tabs > * { padding: 7px; }
.login-tabs .el-button { height: auto; min-width: 0; margin: 0; border-radius: 0; white-space: normal; }
.login-tabs .active { border-bottom: 2px solid var(--accent); color: var(--accent); }
.history-section { margin-bottom: 14px; }
.history-section .section-head { margin-bottom: 4px; }
.quick {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.quick .el-button {
  margin: 0;
}
</style>
