import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { isLoggedIn } from '@/utils/auth'

/**
 * 单页长滚动：所有区块都在 `/` 这一页里，导航靠 #hash 定位。
 * 旧的多页路径全部重定向到对应锚点，历史书签 / 文档里的链接仍然可用。
 * `/login` 为独立页面（meta.plain），不套侧栏 / 顶栏外壳，未登录访问其他页面会被重定向到这里。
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
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { plain: true },
  },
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

router.beforeEach((to) => {
  if (to.name === 'login') {
    // 已登录时访问登录页直接回工作台（切换账号走侧栏「退出登录」→ 清会话 → 回登录页）
    return isLoggedIn() ? { path: '/' } : true
  }
  if (!isLoggedIn()) {
    return { name: 'login', query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {} }
  }
  return true
})

export default router
