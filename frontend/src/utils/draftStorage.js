const key = (username) => `simple-wiki:drafts:${username}`;
const legacyKey = (username) => `simple-wiki:draft:${username}`;

function newId() {
  return globalThis.crypto?.randomUUID?.() || Array.from(
    globalThis.crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, '0')
  ).join('');
}

export function articleFields(source = {}) {
  const { title = '', categoryId = null, summary = '', body = '', aliases = '' } = source;
  return { title, categoryId, summary, body, aliases };
}

function readAll(username) {
  const rows = JSON.parse(localStorage.getItem(key(username)) || '[]');
  if (!Array.isArray(rows)) throw new Error('草稿箱格式有误');
  const legacy = JSON.parse(localStorage.getItem(legacyKey(username)) || 'null');
  if (legacy && typeof legacy === 'object') {
    // 固定旧草稿 ID，避免写入成功但旧键清理失败时重复迁移。
    if (!rows.some(({ id }) => id === 'legacy')) {
      rows.push({ ...legacy, id: 'legacy' });
      localStorage.setItem(key(username), JSON.stringify(rows));
    }
    localStorage.removeItem(legacyKey(username));
  }
  return rows;
}

export function listDrafts(username) {
  try {
    return readAll(username).sort((a, b) => (b.savedAt || '').localeCompare(a.savedAt || ''));
  } catch {
    return [];
  }
}

export function readDraft(username, id) {
  return listDrafts(username).find((draft) => draft.id === id) || null;
}

export function storeDraft(username, fields) {
  const rows = readAll(username);
  const id = fields.id || newId();
  const previous = rows.find((draft) => draft.id === id);
  const draft = {
    ...previous,
    ...fields,
    ...articleFields(fields),
    id,
    savedAt: new Date().toISOString()
  };
  localStorage.setItem(key(username), JSON.stringify([draft, ...rows.filter((row) => row.id !== id)]));
  return draft;
}

export function deleteDraft(username, id) {
  const rows = readAll(username);
  localStorage.setItem(key(username), JSON.stringify(rows.filter((draft) => draft.id !== id)));
}

export function clearSubmittedDraft(username, saved) {
  if (!saved) return;
  try {
    const current = readDraft(username, saved.id);
    if (current && JSON.stringify(current) === JSON.stringify(saved)) deleteDraft(username, saved.id);
  } catch {
    // 投稿已经成功，草稿清理失败时保留本地副本。
  }
}
