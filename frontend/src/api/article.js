import request from './request';

/** 公开分页查询已发布词条摘要。 */
export function fetchPublicPage(params) {
  return request.get('/api/articles/page', { params });
}

/** 获取单条已发布词条详情。 */
export function fetchPublicDetail(id) {
  return request.get(`/api/articles/${id}`);
}

/** 编辑者提交新词条（返回 201 和新建记录）。 */
export function submitArticle(payload) {
  return request.post('/api/articles', payload);
}

/** 编辑者分页查询本人提交记录，支持 status、q 和 categoryId。 */
export function fetchMinePage(params) {
  return request.get('/api/articles/mine', { params });
}

/** 审核员分页查询待审核队列。 */
export function fetchPendingPage(params) {
  return request.get('/api/articles/pending', { params });
}

/** 审核员通过词条并发布。 */
export function approveArticle(id) {
  return request.post(`/api/articles/${id}/approve`);
}

/** 审核员驳回词条并填写原因。 */
export function rejectArticle(id, reason) {
  return request.post(`/api/articles/${id}/reject`, { reason });
}

/** 审核员下架已发布或待审词条（逻辑删除）。 */
export function offlineArticle(id) {
  return request.post(`/api/articles/${id}/offline`);
}

/** 审核员分页查询审核记录，支持 status、q 和 categoryId。 */
export function fetchReviewPage(params) {
  return request.get('/api/articles/review', { params });
}

export function withdrawArticle(id) {
  return request.post(`/api/articles/${id}/withdraw`);
}

export function restoreArticle(id) {
  return request.post(`/api/articles/${id}/restore`);
}

export function uploadArticleImage(file) {
  const data = new FormData();
  data.append('file', file);
  return request.post('/api/uploads/image', data);
}

export const saveRevision = (id, payload) => request.post(`/api/articles/${id}/revisions`, payload);
export const fetchRevisionDraft = (id) => request.get(`/api/articles/drafts/${id}`);
export const deleteRevisionDraft = (id) => request.delete(`/api/articles/drafts/${id}`);
export const fetchVersions = (id) => request.get(`/api/articles/${id}/versions`);
export const fetchVersion = (id, version) => request.get(`/api/articles/${id}/versions/${version}`);
export const fetchReviewBase = (id) => request.get(`/api/articles/review/${id}/base`);
export const fetchArchivedArticles = (id) => request.get(`/api/articles/${id}/archives`);

export const fetchRecentChanges = (params) => request.get('/api/articles/recent-changes', { params });
