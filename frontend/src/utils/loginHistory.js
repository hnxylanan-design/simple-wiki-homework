const KEY = 'simple_wiki_login_history';

function historyRow({ username, displayName, role, lastLoginAt }) {
  return { username, displayName, role, lastLoginAt };
}

export function loadLoginHistory() {
  try {
    const rows = JSON.parse(localStorage.getItem(KEY) || '[]');
    if (!Array.isArray(rows)) return [];
    const valid = rows.filter((row) => typeof row?.username === 'string' && row.username
      && typeof row.displayName === 'string' && typeof row.role === 'string'
      && typeof row.lastLoginAt === 'string' && Number.isFinite(Date.parse(row.lastLoginAt)))
      .map(historyRow)
      .sort((a, b) => Date.parse(b.lastLoginAt) - Date.parse(a.lastLoginAt));
    const seen = new Set();
    return valid.filter(({ username }) => {
      if (seen.has(username)) return false;
      seen.add(username);
      return true;
    }).slice(0, 20);
  } catch {
    return [];
  }
}

function save(rows) {
  try {
    if (rows.length) localStorage.setItem(KEY, JSON.stringify(rows));
    else localStorage.removeItem(KEY);
  } catch {
    // 本机存储不可用时，账号操作仍按服务端结果完成。
  }
  return loadLoginHistory();
}

export function recordLoginHistory(account, { preserveLoginTime = false } = {}) {
  const rows = loadLoginHistory();
  if (!account?.username) return rows;
  const previous = rows.find(({ username }) => username === account.username);
  const lastLoginAt = preserveLoginTime && previous ? previous.lastLoginAt : new Date().toISOString();
  const row = historyRow({ ...account, lastLoginAt });
  const updated = [row, ...rows.filter(({ username }) => username !== row.username)];
  return save(updated.sort((a, b) => Date.parse(b.lastLoginAt) - Date.parse(a.lastLoginAt)).slice(0, 20));
}

export function removeLoginHistory(username) {
  return save(loadLoginHistory().filter((row) => row.username !== username));
}

export function clearLoginHistory() {
  return save([]);
}
