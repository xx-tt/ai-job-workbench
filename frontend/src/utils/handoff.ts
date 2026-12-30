import { reactive, ref } from 'vue'
import { prefersReducedMotion } from '@/directives/motion'

/**
 * 单页工作台的跨区块协作：
 *  - activeSection：滚动到哪个区块（侧栏高亮 / 助手页面上下文用）
 *  - handoff：JD 库 → 匹配 / 面试、匹配 → 面试 的带参跳转（原先是 query 参数）
 */
export const activeSection = ref('resume')

export const handoff = reactive({
  match: { jd: '', title: '', seq: 0 },
  interview: { jd: '', resumeId: 0, seq: 0 },
})

/** 跳转后的落点反馈：目标区块短暂高亮，让"点了之后滚到哪"有明确着落 */
const targetTimers = new WeakMap<HTMLElement, number>()
const flashTarget = (el: HTMLElement) => {
  if (prefersReducedMotion()) return
  el.classList.remove('is-target')
  // 强制重排，连续点同一区块时动画也能重新播放
  void el.offsetWidth
  el.classList.add('is-target')
  const old = targetTimers.get(el)
  if (old) window.clearTimeout(old)
  targetTimers.set(el, window.setTimeout(() => el.classList.remove('is-target'), 1400))
}

/** 平滑滚到某个区块，并把地址栏 hash 换成锚点（可直接分享 /#match） */
export function scrollToSection(id: string) {
  if (!id) return
  const el = document.getElementById(id)
  if (!el) return
  el.scrollIntoView({ behavior: prefersReducedMotion() ? 'auto' : 'smooth', block: 'start' })
  history.replaceState(null, '', `#${id}`)
  flashTarget(el)
}

/** 带着 JD 正文跳到岗位匹配区块 */
export function sendToMatch(jd: string, title = '') {
  handoff.match.jd = jd || ''
  handoff.match.title = title
  handoff.match.seq += 1
  scrollToSection('match')
}

/** 带着 JD 正文（与可选简历）跳到模拟面试区块 */
export function sendToInterview(jd: string, resumeId = 0) {
  handoff.interview.jd = jd || ''
  handoff.interview.resumeId = resumeId
  handoff.interview.seq += 1
  scrollToSection('interview')
}
