<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/http'
import { setSession } from '@/utils/auth'

type Mode = 'login' | 'register'
type AuthType = 'code' | 'password'

const route = useRoute()
const router = useRouter()

/** 页签：验证码登录（默认）/ 密码登录 / 注册 */
const authType = ref<AuthType>('code')
const mode = ref<Mode>('login')
const loading = ref(false)
const demoLoading = ref(false)
const form = reactive({ email: '', emailCode: '', username: '', password: '', nickname: '' })

const headTitle = computed(() => {
  if (authType.value === 'code') return '登录 / 注册'
  return mode.value === 'login' ? '欢迎回来' : '创建账号'
})
const headDesc = computed(() => {
  if (authType.value === 'code') return '输入邮箱获取验证码即可登录；新邮箱将自动创建账号'
  return mode.value === 'login' ? '使用用户名和密码登录' : '注册后即可独立保存简历、JD 与投递记录'
})

const pickTab = (type: AuthType, next: Mode = 'login') => {
  authType.value = type
  mode.value = next
  form.password = ''
}

const targetAfterLogin = (): string => {
  const raw = route.query.redirect
  if (typeof raw === 'string' && raw.startsWith('/') && !raw.startsWith('//')) return raw
  return '/'
}

/* ---------- 邮箱验证码登录 ---------- */
const EMAIL_PATTERN = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const cooldown = ref(0)
let cooldownTimer: number | undefined

const startCooldown = () => {
  cooldown.value = 60
  cooldownTimer = window.setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0 && cooldownTimer) {
      window.clearInterval(cooldownTimer)
      cooldownTimer = undefined
    }
  }, 1000)
}
onBeforeUnmount(() => {
  if (cooldownTimer) window.clearInterval(cooldownTimer)
})

const sendCode = async () => {
  if (cooldown.value > 0) return
  const email = form.email.trim()
  if (!EMAIL_PATTERN.test(email)) {
    ElMessage.warning('请输入正确的邮箱地址')
    return
  }
  try {
    const res: any = await http.post('/auth/email-code', { email })
    if (res?.code === 0) {
      ElMessage.success(res.msg || '验证码已发送，请查收邮箱（垃圾箱也看看）')
      startCooldown()
    }
  } catch {
    /* 冷却 / 限额等提示由 http 拦截器统一弹出 */
  }
}

const submitEmailCode = async () => {
  if (loading.value) return
  const email = form.email.trim()
  const code = form.emailCode.trim()
  if (!EMAIL_PATTERN.test(email)) {
    ElMessage.warning('请输入正确的邮箱地址')
    return
  }
  if (!/^\d{6}$/.test(code)) {
    ElMessage.warning('请输入 6 位数字验证码')
    return
  }
  loading.value = true
  try {
    const res: any = await http.post('/auth/email-login', { email, code })
    if (res?.code === 0 && res.data?.token) {
      setSession(res.data)
      ElMessage.success('登录成功')
      router.replace(targetAfterLogin())
    }
  } catch {
    /* 验证码错误等提示由拦截器统一弹出 */
  } finally {
    loading.value = false
  }
}

/* ---------- 用户名密码登录 / 注册 ---------- */
const submit = async () => {
  if (loading.value) return
  const username = form.username.trim()
  const password = form.password
  if (!username) {
    ElMessage.warning('请输入用户名')
    return
  }
  if (!password) {
    ElMessage.warning('请输入密码')
    return
  }
  if (mode.value === 'register') {
    if (username.includes('@')) {
      if (!/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(username.toLowerCase())) {
        ElMessage.warning('邮箱格式不正确')
        return
      }
    } else if (!/^[A-Za-z0-9_]{3,24}$/.test(username)) {
      ElMessage.warning('用户名需为 3-24 位字母、数字或下划线，或直接使用邮箱')
      return
    }
    if (password.length < 8 || password.length > 64) {
      ElMessage.warning('注册密码长度需为 8-64 位')
      return
    }
    if (!/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
      ElMessage.warning('密码需同时包含字母和数字')
      return
    }
    if (password.toLowerCase() === username.toLowerCase()) {
      ElMessage.warning('密码不能与用户名相同')
      return
    }
    const nick = form.nickname.trim()
    if (nick && nick.length < 3) {
      ElMessage.warning('昵称至少 3 个字（留空则默认用用户名）')
      return
    }
  }
  loading.value = true
  try {
    const url = mode.value === 'login' ? '/auth/login' : '/auth/register'
    const payload =
      mode.value === 'login'
        ? { username, password }
        : { username, password, nickname: form.nickname.trim() }
    const res: any = await http.post(url, payload)
    if (res?.code === 0 && res.data?.token) {
      setSession(res.data)
      ElMessage.success(res.data.message || (mode.value === 'login' ? '登录成功' : '注册成功'))
      router.replace(targetAfterLogin())
    }
  } catch {
    /* 错误提示由 http 拦截器统一弹出 */
  } finally {
    loading.value = false
  }
}

