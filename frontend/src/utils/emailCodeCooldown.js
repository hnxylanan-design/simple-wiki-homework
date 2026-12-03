import { ref, watch } from 'vue';

export function useEmailCodeCooldown() {
  const deadline = ref(0);
  const remaining = ref(0);

  watch(deadline, (until, _, onCleanup) => {
    function tick() {
      remaining.value = Math.max(0, Math.ceil((until - Date.now()) / 1000));
    }
    tick();
    if (!remaining.value) return;
    const timer = setInterval(() => {
      tick();
      if (!remaining.value) clearInterval(timer);
    }, 1000);
    onCleanup(() => clearInterval(timer));
  }, { flush: 'sync' });

  return {
    remaining,
    start(seconds) {
      deadline.value = Date.now() + seconds * 1000;
    }
  };
}
