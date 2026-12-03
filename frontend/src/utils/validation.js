import { ElMessageBox } from 'element-plus';

/** 按 Unicode 码点校验必填与最大长度，与后端保持一致。 */
export function requiredText(label, max) {
  return [
    {
      validator(rule, value, done) {
        const length = Array.from((value || '').trim()).length;
        done(length > 0 && length <= max ? undefined : new Error(`${label}须为 1 至 ${max} 个字符`));
      },
      trigger: 'blur'
    }
  ];
}

/** 弹出二次确认对话框。 */
export async function confirmAction(message) {
  try {
    await ElMessageBox.confirm(message, '确认操作', {
      type: 'warning',
      confirmButtonText: '确认',
      cancelButtonText: '取消'
    });
    return true;
  } catch {
    return false;
  }
}

/**
 * 防止重复提交/连点：校验表单、加锁执行任务，并在遇到 409/404 过期状态时触发刷新。
 */
export async function runGuarded(busyState, key, task, { form, onStale } = {}) {
  if (busyState[key]) {
    return;
  }
  busyState[key] = true;
  try {
    if (form && !(await form.validate())) {
      return;
    }
    await task();
  } catch (err) {
    const status = err?.response?.status;
    if (status === 409 || status === 404) {
      await onStale?.();
    }
  } finally {
    busyState[key] = false;
  }
}
