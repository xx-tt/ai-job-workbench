<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/http'
import { authState } from '@/utils/auth'

/**
 * 补设 / 修改登录密码弹窗：
 * - 邮箱验证码自动注册的账号（hasPassword=false）首次设置免验原密码（验证码登录已证明身份）；
 * - 已有密码的账号改密需输入原密码。
 */
const visible = defineModel<boolean>({ default: false })

const saving = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const hasPassword = computed(() => authState.user?.hasPassword !== false)

watch(visible, (v) => {
  if (v) {
    form.oldPassword = ''
    form.newPassword = ''
    form.confirmPassword = ''
  }
})

const submit = async () => {
  if (saving.value) return
  if (hasPassword.value && !form.oldPassword) {
    ElMessage.warning('请输入原密码')
    return
  }
  if (form.newPassword.length < 8 || form.newPassword.length > 64) {
    ElMessage.warning('新密码长度需为 8-64 位')
    return
  }
  if (!/[A-Za-z]/.test(form.newPassword) || !/[0-9]/.test(form.newPassword)) {
    ElMessage.warning('密码需同时包含字母和数字')
    return
  }
  if (form.newPassword.toLowerCase() === (authState.user?.username || '').toLowerCase()) {
    ElMessage.warning('密码不能与用户名相同')
    return
  }
  if (form.newPassword !== form.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  saving.value = true
  try {
    const res: any = await http.post('/auth/set-password', {
      oldPassword: hasPassword.value ? form.oldPassword : undefined,
      newPassword: form.newPassword,
    })
    ElMessage.success(res.data?.message || '密码已更新')
    if (authState.user) authState.user.hasPassword = true
    visible.value = false
  } catch {
    /* 失败提示由 http 拦截器展示后端返回的 message */
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="hasPassword ? '修改登录密码' : '设置登录密码'"
    width="400px"
    append-to-body
  >
    <p class="pw-tip">
      {{
        hasPassword
          ? '修改后下次登录请使用新密码。'
          : '该账号由邮箱验证码注册，尚未设置密码；设置后即可用用户名或邮箱 + 密码登录。'
      }}
    </p>
    <el-form label-position="top" @submit.prevent="submit">
      <el-form-item v-if="hasPassword" label="原密码">
        <el-input v-model="form.oldPassword" type="password" show-password placeholder="当前登录密码" />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input v-model="form.newPassword" type="password" show-password placeholder="8-64 位，需包含字母和数字" />
      </el-form-item>
      <el-form-item label="确认新密码">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          placeholder="再输入一遍新密码"
          @keyup.enter="submit"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ hasPassword ? '修改密码' : '设置密码' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.pw-tip {
  margin: 0 0 14px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-soft, #8a8f99);
}
</style>
