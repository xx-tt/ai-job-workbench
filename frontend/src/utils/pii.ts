/**
 * 前端展示层 PII 屏蔽，与后端 util/PiiMasker 同规则（幂等）。
 * 后端接口已默认返回脱敏值，这里用于复制/导出/原始返回等前端自行拼装文本的场景，
 * 以及万一拿到明文时的兜底，保证「展示面」不出现完整手机号、邮箱、身份证号。
 */
const PHONE = /(?<!\d)1[3-9]\d{9}(?!\d)/g
const EMAIL = /[\w.+-]+@[\w-]+\.[\w.-]+/g
const ID_CARD = /(?<!\d)\d{17}[\dXx](?!\d)/g

export function maskText(value?: string | null): string {
  if (!value) return ''
  return value
    .replace(PHONE, (s) => s.slice(0, 3) + '****' + s.slice(7))
    .replace(EMAIL, (s) => {
      const at = s.indexOf('@')
      return (at > 1 ? s.slice(0, 2) : s.slice(0, 1)) + '***' + s.slice(at)
    })
    .replace(ID_CARD, (s) => s.slice(0, 6) + '********' + s.slice(14))
}

export function isMasked(value?: string | null): boolean {
  return !!value && value.includes('****')
}
