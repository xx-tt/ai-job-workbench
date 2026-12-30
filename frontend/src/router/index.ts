import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/ai-resume' },
    {
      path: '/ai-resume',
      name: 'aiResume',
      component: () => import('@/views/AiResumeView.vue'),
    },
    {
      path: '/ai-match',
      name: 'aiMatch',
      component: () => import('@/views/AiMatchView.vue'),
    },
    {
      path: '/ai-interview',
      name: 'aiInterview',
      component: () => import('@/views/AiInterviewView.vue'),
    },
    {
      path: '/ai-career',
      name: 'aiCareer',
      component: () => import('@/views/AiCareerView.vue'),
    },
    {
      path: '/ai-dashboard',
      name: 'aiDashboard',
      component: () => import('@/views/AiDashboardView.vue'),
    },
    {
      path: '/app-track',
      name: 'appTrack',
      component: () => import('@/views/ApplicationBoardView.vue'),
    },
    {
      path: '/jd-library',
      name: 'jdLibrary',
      component: () => import('@/views/JdLibraryView.vue'),
    },
    {
      path: '/skill-gap',
      name: 'skillGap',
      component: () => import('@/views/SkillGapView.vue'),
    },
    {
      path: '/analytics',
      name: 'analytics',
      component: () => import('@/views/AnalyticsView.vue'),
    },
    {
      path: '/prompt-lab',
      name: 'promptLab',
      component: () => import('@/views/PromptLabView.vue'),
    },
    {
      path: '/llm-monitor',
      name: 'llmMonitor',
      component: () => import('@/views/LlmMonitorView.vue'),
    },
    {
      path: '/settings',
      name: 'settings',
      component: () => import('@/views/SettingsView.vue'),
    },
  ],
})

export default router