const enterDemo = async () => {
  if (demoLoading.value) return
  demoLoading.value = true
  try {
    const res: any = await http.post('/auth/demo', {})
    if (res?.code === 0 && res.data?.token) {
      setSession(res.data)
      ElMessage.success('已进入访客体验（只读 + 每日 3 次 AI 体验）')
      router.replace(targetAfterLogin())
    }
  } catch {
    /* 演示数据未初始化等错误由拦截器提示 */
  } finally {
    demoLoading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-glow" aria-hidden="true" />
        <div class="brand-top">
          <div class="brand-mark">AI</div>
          <div class="brand-name">
            <strong>AI 智能求职工作台</strong>
            <span>AI Job Workbench</span>
          </div>
        </div>

        <div class="brand-copy">
          <h2>从上传简历到投递追踪，<br />一条动线完成求职全流程</h2>
          <p>5 条扣子（Coze）工作流作为能力底座，单页长滚动工作台承载 11 个求职区块，数据、评测与审计统一落库。</p>
        </div>

        <ul class="brand-points">
          <li>
            <span class="point-dot" />
            <div>
              <strong>AI 能力编排</strong>
              <p>简历解析 · 岗位匹配 · 模拟面试 · 求职周报 · 岗位推荐</p>
            </div>
          </li>
          <li>
            <span class="point-dot" />
            <div>
              <strong>工程化护栏</strong>
              <p>Prompt 契约评测与回归 · LLM 调用监控 · PII 四出口脱敏</p>
            </div>
          </li>
          <li>
            <span class="point-dot" />
            <div>
              <strong>账号与数据归属</strong>
              <p>JWT 登录 · 按账号隔离数据 · 访客只读体验与每日配额</p>
            </div>
          </li>
        </ul>

        <div class="brand-foot">Spring Boot 4 · Vue 3 · Element Plus · Coze Workflow</div>
      </section>

      <section class="form-panel">
        <div class="form-inner">
          <div class="form-head">
            <h1>{{ headTitle }}</h1>
            <p>{{ headDesc }}</p>
          </div>

          <div class="mode-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              class="mode-tab"
              :class="{ active: authType === 'code' }"
              :aria-selected="authType === 'code'"
              @click="pickTab('code')"
            >
              验证码登录
            </button>
            <button
              type="button"
              role="tab"
              class="mode-tab"
              :class="{ active: authType === 'password' && mode === 'login' }"
              :aria-selected="authType === 'password' && mode === 'login'"
              @click="pickTab('password', 'login')"
            >
              密码登录
            </button>
            <button
              type="button"
              role="tab"
              class="mode-tab"
              :class="{ active: authType === 'password' && mode === 'register' }"
              :aria-selected="authType === 'password' && mode === 'register'"
              @click="pickTab('password', 'register')"
            >
              注册
            </button>
          </div>

          <!-- 邮箱验证码登录：新邮箱验证通过后自动创建账号 -->
          <form v-if="authType === 'code'" class="auth-form" @submit.prevent="submitEmailCode">
            <label class="field">
              <span>邮箱</span>
              <el-input
                v-model="form.email"
                size="large"
                placeholder="you@example.com"
                autocomplete="email"
                :maxlength="128"
              />
            </label>

            <label class="field">
              <span>验证码</span>
              <div class="code-row">
                <el-input
                  v-model="form.emailCode"
                  size="large"
                  placeholder="6 位数字"
                  autocomplete="one-time-code"
                  inputmode="numeric"
                  :maxlength="6"
                />
                <button
                  type="button"
                  class="send-btn"
                  :disabled="cooldown > 0"
                  @click="sendCode"
                >
                  {{ cooldown > 0 ? `${cooldown}s 后重发` : '获取验证码' }}
                </button>
              </div>
            </label>

            <button class="primary-btn" type="submit" :disabled="loading">
              {{ loading ? '请稍候…' : '验证并登录' }}
            </button>
            <p class="code-hint">未注册的邮箱验证通过后会自动创建账号；验证码 5 分钟内有效。</p>
          </form>

          <form v-else class="auth-form" @submit.prevent="submit">
            <label class="field">
              <span>用户名</span>
              <el-input
                v-model="form.username"
                size="large"
                placeholder="3-24 位字母、数字或下划线，也可直接用邮箱"
                autocomplete="username"
                :maxlength="64"
              />
              <span class="field-hint">邮箱验证码注册的账号默认没有密码，先用验证码登录，再到右上角账号区「设密码」。</span>
            </label>

            <label v-if="mode === 'register'" class="field">
              <span>昵称 <em>可选</em></span>
              <el-input v-model="form.nickname" size="large" placeholder="可选，3-32 个任意字符，留空默认用用户名" :maxlength="32" />
            </label>

            <label class="field">
              <span>密码</span>
              <el-input
                v-model="form.password"
                size="large"
                type="password"
                show-password
                placeholder="8-64 位，含字母和数字"
                :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
              />
            </label>

            <button class="primary-btn" type="submit" :disabled="loading">
              {{ loading ? '请稍候…' : mode === 'login' ? '登录' : '注册并进入' }}
            </button>
          </form>

          <div class="divider"><span>或</span></div>

          <button class="demo-btn" type="button" :disabled="demoLoading" @click="enterDemo">
            <span class="demo-title">{{ demoLoading ? '正在进入访客体验…' : '一键体验（无需注册）' }}</span>
            <span class="demo-desc">只读浏览演示数据 · AI 生成每日 3 次 · 不用填写任何信息</span>
          </button>

          <p class="footnote">
            访客账号为只读：可查看全部脱敏演示数据并少量体验 AI 生成；保存、编辑、删除等写操作需登录后使用。
          </p>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 20px;
  background:
    radial-gradient(900px 480px at 12% 8%, rgba(22, 93, 255, 0.1), transparent 60%),
    radial-gradient(760px 420px at 92% 92%, rgba(22, 93, 255, 0.08), transparent 62%),
    var(--bg);
}

.login-shell {
  width: 100%;
  max-width: 1000px;
  min-height: 620px;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  border-radius: 20px;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  box-shadow: 0 24px 70px rgba(29, 33, 41, 0.12);
}

/* ---------- 左侧品牌区 ---------- */
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 38px 40px 30px;
  color: #fff;
  background: linear-gradient(150deg, #0b3ec4 0%, #165dff 48%, #3c7dff 100%);
  overflow: hidden;
}

.brand-glow {
  position: absolute;
  inset: -30% -25% auto auto;
  width: 420px;
  height: 420px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.22), transparent 65%);
  pointer-events: none;
}

