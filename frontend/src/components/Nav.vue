<template>
  <header class="topbar">
    <div class="topbar-inner">
      <div class="brand">
        <div class="brand-mark">AI</div>
        <div class="brand-text">
          <strong>智能求职工作台</strong>
          <span>AI Job Workbench · 课程项目</span>
        </div>
      </div>

      <!-- 宽屏：完整水平菜单 -->
      <el-menu
        v-if="!narrow"
        mode="horizontal"
        :ellipsis="false"
        :default-active="activeIndex"
        class="nav-menu"
        @select="handleSelect"
      >
        <el-menu-item v-for="item in mainMenus" :key="item.path" :index="item.path">
          {{ item.title }}
        </el-menu-item>
        <el-sub-menu index="tools">
          <template #title>更多工具</template>
          <el-menu-item v-for="item in toolMenus" :key="item.path" :index="item.path">
            {{ item.title }}
          </el-menu-item>
        </el-sub-menu>
      </el-menu>

      <!-- 窄屏：收成一个「菜单」按钮 + 抽屉 -->
      <div v-else class="narrow-actions">
        <span class="current-page">{{ currentTitle }}</span>
        <el-button size="small" @click="drawerVisible = true">菜单</el-button>
      </div>
    </div>

    <el-drawer v-model="drawerVisible" direction="rtl" size="248px" :with-header="true" title="全部功能">
      <div class="drawer-group">主要功能</div>
      <div
        v-for="item in mainMenus"
        :key="item.path"
        class="drawer-item"
        :class="{ active: activeIndex === item.path }"
        @click="go(item.path)"
      >
        {{ item.title }}
      </div>
      <div class="drawer-group">更多工具</div>
      <div
        v-for="item in toolMenus"
        :key="item.path"
        class="drawer-item"
        :class="{ active: activeIndex === item.path }"
        @click="go(item.path)"
      >
        {{ item.title }}
      </div>
    </el-drawer>
  </header>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const mainMenus = [
  { path: '/ai-resume', title: 'AI 简历解析' },
  { path: '/ai-match', title: 'AI 岗位匹配' },
  { path: '/ai-career', title: 'AI 岗位推荐' },
  { path: '/ai-interview', title: 'AI 模拟面试' },
  { path: '/ai-dashboard', title: 'AI 求职看板' },
]

const toolMenus = [
  { path: '/app-track', title: '投递追踪' },
  { path: '/jd-library', title: 'JD 库' },
  { path: '/skill-gap', title: '技能缺口' },
  { path: '/analytics', title: '数据分析' },
  { path: '/prompt-lab', title: 'Prompt 评测台' },
  { path: '/llm-monitor', title: 'AI 调用监控' },
  { path: '/settings', title: '设置与自检' },
]

const activeIndex = computed(() => route.path)
const currentTitle = computed(
  () =>
    [...mainMenus, ...toolMenus].find((item) => item.path === route.path)?.title || '智能求职工作台',
)

/** 1180 以下菜单会挤成一团，收成抽屉 */
const narrow = ref(false)
const drawerVisible = ref(false)
const MQ = '(max-width: 1180px)'
let mql: MediaQueryList | null = null

const syncNarrow = (event?: MediaQueryListEvent) => {
  narrow.value = event ? event.matches : !!mql?.matches
  if (!narrow.value) drawerVisible.value = false
}

const handleSelect = (index: string) => {
  if (index === 'tools') return
  router.push(index)
}

const go = (path: string) => {
  drawerVisible.value = false
  router.push(path)
}

onMounted(() => {
  mql = window.matchMedia(MQ)
  syncNarrow()
  mql.addEventListener('change', syncNarrow)
})

onBeforeUnmount(() => {
  mql?.removeEventListener('change', syncNarrow)
})
</script>

<style scoped>
.topbar {
  background: #fff;
  border-bottom: 1px solid var(--line);
  position: sticky;
  top: 0;
  z-index: 20;
}

.topbar-inner {
  max-width: 1180px;
  margin: 0 auto;
  padding: 0 20px;
  height: 62px;
  display: flex;
  align-items: center;
  gap: 20px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.brand-mark {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #1668dc, #0f3f92);
  color: #fff;
  font-weight: 700;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  letter-spacing: 0.5px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text strong {
  font-size: 15px;
}

.brand-text span {
  font-size: 11px;
  color: var(--muted);
}

.nav-menu {
  border-bottom: none;
  flex: 1;
  min-width: 0;
}

.nav-menu :deep(.el-menu-item),
.nav-menu :deep(.el-sub-menu__title) {
  font-size: 14px;
  padding: 0 12px;
}

/* 水平菜单里「更多工具」的展开箭头会压在文字上，单独留出右侧空位并固定箭头位置 */
.nav-menu :deep(.el-sub-menu__title) {
  padding-right: 30px;
}

.nav-menu :deep(.el-sub-menu__icon-arrow) {
  position: absolute;
  right: 10px;
  top: 50%;
  margin: 0;
  transform: translateY(-50%);
  font-size: 12px;
  line-height: 1;
}

.narrow-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 10px;
}

.current-page {
  font-size: 12.5px;
  color: var(--brand);
  font-weight: 600;
}

.drawer-group {
  margin: 12px 0 6px;
  font-size: 11.5px;
  color: var(--muted);
  letter-spacing: 0.5px;
}

.drawer-group:first-child {
  margin-top: 0;
}

.drawer-item {
  padding: 10px 12px;
  border-radius: 8px;
  font-size: 13.5px;
  color: var(--ink);
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.drawer-item:hover {
  background: #f4f8fe;
}

.drawer-item.active {
  background: #eef4ff;
  color: var(--brand);
  font-weight: 600;
}
</style>
