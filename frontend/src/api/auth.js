import request from './request';

/** 获取当前会话身份（游客也返回 200）。 */
export function fetchCurrentUser() {
  return request.get('/api/auth/me');
}

/** 使用账号和密码登录并建立服务端 Session。 */
export function login(credentials) {
  return request.post('/api/auth/login', credentials);
}

/** 注销当前登录会话。 */
export function logout() {
  return request.post('/api/auth/logout');
}

export const register = (fields) => request.post('/api/auth/register', fields);
export const fetchProfile = () => request.get('/api/auth/profile');
export const updateProfile = (fields) => request.put('/api/auth/profile', fields);
export const updatePassword = (fields) => request.put('/api/auth/password', fields);
export const deactivateAccount = (password) => request.post('/api/auth/deactivate', { password });
export const sendEmailCode = (email) => request.post('/api/auth/email/code', { email });
export const changeEmail = (fields) => request.put('/api/auth/email', fields);
export const sendEmailLoginCode = (email) => request.post('/api/auth/email/login/code', { email });
export const loginByEmail = (fields) => request.post('/api/auth/email/login', fields);