.brand-top {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
}

.brand-mark {
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.4px;
  color: #165dff;
  background: #fff;
  box-shadow: 0 4px 14px rgba(4, 24, 80, 0.25);
}

.brand-name {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.brand-name strong {
  font-size: 15.5px;
  font-weight: 700;
  letter-spacing: 0.01em;
}

.brand-name span {
  font-size: 11px;
  opacity: 0.78;
  letter-spacing: 0.05em;
}

.brand-copy {
  position: relative;
  margin-top: 48px;
}

.brand-copy h2 {
  margin: 0;
  font-size: 25px;
  line-height: 1.42;
  font-weight: 700;
  letter-spacing: 0.01em;
}

.brand-copy p {
  margin: 14px 0 0;
  max-width: 390px;
  font-size: 13px;
  line-height: 1.75;
  color: rgba(255, 255, 255, 0.82);
}

.brand-points {
  position: relative;
  list-style: none;
  margin: 30px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.brand-points li {
  display: flex;
  gap: 11px;
  align-items: flex-start;
}

.point-dot {
  flex: 0 0 8px;
  width: 8px;
  height: 8px;
  margin-top: 6px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 0 0 4px rgba(255, 255, 255, 0.18);
}

.brand-points strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
}

.brand-points p {
  margin: 2px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.76);
}

