import axios from 'axios';
import { ElMessage } from 'element-plus';

let unauthorizedHandler = null;

/**
 * 注册未登录/会话过期回调（收到非登录接口 401 时触发）。
 */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

const request = axios.create({
  withCredentials: true
});

request.interceptors.response.use(
  (response) => {
    const { code, message, data } = response.data || {};
    if (code === 200 || code === 201) {
      return data;
    }
    const text = message || '响应格式异常';
    ElMessage.error(text);
    return Promise.reject(new Error(text));
  },
  (err) => {
    ElMessage.error(err.response?.data?.message || '请求失败，请检查服务连接');
    if (err.response?.status === 401 && err.config?.url !== '/api/auth/login') {
      unauthorizedHandler?.();
    }
    return Promise.reject(err);
  }
);

export default request;
