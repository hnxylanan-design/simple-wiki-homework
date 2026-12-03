import { reactive } from 'vue';

/**
 * 统一的分页列表状态与加载器，内置竞态令牌保护和越界页码自动回退。
 */
export function usePagedList(fetcher, { canLoad = () => true, onLoaded } = {}) {
  const page = reactive({
    current: 1,
    size: 10,
    total: 0,
    records: [],
    loading: false
  });
  let serial = 0;

  async function load() {
    if (!canLoad()) {
      return;
    }
    const token = ++serial;
    page.loading = true;
    try {
      const result = await fetcher({ current: page.current, size: page.size });
      if (serial !== token) {
        return;
      }
      const last = Math.max(1, result.pages || 1);
      if (page.current > last) {
        page.current = last;
        return await load();
      }
      Object.assign(page, {
        records: result.records || [],
        current: result.current,
        size: result.size,
        total: result.total
      });
      onLoaded?.(result);
    } catch {
      if (serial === token) {
        Object.assign(page, { records: [], total: 0 });
      }
    } finally {
      if (serial === token) {
        page.loading = false;
      }
    }
  }

  function turn(current, size) {
    if (current === page.current && size === page.size) {
      return;
    }
    Object.assign(page, { current, size });
    return load();
  }

  function reset() {
    ++serial;
    Object.assign(page, { current: 1, size: 10, total: 0, records: [], loading: false });
  }

  return { page, load, turn, reset };
}
