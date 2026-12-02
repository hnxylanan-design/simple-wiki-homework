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
