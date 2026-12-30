import type { Directive } from 'vue'

/**
 * 一组轻量的动效指令：
 *  - v-reveal：元素进入视口时淡入上移，可传 stagger 延迟（ms）
 *  - v-count：数值变化时用 rAF 递增到目标值，而不是硬跳
 * 都遵循 prefers-reduced-motion，用户关掉动效时直接显示终态。
 */
export const prefersReducedMotion = () =>
  typeof window !== 'undefined' &&
  !!window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

/* ---------------- v-reveal ---------------- */

let observer: IntersectionObserver | null = null

const getObserver = () => {
  if (observer) return observer
  if (typeof IntersectionObserver === 'undefined') return null
  observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        ;(entry.target as HTMLElement).classList.add('is-revealed')
        observer?.unobserve(entry.target)
      }
    },
    // 略微提前触发，避免滚动到跟前才突然出现；threshold 取极小值兼容超高区块
    { rootMargin: '0px 0px -6% 0px', threshold: 0.01 },
  )
  return observer
}

export const vReveal: Directive<HTMLElement, number | undefined> = {
  mounted(el, binding) {
    if (prefersReducedMotion()) return
    // 只有指令确实挂载过才隐藏内容，JS 异常时不会白屏
    el.classList.add('reveal-init')
    const delay = Number(binding.value || 0)
    if (delay > 0) el.style.setProperty('--reveal-delay', `${delay}ms`)

    // 首屏元素直接放行，不必等 IO 的首帧回调
    const rect = el.getBoundingClientRect()
    if (rect.top < window.innerHeight * 0.94 && rect.bottom > 0) {
      requestAnimationFrame(() => el.classList.add('is-revealed'))
      return
    }

    const io = getObserver()
    if (io) io.observe(el)
    else el.classList.add('is-revealed')
  },
  unmounted(el) {
    observer?.unobserve(el)
  },
}

/**
 * 滚动兜底：IntersectionObserver 在后台标签页、无头渲染等场景可能被节流，
 * 滚动探测里补一次"已进入视口却仍未显示"的检查，保证内容不会因为动效而消失。
 */
export const settleReveals = () => {
  const limit = window.innerHeight * 0.94
  for (const el of document.querySelectorAll<HTMLElement>('.reveal-init:not(.is-revealed)')) {
    const rect = el.getBoundingClientRect()
    if (rect.top < limit && rect.bottom > 0) el.classList.add('is-revealed')
  }
}

/* ---------------- v-count ---------------- */

const rafMap = new WeakMap<HTMLElement, number>()
const currentMap = new WeakMap<HTMLElement, number>()

const format = (value: number, decimals: number) =>
  decimals > 0 ? value.toFixed(decimals) : Math.round(value).toLocaleString('zh-CN')

const renderCount = (el: HTMLElement, value: unknown) => {
  const previous = rafMap.get(el)
  if (previous) cancelAnimationFrame(previous)

  const raw = Number(value)
  if (!Number.isFinite(raw) || value === null || value === undefined || value === '') {
    el.textContent = '—'
    return
  }
  const decimals = Number.isInteger(raw) ? 0 : 1
  const from = currentMap.get(el) ?? 0
  const to = raw

  if (prefersReducedMotion() || from === to) {
    currentMap.set(el, to)
    el.textContent = format(to, decimals)
    return
  }

  const duration = 720
  const start = performance.now()
  const tick = (now: number) => {
    const p = Math.min((now - start) / duration, 1)
    // easeOutCubic：起步快、收尾稳，数字不会"飘"
    const eased = 1 - Math.pow(1 - p, 3)
    const v = from + (to - from) * eased
    currentMap.set(el, v)
    el.textContent = format(v, decimals)
    if (p < 1) rafMap.set(el, requestAnimationFrame(tick))
    else {
      rafMap.delete(el)
      currentMap.set(el, to)
      el.textContent = format(to, decimals)
    }
  }
  rafMap.set(el, requestAnimationFrame(tick))
}

export const vCount: Directive<HTMLElement, number | string | undefined> = {
  mounted(el, binding) {
    renderCount(el, binding.value)
  },
  updated(el, binding) {
    if (binding.value !== binding.oldValue) renderCount(el, binding.value)
  },
  unmounted(el) {
    const id = rafMap.get(el)
    if (id) cancelAnimationFrame(id)
  },
}
