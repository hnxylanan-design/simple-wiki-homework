import request from './request';

const endpoint = '/api/editor-applications';

export function fetchMyEditorApplications() {
  return request.get(`${endpoint}/mine`);
}

export function submitEditorApplication(payload) {
  return request.post(endpoint, typeof payload === 'string' ? { reason: payload } : payload);
}

export const fetchEditorQuizStatus = () => request.get(`${endpoint}/quiz/status`);
export const startEditorQuiz = () => request.post(`${endpoint}/quiz/start`);
export const submitEditorQuiz = (payload) => request.post(`${endpoint}/quiz/submit`, payload);

export function fetchEditorApplications(params) {
  return request.get(endpoint, { params });
}

export function approveEditorApplication(id) {
  return request.post(`${endpoint}/${id}/approve`);
}

export function rejectEditorApplication(id, reason) {
  return request.post(`${endpoint}/${id}/reject`, { reason });
}

export const withdrawEditorApplication = (id) => request.post(`${endpoint}/${id}/withdraw`);
export const fetchActiveEditors = (params) => request.get(`${endpoint}/editors`, { params });
export const revokeEditor = (username, reason) => request.post(`${endpoint}/editors/${encodeURIComponent(username)}/revoke`, { reason });
