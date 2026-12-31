<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { SECTIONS } from '@/nav'
import { activeSection, scrollToSection } from '@/utils/handoff'
import http from '@/http'
import { authState, clearSession, setGuestQuota } from '@/utils/auth'
import PasswordDialog from '@/components/PasswordDialog.vue'

const router = useRouter()
const isGuest = computed(() => authState.user?.role === 'guest')
const avatarText = computed(() => (authState.user?.username || '访').slice(0, 1).toUpperCase())
const pwVisible = ref(false)
const needPassword = computed(() => !isGuest.value && authState.user?.hasPassword === false)

const version = ref('')
const navRef = ref<HTMLElement>()
const indicatorTop = ref(0)
const indicatorHeight = ref(0)
const indicatorReady = ref(false)

/** 高亮底色做成一块会滑动的指示条，切换区块时是"移动"而不是"跳变" */
const measureIndicator = () => {
  requestAnimationFrame(() => {
    const el = navRef.value?.querySelector<HTMLElement>('.rail-item.active')
    if (!el) return
    // 布局尚未完成时 offsetHeight 会是 0，保留上一次位置，不要下发一个塌掉的指示条
    const height = el.offsetHeight
    if (!height) return
    indicatorTop.value = el.offsetTop
    indicatorHeight.value = height
    indicatorReady.value = true
  })
}

watch(activeSection, async () => {
  await nextTick()
  measureIndicator()
})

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

const onResize = () => {
  measureIndicator()
  onScroll()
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

/** 刷新当前身份与访客剩余配额（跨刷新、多标签页后保持准确） */
const refreshMe = async () => {
  try {
    const res: any = await http.get('/auth/me')
    if (res?.code === 0 && res.data?.user) {
      authState.user = res.data.user
      if (res.data.guestQuota) setGuestQuota(res.data.guestQuota)
    }
  } catch {
    /* 401 由 http 拦截器统一跳回登录页 */
  }
}

const logout = async () => {
  try {
    await ElMessageBox.confirm('退出后需要重新登录，访客体验剩余次数不会保留。', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await http.post('/auth/logout', {})
  } catch {
    /* 无状态 JWT，登出接口失败也照常清理本地会话 */
  }
  clearSession()
  router.replace({ name: 'login' })
}

let settleTimer: number | undefined

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('resize', onResize)
  // 区块内容是异步挂载的，等布局稳定后再算一次高亮
  requestAnimationFrame(updateActive)
  settleTimer = window.setTimeout(updateActive, 500)
  nextTick(() => {
    measureIndicator()
    window.setTimeout(measureIndicator, 300)
  })
  loadVersion()
  refreshMe()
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

    <nav ref="navRef" class="rail-nav" aria-label="区块导航">
      <span
        class="rail-indicator"
        :class="{ ready: indicatorReady }"
        :style="{ transform: `translateY(${indicatorTop}px)`, height: `${indicatorHeight}px` }"
        aria-hidden="true"
      />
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
      <div class="rail-user">
        <div class="rail-avatar">{{ avatarText }}</div>
        <div class="rail-user-meta">
          <strong>{{ authState.user?.username || '未登录' }}</strong>
          <span v-if="isGuest">访客 · 今日 AI 剩余 {{ authState.guestQuota?.remaining ?? 0 }} 次</span>
          <span v-else-if="needPassword" class="pw-warn">未设密码 · 仅验证码登录</span>
          <span v-else>{{ authState.user?.roleLabel || '已登录' }}</span>
        </div>
        <div class="rail-user-actions">
          <button v-if="!isGuest" type="button" class="rail-logout" @click="pwVisible = true">
            {{ needPassword ? '设密码' : '改密码' }}
          </button>
          <button type="button" class="rail-logout" title="退出登录" @click="logout">退出</button>
        </div>
      </div>
      <PasswordDialog v-model="pwVisible" />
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
  position: relative;
  margin-top: 22px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.rail-indicator {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  border-radius: 8px;
  background: var(--brand-soft);
  box-shadow: inset 2px 0 0 var(--brand);
  opacity: 0;
  pointer-events: none;
  transition:
    transform 0.32s cubic-bezier(0.22, 1, 0.36, 1),
    height 0.28s ease,
    opacity 0.2s;
}

.rail-indicator.ready {
  opacity: 1;
}

.rail-cap {
  padding: 0 10px 8px;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.12em;
  color: #a9b1bd;
}

.rail-item {
  position: relative;
  z-index: 1;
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

.rail-item.active:hover {
  background: transparent;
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


.rail-user {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 8px 10px;
  margin-bottom: 6px;
  border-radius: 10px;
  background: #f7f8fa;
}

.rail-avatar {
  flex: 0 0 28px;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #165dff 0%, #0b3ec4 100%);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}

.rail-user-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.rail-user-meta strong {
  font-size: 12.5px;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rail-user-meta span {
  font-size: 10.5px;
  color: var(--muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rail-logout {
  flex: 0 0 auto;
  padding: 3px 7px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--muted);
  font-family: inherit;
  font-size: 11px;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.rail-logout:hover {
  background: #ffece8;
  color: #d4380d;
}

.rail-user-actions {
  display: flex;
  flex-direction: column;
  gap: 2px;
  align-items: stretch;
}

.pw-warn {
  color: #d46b08 !important;
}

.rail-user-actions .rail-logout:hover {
  background: var(--fill-soft, #f0f2f5);
  color: var(--ink, #1f2329);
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
