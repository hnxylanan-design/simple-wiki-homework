<template>
  <el-dialog v-model="appState.loginVisible" title="账号登录" width="430px" @opened="handleOpened">
    <el-form ref="loginForm" :model="credentials" :rules="loginRules" label-position="top" @submit.prevent="submitLogin">
      <nav class="login-tabs" aria-label="登录与注册">
        <span class="active">账号登录</span>
        <RouterLink :to="{ name: 'register' }" @click="appState.loginVisible = false">注册新账号</RouterLink>
      </nav>
      <el-form-item label="账号或邮箱" prop="username">
        <el-input v-model="credentials.username" autocomplete="username" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="credentials.password" type="password" show-password autocomplete="current-password" />
      </el-form-item>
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
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { login } from '@/api/auth';
import { appState, changeUser, refreshGovernanceCounts, refreshPendingTotal, refreshUnread } from '@/stores/appState';
import { DEMO_USERNAMES } from '@/utils/format';
import { runGuarded } from '@/utils/validation';

const loginForm = ref(null);
const route = useRoute();
const router = useRouter();
const credentials = reactive({ username: '', password: '' });

const loginRules = {
  username: [{ required: true, whitespace: true, message: '请输入账号' }],
  password: [{ required: true, message: '请输入密码' }]
};

function handleOpened() {
  Object.assign(credentials, { username: '', password: '' });
  loginForm.value?.clearValidate();
}

function fillLogin(username) {
  Object.assign(credentials, { username, password: '123456' });
  loginForm.value?.clearValidate();
}

function submitLogin() {
  return runGuarded(
    appState.busy,
    'auth',
    async () => {
      const identity = await login(credentials);
      changeUser(identity);
      credentials.password = '';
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
    },
    { form: loginForm.value }
  );
}
</script>

<style scoped>
.login-tabs { display: grid; grid-template-columns: 1fr 1fr; text-align: center; margin-bottom: 12px; border-bottom: 1px solid var(--rule); }
.login-tabs > * { padding: 7px; }
.login-tabs .active { border-bottom: 2px solid var(--accent); color: var(--accent); }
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
