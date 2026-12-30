import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

/**
 * 单页长滚动：所有区块都在 `/` 这一页里，导航靠 #hash 定位。
 * 旧的多页路径全部重定向到对应锚点，历史书签 / 文档里的链接仍然可用。
 */
const LEGACY_ANCHORS: Record<string, string> = {
  '/ai-resume': 'resume',
  '/ai-match': 'match',
  '/skill-gap': 'skill-gap',
  '/jd-library': 'jd-library',
  '/ai-career': 'career',
  '/ai-interview': 'interview',
  '/app-track': 'app-track',
  '/ai-dashboard': 'dashboard',
  '/analytics': 'analytics',
  '/prompt-lab': 'ops',
  '/llm-monitor': 'ops',
  '/settings': 'settings',
}

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'workbench',
    component: () => import('@/views/WorkbenchView.vue'),
  },
  ...Object.entries(LEGACY_ANCHORS).map(
    ([path, id]): RouteRecordRaw => ({
      path,
      redirect: (to) => ({ path: '/', hash: `#${id}`, query: to.query }),
    }),
  ),
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior(to) {
    if (to.hash) {
      const narrow = typeof window !== 'undefined' && window.matchMedia('(max-width: 1080px)').matches
      return { el: to.hash, top: narrow ? 72 : 12, behavior: 'smooth' }
    }
    return { top: 0 }
  },
})

export default router
