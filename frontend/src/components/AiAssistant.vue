<template>
  <div v-if="mounted" ref="rootRef" class="ai-assistant">
    <!-- 悬浮球 -->
    <button class="fab" :class="{ active: open }" @click="toggle">
      <span class="fab-logo">AI</span>
      <span class="fab-text">助手</span>
    </button>

    <!-- 对话抽屉 -->
    <transition name="slide">
      <div v-if="open" class="panel">
        <div class="panel-head">
          <div>
            <div class="panel-title">AI 求职助手</div>
            <div class="panel-sub">{{ pageName }} · 扣子智能体{{ streamMode ? ' · SSE 流式' : '' }}</div>
          </div>
          <div class="head-actions">
            <el-tooltip content="切换 SSE 流式 / 轮询模式" placement="left">
              <el-switch v-model="streamMode" size="small" :disabled="!streamEnabled" />
            </el-tooltip>
            <el-button link @click="open = false">收起</el-button>
          </div>
        </div>

        <div v-if="!configured" class="notice">
          智能体 ID 未配置：在 application.yml 填 <code>coze.api.bot-id</code> 并重启后端即可对话。
        </div>

        <div ref="scrollBox" class="panel-body">
          <div v-for="(item, index) in messages" :key="index" :class="['msg', item.role]">
            <div class="bubble">{{ item.content }}</div>
          </div>
          <div v-if="sending" class="msg assistant">
            <div class="bubble loading">正在思考…</div>
          </div>
        </div>

        <div v-if="messages.length <= 1" class="quick">
          <span
            v-for="q in quickQuestions"
            :key="q"
            class="quick-item"
            @click="ask(q)"
          >{{ q }}</span>
        </div>

        <div class="panel-foot">
          <el-input
            v-model="draft"
            type="textarea"
            :rows="2"
            resize="none"
            placeholder="问点什么，比如：匹配分 75 算好吗？"
            @keydown.enter.exact.prevent="send"
          />
          <div class="foot-row">
            <span class="hint">Enter 发送 · Shift+Enter 换行</span>
            <el-button type="primary" size="small" :loading="sending" @click="send">发送</el-button>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/http'

interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
}

const route = useRoute()
const mounted = ref(false)
const configured = ref(true)
const streamEnabled = ref(true)
const streamMode = ref(true)
const open = ref(false)
const rootRef = ref<HTMLElement>()
const sending = ref(false)
const draft = ref('')
const messages = ref<ChatMessage[]>([
  {
    role: 'assistant',
    content:
      '我是你的求职助手。想看分数怎么算、简历怎么改更贴合岗位、面试题为什么这么问，直接问我。',
  },
])
const conversationId = ref<string>()
const scrollBox = ref<HTMLElement>()

const quickQuestions = [
  '匹配分 75 分算好吗？',
  '面试总分是怎么算的？',
  '简历怎么写更容易匹配上？',
]

const pageName = computed(() => {
  const map: Record<string, string> = {
    '/ai-resume': 'AI 简历解析',
    '/ai-match': 'AI 岗位匹配',
    '/ai-career': 'AI 岗位推荐',
    '/ai-interview': 'AI 模拟面试',
    '/ai-dashboard': 'AI 求职看板',
  }
  return map[route.path] || 'AI 智能求职工作台'
})

/** 页面上下文：告诉助手用户当前在哪一页，回答更贴场景 */
const pageContext = computed(() => `${pageName.value}（路由 ${route.path}）`)

const toggle = () => {
  open.value = !open.value
  if (open.value) scrollToBottom()
}

const scrollToBottom = () => {
  nextTick(() => {
    const box = scrollBox.value
    if (box) box.scrollTop = box.scrollHeight
  })
}

watch(messages, scrollToBottom, { deep: true })

const ask = (text: string) => {
  draft.value = text
  send()
}

const send = async () => {
  const text = draft.value.trim()
  if (!text || sending.value) return
  messages.value.push({ role: 'user', content: text })
  draft.value = ''
  sending.value = true
  try {
    if (streamMode.value && streamEnabled.value) {
      await sendStream(text)
      return
    }
    const res: any = await http.post('/assistant/chat', {
      message: text,
      conversationId: conversationId.value,
      context: pageContext.value,
    })
    if (res?.code !== 0) {
      messages.value.push({ role: 'assistant', content: res?.msg || '助手暂时不可用' })
      return
    }
    conversationId.value = res.data?.conversationId || conversationId.value
    messages.value.push({ role: 'assistant', content: res.data?.reply || '（没有收到回复）' })
  } catch (e: any) {
    messages.value.push({
      role: 'assistant',
      content: '连接助手失败，请确认后端已启动、智能体已发布到 API 渠道。',
    })
  } finally {
    sending.value = false
  }
}

