<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { SECTIONS } from '@/nav'
import { activeSection, scrollToSection } from '@/utils/handoff'
import http from '@/http'
import { authState, clearSession } from '@/utils/auth'

const router = useRouter()
const isGuest = computed(() => authState.user?.role === 'guest')
const accountLabel = computed(() => authState.user?.username || '未登录')

const logout = async () => {
  try {
    await http.post('/auth/logout', {})
  } catch {
    /* 忽略网络错误，照常清理本地会话 */
  }
  clearSession()
  router.replace({ name: 'login' })
}

const open = ref(false)

const jump = (id: string) => {
  open.value = false
  activeSection.value = id
  scrollToSection(id)
}
</script>

<template>
  <header class="topbar">
    <div class="brand">
      <div class="brand-mark">AI</div>
      <div class="brand-text">
        <strong>智能求职工作台</strong>
        <span>AI Job Workbench</span>
      </div>
    </div>
    <div class="topbar-actions">
      <button type="button" class="account-btn" :title="isGuest ? '访客体验' : accountLabel" @click="logout">
        <span class="account-name">{{ accountLabel }}</span>
        <span class="account-action">退出</span>
      </button>
      <button type="button" class="toc-btn" @click="open = true">
        <span>目录</span>
        <i />
      </button>
    </div>

    <el-drawer v-model="open" direction="rtl" size="272px" title="工作流区块">
      <div class="toc">
        <button
          v-for="(item, index) in SECTIONS"
          :key="item.id"
          type="button"
          class="toc-item"
          :class="{ active: activeSection === item.id }"
          :style="{ animationDelay: `${index * 26}ms` }"
          @click="jump(item.id)"
        >
          <span class="toc-num">{{ item.num }}</span>
          <span class="toc-label">{{ item.label }}</span>
          <span v-if="item.wf" class="toc-wf">{{ item.wf }}</span>
        </button>
      </div>
    </el-drawer>
  </header>
</template>

<style scoped>
.topbar {
  display: none;
  position: sticky;
  top: 0;
  z-index: 30;
  height: 56px;
  padding: 0 16px;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: saturate(180%) blur(10px);
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
}

.brand-mark {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: linear-gradient(135deg, #165dff 0%, #0b3ec4 100%);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text strong {
  font-size: 13.5px;
  color: var(--ink);
}

.brand-text span {
  font-size: 10px;
  color: var(--muted);
  letter-spacing: 0.03em;
}


.topbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.account-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 140px;
  padding: 6px 9px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--surface);
  color: var(--ink-2);
  font-family: inherit;
  font-size: 11.5px;
  cursor: pointer;
}

.account-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-action {
  color: var(--muted);
  flex: 0 0 auto;
}

@media (max-width: 380px) {
  .account-action {
    display: none;
  }
}

.toc-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--surface);
  color: var(--ink-2);
  font-family: inherit;
  font-size: 12.5px;
  cursor: pointer;
}

.toc-btn i {
  display: block;
  width: 12px;
  height: 1px;
  background: currentColor;
  box-shadow: 0 -4px 0 currentColor, 0 4px 0 currentColor;
}

.toc-btn:active {
  transform: scale(0.97);
}

.toc {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.toc-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--ink-2);
  font-family: inherit;
  font-size: 13.5px;
  text-align: left;
  cursor: pointer;
  animation: toc-in 0.32s cubic-bezier(0.22, 1, 0.36, 1) both;
}

.toc-item:hover {
  background: #f2f3f5;
}

@keyframes toc-in {
  from {
    opacity: 0;
    transform: translateX(14px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.toc-item.active {
  background: var(--brand-soft);
  color: var(--brand);
  font-weight: 600;
}

.toc-num {
  font-size: 11.5px;
  color: #a9b1bd;
  font-variant-numeric: tabular-nums;
}

.toc-item.active .toc-num {
  color: var(--brand);
}

.toc-label {
  flex: 1;
}

.toc-wf {
  padding: 0 5px;
  height: 16px;
  line-height: 16px;
  border-radius: 4px;
  border: 1px solid var(--line);
  font-size: 10px;
  color: var(--muted);
}

@media (max-width: 1080px) {
  .topbar {
    display: flex;
  }
}
</style>
