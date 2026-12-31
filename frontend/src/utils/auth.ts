import { reactive } from 'vue'

export interface AuthUserInfo {
  id: number | null
  username: string
  role: 'admin' | 'user' | 'guest' | string
  roleLabel: string
  /** 是否已设置登录密码（验证码自动注册为 false，登录后可补设） */
  hasPassword?: boolean
}

export interface GuestQuota {
  limit: number
  remaining: number
}

export interface SessionPayload {
  token: string
  tokenType?: string
  expiresAt?: number
  ttlSeconds?: number
  user: AuthUserInfo
  guestQuota?: GuestQuota
}

const TOKEN_KEY = 'jb_token'
const USER_KEY = 'jb_user'
const QUOTA_KEY = 'jb_guest_quota'

function readJSON<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as T) : fallback
  } catch {
    return fallback
  }
}

/** 登录态（localStorage 持久化 + 响应式，供侧栏 / 登录页共享） */
export const authState = reactive<{
  user: AuthUserInfo | null
  guestQuota: GuestQuota | null
}>({
  user: readJSON<AuthUserInfo | null>(USER_KEY, null),
  guestQuota: readJSON<GuestQuota | null>(QUOTA_KEY, null),
})

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function isLoggedIn(): boolean {
  return !!getToken()
}

export function setSession(payload: SessionPayload) {
  localStorage.setItem(TOKEN_KEY, payload.token)
  localStorage.setItem(USER_KEY, JSON.stringify(payload.user))
  authState.user = payload.user
  if (payload.guestQuota) {
    setGuestQuota(payload.guestQuota)
  } else {
    localStorage.removeItem(QUOTA_KEY)
    authState.guestQuota = null
  }
}

export function setGuestQuota(quota: GuestQuota | null) {
  if (!quota) {
    localStorage.removeItem(QUOTA_KEY)
    authState.guestQuota = null
    return
  }
  localStorage.setItem(QUOTA_KEY, JSON.stringify(quota))
  authState.guestQuota = quota
}

/** 访客调用 AI 接口后，后端用响应头回传剩余次数，前端就地刷新 */
export function applyGuestQuotaHeader(headerValue: unknown) {
  const remaining = Number(headerValue)
  if (!Number.isFinite(remaining) || !authState.guestQuota) return
  setGuestQuota({ limit: authState.guestQuota.limit, remaining })
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  localStorage.removeItem(QUOTA_KEY)
  authState.user = null
  authState.guestQuota = null
}
