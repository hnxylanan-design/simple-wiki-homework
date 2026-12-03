import { ElMessage } from 'element-plus';
import { computed, reactive } from 'vue';
import { fetchEditorApplications } from '@/api/application';
import { fetchPendingCommentReportCount, fetchReports, fetchUnread } from '@/api/activity';
import { fetchCurrentUser } from '@/api/auth';
import { fetchPendingPage, offlineArticle } from '@/api/article';
import { fetchCategories } from '@/api/category';
import { setUnauthorizedHandler } from '@/api/request';
import { roleLabels } from '@/utils/format';
import { confirmAction, runGuarded } from '@/utils/validation';

export function createGuestUser() {
  return { authenticated: false, username: 'guest', displayName: '游客', role: 'GUEST' };
}

export const appState = reactive({
  user: createGuestUser(),
  authReady: false,
  demoEmailCodeEnabled: false,
  sessionVersion: 0,
  categories: [],
  categoriesReady: false,
  pendingTotal: 0,
  pendingReports: 0,
  pendingCommentReports: 0,
  pendingApplications: 0,
  unread: 0,
  loginVisible: false,
  loginPrefill: '',
  detail: { visible: false, row: null, actions: null },
  revisionDraft: null,
  busy: {
    auth: false,
    action: false,
    submit: false,
    category: false
  },
  isEditor: computed(() => appState.user.role === 'EDITOR'),
  isAdmin: computed(() => appState.user.role === 'ADMIN'),
  isReviewer: computed(() => appState.user.role === 'REVIEWER'),
  roleLabel: computed(() => roleLabels[appState.user.role])
});

let identityVersion = 0;
let categorySerial = 0;
let pendingSerial = 0;
let governanceSerial = 0;

/** 切换登录身份并清理上一身份的弹窗、待审角标与并发计数。 */
export function changeUser(identity) {
  ++identityVersion;
  appState.sessionVersion += 1;
  appState.user = identity || createGuestUser();
  if (typeof identity?.demoEmailCodeEnabled === 'boolean') {
    appState.demoEmailCodeEnabled = identity.demoEmailCodeEnabled;
  }
  appState.pendingTotal = appState.pendingApplications = appState.pendingReports = appState.pendingCommentReports = appState.unread = 0;
  ++pendingSerial;
  appState.revisionDraft = null;
  closeRecordDetail();
}

setUnauthorizedHandler(() => {
  changeUser(createGuestUser());
});

export async function loadCategories() {
  const token = ++categorySerial;
  try {
    const rows = await fetchCategories();
    if (token === categorySerial) {
      appState.categories = rows;
      appState.categoriesReady = true;
    }
  } catch {
    // 错误已由 Axios 拦截器提示，保留上次成功加载的分类。
  }
}

export async function refreshPendingTotal() {
  if (!appState.isReviewer) {
    appState.pendingTotal = 0;
    return;
  }
  const token = ++pendingSerial;
  try {
    const page = await fetchPendingPage({ current: 1, size: 1 });
    if (token === pendingSerial && appState.isReviewer) {
      appState.pendingTotal = page.total || 0;
    }
  } catch {
    // 错误已由拦截器提示。
  }
}

export async function refreshIdentity() {
  const version = identityVersion;
  try {
    const identity = await fetchCurrentUser();
    if (version !== identityVersion) return;
    if (identity.username !== appState.user.username || identity.role !== appState.user.role
        || identity.authenticated !== appState.user.authenticated) changeUser(identity);
    else {
      appState.user = identity;
      appState.demoEmailCodeEnabled = identity.demoEmailCodeEnabled === true;
    }
  } catch { /* 请求层已提示。 */ }
}

export async function refreshUnread() {
  const version = identityVersion;
  if (!appState.user.authenticated) return;
  try {
    const unread = await fetchUnread();
    if (version === identityVersion) appState.unread = unread;
  } catch { /* 请求层已提示。 */ }
}

export async function refreshGovernanceCounts() {
  if (!appState.isReviewer) return;
  const version = identityVersion;
  const token = ++governanceSerial;
  const results = await Promise.allSettled([
    fetchReports({ status: 'PENDING', size: 1 }),
    fetchEditorApplications({ status: 'PENDING', size: 1 }),
    fetchPendingCommentReportCount()
  ]);
  if (identityVersion !== version || token !== governanceSerial) return;
  if (results[0].status === 'fulfilled') appState.pendingReports = results[0].value.total;
  if (results[1].status === 'fulfilled') appState.pendingApplications = results[1].value.total;
  if (results[2].status === 'fulfilled') appState.pendingCommentReports = results[2].value;
}

export function openLogin(prefillUsername = '') {
  appState.loginPrefill = typeof prefillUsername === 'string' ? prefillUsername : '';
  appState.loginVisible = true;
}

export function openRecordDetail(row, actions = null) {
  Object.assign(appState.detail, { visible: true, row, actions });
}

export function closeRecordDetail() {
  Object.assign(appState.detail, { visible: false, row: null, actions: null });
}

export function takeArticleOffline(row, reload) {
  const session = appState.sessionVersion;
  return runGuarded(appState.busy, 'action', async () => {
    if (!(await confirmAction(`下架《${row.title}》？下架后游客将无法查阅。`))) return;
    if (session !== appState.sessionVersion) return;
    await offlineArticle(row.id);
    ElMessage.success('已下架');
    await Promise.all([reload(), refreshPendingTotal()]);
  }, { onStale: () => Promise.all([reload(), refreshPendingTotal()]) });
}

export async function initApp() {
  const version = identityVersion;
  try {
    const identity = await fetchCurrentUser();
    if (version === identityVersion && identity) {
      appState.user = identity;
      appState.demoEmailCodeEnabled = identity.demoEmailCodeEnabled === true;
      if (identity.authenticated) {
        appState.sessionVersion += 1;
      }
    }
  } catch {
    // 初始保持游客身份，后续显式登录状态优先。
  } finally {
    appState.authReady = true;
  }
  await Promise.all([
    loadCategories(), refreshUnread(), refreshGovernanceCounts(),
    appState.isReviewer ? refreshPendingTotal() : Promise.resolve()
  ]);
}
