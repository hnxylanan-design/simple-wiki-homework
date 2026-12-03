<template>
  <section class="register-card view">
    <h1>注册新账号</h1>
    <p class="meta">注册普通用户账号后可参与讨论、收藏词条和提交纠错。</p>
    <el-form ref="form" :model="fields" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item prop="username" label="用户名">
        <el-input v-model="fields.username" autocomplete="username" maxlength="32" />
      </el-form-item>
      <el-form-item prop="email" label="电子邮箱">
        <el-input v-model="fields.email" type="email" autocomplete="email" maxlength="254" />
      </el-form-item>
      <el-form-item prop="password" label="设置密码">
        <el-input v-model="fields.password" type="password" show-password autocomplete="new-password" />
      </el-form-item>
      <el-form-item prop="confirm" label="确认密码">
        <el-input v-model="fields.confirm" type="password" show-password autocomplete="new-password" />
      </el-form-item>
      <p class="permission-note">登录后，可在个人中心申请编辑者资格。</p>
      <el-button native-type="submit" type="primary" :loading="appState.busy.auth">注册并登录</el-button>
    </el-form>
    <p class="login-link">已有账号？<el-button link type="primary" @click="openLogin">返回登录</el-button></p>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { register } from '@/api/auth';
import { appState, changeUser, openLogin } from '@/stores/appState';
import { recordLoginHistory } from '@/utils/loginHistory';
import { runGuarded } from '@/utils/validation';

const router = useRouter();
const form = ref(null);
const fields = reactive({ username: '', email: '', password: '', confirm: '' });
const rules = {
  username: [{ required: true, pattern: /^[a-zA-Z0-9_]{3,32}$/, message: '使用 3 至 32 位字母、数字或下划线' }],
  email: [{ required: true, type: 'email', message: '请输入有效邮箱' }],
  password: [{ required: true, min: 8, max: 128, message: '密码须为 8 至 128 个字符' }],
  confirm: [{ validator: (_, value, done) => done(value && value === fields.password ? undefined : new Error('两次输入的密码不一致')) }]
};
function submit() {
  return runGuarded(appState.busy, 'auth', async () => {
    const { username, email, password } = fields;
    const identity = await register({ username, email, password });
    recordLoginHistory(identity);
    changeUser(identity);
    await router.replace({ name: 'personal' });
  }, { form: form.value });
}
</script>

<style scoped>
.register-card { max-width: 560px; background: white; border: 1px solid var(--rule); border-radius: 6px; padding: clamp(20px, 4vw, 34px); }
.register-card h1 { margin-bottom: 8px; }
.register-card form { border-top: 1px solid var(--rule); margin-top: 16px; padding-top: 16px; }
.permission-note { background: var(--paper-shade); border-left: 3px solid var(--accent); padding: 9px; margin-bottom: 15px; }
.el-form > .el-button { width: 100%; }
.login-link { margin-top: 13px; text-align: center; }
</style>
