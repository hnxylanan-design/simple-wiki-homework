import request from './request';

const endpoint = '/api/editor-applications';

export function fetchMyEditorApplications() {
  return request.get(`${endpoint}/mine`);
}

export function submitEditorApplication(reason) {
  return request.post(endpoint, { reason });
}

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
