<script setup lang="ts">
import { onMounted, ref } from 'vue'
import http from '@/http'
import { scrollToSection } from '@/utils/handoff'

const version = ref('—')
const lastRefresh = ref('')

/** 记录本次数据刷新时间，页脚展示，方便确认当前看到的数据有多新 */
const stamp = (serverTime?: string) => {
  const now = serverTime
    ? serverTime.replace('T', ' ')
    : new Date().toLocaleString('zh-CN', { hour12: false })
  lastRefresh.value = now
  try {
    localStorage.setItem('aijob:lastRefresh', now)
  } catch {
    /* 隐私模式下忽略 */
  }
}

const loadMeta = async () => {
  try {
    const res: any = await http.get('/system/info')
    if (res?.code === 0) {
      version.value = res.data?.version || '—'
      stamp(res.data?.serverTime)
      return
    }
  } catch {
    /* 后端未启动时走本地时间兜底 */
  }
  try {
    const cached = localStorage.getItem('aijob:lastRefresh')
    if (cached) lastRefresh.value = cached
  } catch {
    /* ignore */
  }
}

onMounted(loadMeta)
</script>

<template>
  <footer class="app-footer">
    <div class="footer-inner">
      <span class="foot-item">
        <strong>数据版本</strong> v{{ version }}
      </span>
      <span class="foot-sep">·</span>
      <span class="foot-item">
        <strong>最后刷新</strong> {{ lastRefresh || '—' }}
      </span>
      <span class="foot-sep">·</span>
      <span class="foot-item muted">AI 智能求职工作台 · 课程项目</span>
      <a class="foot-link" href="#settings" @click.prevent="scrollToSection('settings')">系统自检</a>
    </div>
  </footer>
</template>

<style scoped>
.app-footer {
  border-top: 1px solid var(--line);
  background: var(--surface);
}

.footer-inner {
  max-width: 1240px;
  margin: 0 auto;
  padding: 14px 30px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12px;
  color: var(--muted);
}

.foot-item strong {
  color: #5a6b82;
  font-weight: 600;
}

.foot-item.muted {
  color: #9aa7b8;
}

.foot-sep {
  color: #c9d4e3;
}

.foot-link {
  margin-left: auto;
  color: var(--brand);
  text-decoration: none;
  cursor: pointer;
}

.foot-link:hover {
  text-decoration: underline;
}

@media (max-width: 1080px) {
  .footer-inner {
    padding: 14px 22px;
  }
}

@media (max-width: 720px) {
  .footer-inner {
    padding: 14px 16px;
  }
}
</style>
