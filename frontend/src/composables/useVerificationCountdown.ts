import { onBeforeUnmount, ref } from 'vue'

export function useVerificationCountdown<T extends string>(keys: readonly T[]) {
  const sendLoading = ref(
    Object.fromEntries(keys.map((key) => [key, false])) as Record<T, boolean>,
  )
  const countdowns = ref(
    Object.fromEntries(keys.map((key) => [key, 0])) as Record<T, number>,
  )

  const timer = window.setInterval(() => {
    keys.forEach((key) => {
      if (countdowns.value[key] > 0) {
        countdowns.value[key] -= 1
      }
    })
  }, 1000)

  onBeforeUnmount(() => {
    window.clearInterval(timer)
  })

  function start(key: T, seconds = 60) {
    countdowns.value[key] = seconds
  }

  function reset() {
    keys.forEach((key) => {
      countdowns.value[key] = 0
      sendLoading.value[key] = false
    })
  }

  return {
    sendLoading,
    countdowns,
    start,
    reset,
  }
}