/** SSE 流式对话：按行解析 event/data，逐块追加到气泡，降低首字延迟 */
const sendStream = async (text: string) => {
  const index = messages.value.push({ role: 'assistant', content: '' }) - 1
  const response = await fetch('/api/assistant/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      message: text,
      conversationId: conversationId.value,
      context: pageContext.value,
    }),
  })
  if (!response.ok || !response.body) {
    throw new Error('流式接口返回异常')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let eventName = ''
  let received = false

  const handleEvent = (name: string, rawData: string) => {
    if (!rawData.trim()) return
    let payload: any
    try {
      payload = JSON.parse(rawData)
    } catch {
      return
    }
    if (name === 'delta' && typeof payload.delta === 'string') {
      received = true
      messages.value[index].content += payload.delta
    } else if (name === 'done') {
      if (payload.conversationId) conversationId.value = payload.conversationId
    } else if (name === 'error') {
      throw new Error(payload.message || '流式对话失败')
    }
  }

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        handleEvent(eventName, line.slice(5).trim())
        eventName = ''
      }
    }
  }
  if (!received) {
    messages.value[index].content = '（没有收到流式回复，可关闭流式开关重试）'
  }
}

onMounted(async () => {
  mounted.value = true
  document.addEventListener('click', handleOutsideClick, true)
  document.addEventListener('keydown', handleEscClose)
  // 便于演示/截图：地址栏带 ?assistant=1 时自动展开对话窗
  if (window.location.search.includes('assistant=1')) {
    open.value = true
  }
  try {
    const res: any = await http.get('/assistant/status')
    configured.value = res?.code === 0 ? !!res.data?.enabled : false
    streamEnabled.value = res?.code === 0 ? !!res.data?.streamEnabled : false
  } catch {
    configured.value = false
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleOutsideClick, true)
  document.removeEventListener('keydown', handleEscClose)
})

/** 点击面板/悬浮球以外的地方自动收起 */
const handleOutsideClick = (event: MouseEvent) => {
  if (!open.value) return
  const root = rootRef.value
  if (root && !root.contains(event.target as Node)) {
    open.value = false
  }
}

/** Esc 也能收起 */
const handleEscClose = (event: KeyboardEvent) => {
  if (event.key === 'Escape' && open.value) {
    open.value = false
  }
}
</script>

<style scoped>
.ai-assistant {
  position: fixed;
  right: 28px;
  bottom: 28px;
  z-index: 2000;
}

.fab {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  border: none;
  cursor: pointer;
  background: linear-gradient(135deg, #1668dc, #3d8bfd);
  color: #fff;
  box-shadow: 0 8px 22px rgba(22, 104, 220, 0.35);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.fab:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(22, 104, 220, 0.45);
}

.fab.active {
  background: linear-gradient(135deg, #0f4fb3, #1668dc);
}

.fab-logo {
  font-size: 15px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.fab-text {
  font-size: 10.5px;
  opacity: 0.9;
}

.panel {
  position: absolute;
  right: 0;
  bottom: 78px;
  width: 372px;
  height: 540px;
  background: #fff;
  border: 1px solid #e3e9f2;
  border-radius: 14px;
  box-shadow: 0 18px 48px rgba(15, 33, 66, 0.18);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.panel-head {
  padding: 14px 16px;
  border-bottom: 1px solid #eef2f8;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.panel-title {
  font-size: 14.5px;
  font-weight: 700;
  color: #1d2a3a;
}

.panel-sub {
  font-size: 11.5px;
  color: #8a95a5;
  margin-top: 2px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.panel-body {
  flex: 1;
  padding: 14px 16px;
  overflow-y: auto;
  background: #f7f9fc;
}

.msg {
  display: flex;
  margin-bottom: 12px;
}

.msg.user {
  justify-content: flex-end;
}

.bubble {
  max-width: 84%;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 12.8px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
  background: #fff;
  border: 1px solid #e6ecf5;
  color: #25303f;
}

.msg.user .bubble {
  background: #1668dc;
  border-color: #1668dc;
  color: #fff;
}

.bubble.loading {
  color: #8a95a5;
  font-style: italic;
}

.quick {
  padding: 0 16px 10px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  background: #f7f9fc;
}

.notice {
  margin: 12px 16px 0;
  padding: 8px 10px;
  font-size: 11.5px;
  line-height: 1.6;
  color: #a8600a;
  background: #fff7e8;
  border: 1px solid #ffe0b2;
  border-radius: 8px;
}

.quick-item {
  font-size: 11.5px;
  padding: 5px 10px;
  border-radius: 20px;
  background: #eef4ff;
  color: #1668dc;
  cursor: pointer;
  border: 1px solid #d7e4fb;
}

.panel-foot {
  border-top: 1px solid #eef2f8;
  padding: 10px 14px 12px;
}

.foot-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}

.hint {
  font-size: 11px;
  color: #9aa4b2;
}

.slide-enter-active,
.slide-leave-active {
  transition: all 0.22s ease;
}

.slide-enter-from,
.slide-leave-to {
  opacity: 0;
  transform: translateY(12px);
}
</style>
