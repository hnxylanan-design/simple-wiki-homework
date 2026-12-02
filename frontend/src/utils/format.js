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
