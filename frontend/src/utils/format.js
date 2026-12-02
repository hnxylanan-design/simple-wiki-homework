export const ARTICLE_STATUSES = {
  DRAFT: { label: '草稿', className: 'chip--draft' },
  PENDING: { label: '待审核', className: 'chip--pending' },
  PUBLISHED: { label: '已发布', className: 'chip--published' },
  REJECTED: { label: '已驳回', className: 'chip--rejected' },
  OFFLINE: { label: '已下架', className: 'chip--draft' }
};

export const DEMO_USERNAMES = ['editor01', 'editor02', 'reviewer01'];

export function dayText(value) {
  return value ? value.slice(0, 10) : '—';
}

export function dateText(value) {
  return value ? value.replace('T', ' ').slice(0, 19) : '—';
}

export const APPLICATION_STATUSES = {
  PENDING: { label: '待审批', className: 'chip--pending' },
  APPROVED: { label: '已授权', className: 'chip--published' },
  REJECTED: { label: '已驳回', className: 'chip--rejected' },
  WITHDRAWN: { label: '已撤回', className: 'chip--draft' },
  REVOKED: { label: '资格已撤销', className: 'chip--rejected' }
};

export const reportStates = { PENDING: '待处理', RESOLVED: '已处理', DISMISSED: '已关闭' };
export const reportKinds = { CORRECTION: '内容纠错', REPORT: '举报' };
