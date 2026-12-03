import request from './request';

/** 获取全部有效分类列表。 */
export function fetchCategories() {
  return request.get('/api/categories');
}

/** 管理员新建分类。 */
export function createCategory(payload) {
  return request.post('/api/categories', payload);
}

/** 管理员逻辑删除未被有效词条引用的分类。 */
export function deleteCategory(id) {
  return request.post(`/api/categories/${id}/delete`);
}

export function updateCategory(id, payload) {
  return request.put(`/api/categories/${id}`, payload);
}
