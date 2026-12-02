import request from './request';

const base = '/api/maintenance';
export const categorizeArticles = (articleIds, categoryId) => request.post(base + '/categorize', { articleIds, categoryId });
export const checkMerge = (sourceId, targetId) => request.get(base + '/merge/preview', { params: { sourceId, targetId } });
export const mergeArticles = (payload) => request.post(base + '/merge', payload);
export const checkRollback = (id, version) => request.get(`${base}/articles/${id}/rollback/preview`, { params: { version } });
export const rollbackArticle = (id, payload) => request.post(`${base}/articles/${id}/rollback`, payload);
export const fetchMaintenanceHistory = (params) => request.get(base + '/operations', { params });
