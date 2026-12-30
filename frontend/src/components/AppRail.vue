<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { SECTIONS } from '@/nav'
import { activeSection, scrollToSection } from '@/utils/handoff'
import http from '@/http'

const version = ref('')

/** 滚动高亮：找最后一个越过探测线的区块 */
const updateActive = () => {
  const probe = Math.min(window.innerHeight * 0.3, 280)
  let current = SECTIONS[0].id
  for (const item of SECTIONS) {
    const el = document.getElementById(item.id)
    if (el && el.getBoundingClientRect().top <= probe) current = item.id
  }
  activeSection.value = current
}

let ticking = false
const onScroll = () => {
  if (ticking) return
  ticking = true
  requestAnimationFrame(() => {
    ticking = false
    updateActive()
  })
}

const jump = (id: string) => {
  activeSection.value = id
  scrollToSection(id)
}

const loadVersion = async () => {
  try {
    const res: any = await http.get('/system/info')
    if (res?.code === 0) version.value = res.data?.version || ''
  } catch {
    /* 后端未启动时侧栏不显示版本号 */
  }
}

let settleTimer: number | undefined

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('resize', onScroll)
  // 区块内容是异步挂载的，等布局稳定后再算一次高亮
  requestAnimationFrame(updateActive)
  settleTimer = window.setTimeout(updateActive, 500)
  loadVersion()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('resize', onScroll)
  if (settleTimer) window.clearTimeout(settleTimer)
})
</script>

<template>
  <aside class="rail">
    <div class="brand">
      <div class="brand-mark">AI</div>
      <div class="brand-text">
        <strong>智能求职工作台</strong>
        <span>AI Job Workbench</span>
      </div>
    </div>

    <nav class="rail-nav" aria-label="区块导航">
      <div class="rail-cap">工作流区块</div>
      <button
        v-for="item in SECTIONS"
        :key="item.id"
        type="button"
        class="rail-item"
        :class="{ active: activeSection === item.id }"
        @click="jump(item.id)"
      >
        <span class="rail-num">{{ item.num }}</span>
        <span class="rail-label">{{ item.label }}</span>
        <span v-if="item.wf" class="rail-wf">{{ item.wf }}</span>
      </button>
    </nav>

    <div class="rail-foot">
      <button type="button" class="rail-foot-link" @click="jump('settings')">
        <span class="dot" />
        <span>系统自检</span>
        <span class="rail-foot-ver">{{ version ? 'v' + version : '本地版' }}</span>
      </button>
      <div class="rail-foot-note">一页到底 · 锚点定位</div>
    </div>
  </aside>
</template>

<style scoped>
.rail {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow-y: auto;
  padding: 22px 10px 16px;
  background: var(--surface);
  border-right: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 8px;
}

.brand-mark {
  flex: 0 0 34px;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: linear-gradient(135deg, #165dff 0%, #0b3ec4 100%);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.4px;
  display: grid;
  place-items: center;
  box-shadow: 0 2px 6px rgba(22, 93, 255, 0.28);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
  min-width: 0;
}

.brand-text strong {
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
  letter-spacing: 0.01em;
}

.brand-text span {
  font-size: 10.5px;
  color: var(--muted);
  letter-spacing: 0.04em;
}

.rail-nav {
  margin-top: 22px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.rail-cap {
  padding: 0 10px 8px;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.12em;
  color: #a9b1bd;
}

.rail-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--ink-2);
  font-family: inherit;
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.rail-item:hover {
  background: #f2f3f5;
}

.rail-num {
  flex: 0 0 16px;
  font-size: 11px;
  font-weight: 600;
  color: #a9b1bd;
  font-variant-numeric: tabular-nums;
}

.rail-label {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rail-wf {
  flex-shrink: 0;
  padding: 0 5px;
  height: 16px;
  line-height: 16px;
  border-radius: 4px;
  border: 1px solid var(--line);
  font-size: 10px;
  font-weight: 600;
  color: var(--muted);
  letter-spacing: 0.02em;
}

.rail-item.active {
  background: var(--brand-soft);
  color: var(--brand);
  font-weight: 600;
}

.rail-item.active .rail-num {
  color: var(--brand);
}

.rail-item.active .rail-wf {
  border-color: rgba(22, 93, 255, 0.35);
  color: var(--brand);
}

.rail-foot {
  margin-top: auto;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
}

.rail-foot-link {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: #f7f8fa;
  color: var(--ink-2);
  font-family: inherit;
  font-size: 12.5px;
  cursor: pointer;
  transition: background 0.15s;
}

.rail-foot-link:hover {
  background: var(--brand-soft);
  color: var(--brand);
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #23a55a;
  box-shadow: 0 0 0 3px rgba(35, 165, 90, 0.14);
}

.rail-foot-ver {
  margin-left: auto;
  font-size: 11px;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
}

.rail-foot-note {
  padding: 10px 10px 0;
  font-size: 10.5px;
  color: #a9b1bd;
  letter-spacing: 0.04em;
}
</style>
