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
      <router-link to="/settings" class="foot-link">设置与自检</router-link>
    </div>
  </footer>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/http'

const route = useRoute()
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
watch(() => route.fullPath, loadMeta)
</script>

<style scoped>
.app-footer {
  border-top: 1px solid var(--line);
  background: #fff;
}

.footer-inner {
  max-width: 1180px;
  margin: 0 auto;
  padding: 14px 20px;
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
}
</style>