.brand-foot {
  position: relative;
  margin-top: auto;
  padding-top: 24px;
  font-size: 11px;
  letter-spacing: 0.05em;
  color: rgba(255, 255, 255, 0.62);
}

/* ---------- 右侧表单区 ---------- */
.form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36px 38px;
}

.form-inner {
  width: 100%;
  max-width: 360px;
}

.form-head h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--ink);
  letter-spacing: 0.01em;
}

.form-head p {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.mode-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  margin-top: 24px;
  padding: 4px;
  border-radius: 10px;
  background: #f2f3f5;
}

.mode-tab {
  padding: 8px 0;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--ink-2);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.16s, color 0.16s, box-shadow 0.16s;
}

.mode-tab.active {
  background: #fff;
  color: var(--brand);
  font-weight: 600;
  box-shadow: 0 1px 4px rgba(29, 33, 41, 0.1);
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 20px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12.5px;
  color: var(--ink-2);
}

.field em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted);
}

.code-row {
  display: flex;
  gap: 8px;
  align-items: stretch;
}

.code-row :deep(.el-input) {
  flex: 1;
}

.send-btn {
  flex: 0 0 auto;
  min-width: 104px;
  padding: 0 12px;
  border: 1px solid var(--line, #d9dfeb);
  border-radius: 8px;
  background: var(--surface, #fff);
  color: #165dff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.14s, opacity 0.14s;
}

.send-btn:hover:not(:disabled) {
  background: rgba(22, 93, 255, 0.06);
}

.send-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.code-hint {
  margin: 8px 0 0;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--muted, #8a94a6);
}

.field-hint {
  margin-top: 5px;
  font-size: 11px;
  line-height: 1.5;
  color: var(--muted, #8a94a6);
}

.primary-btn {
  margin-top: 6px;
  height: 42px;
  border: none;
  border-radius: 9px;
  background: linear-gradient(135deg, #165dff 0%, #0e42d2 100%);
  color: #fff;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.02em;
  cursor: pointer;
  box-shadow: 0 6px 16px rgba(22, 93, 255, 0.26);
  transition: transform 0.14s, box-shadow 0.14s, opacity 0.14s;
}

.primary-btn:hover:not(:disabled) {
  box-shadow: 0 8px 20px rgba(22, 93, 255, 0.32);
}

.primary-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.primary-btn:disabled,
.demo-btn:disabled {
  opacity: 0.62;
  cursor: not-allowed;
}

.divider {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 22px 0 16px;
  font-size: 11.5px;
  color: var(--muted);
}

.divider::before,
.divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: var(--line);
}

.demo-btn {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border: 1px dashed rgba(22, 93, 255, 0.42);
  border-radius: 10px;
  background: var(--brand-soft);
  color: var(--brand);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s, border-color 0.16s, transform 0.14s;
}

.demo-btn:hover:not(:disabled) {
  background: #e0edff;
  border-color: var(--brand);
}

.demo-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.demo-title {
  font-size: 13.5px;
  font-weight: 600;
}

.demo-desc {
  font-size: 11.5px;
  color: var(--ink-2);
  opacity: 0.86;
  line-height: 1.5;
}

.footnote {
  margin: 16px 0 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--muted);
}

@media (max-width: 880px) {
  .login-shell {
    grid-template-columns: 1fr;
    min-height: 0;
  }

  .brand-panel {
    padding: 26px 26px 24px;
  }

  .brand-copy {
    margin-top: 22px;
  }

  .brand-copy h2 {
    font-size: 20px;
  }

  .brand-points {
    display: none;
  }

  .brand-foot {
    display: none;
  }

  .form-panel {
    padding: 26px 24px 30px;
  }
}

@media (max-width: 480px) {
  .login-page {
    padding: 0;
    align-items: stretch;
  }

  .login-shell {
    border-radius: 0;
    border: none;
    min-height: 100vh;
  }
}
</style>
