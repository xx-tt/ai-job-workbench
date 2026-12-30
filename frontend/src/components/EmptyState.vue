<template>
  <div class="empty-state">
    <svg class="empty-illu" viewBox="0 0 160 120" aria-hidden="true">
      <rect x="18" y="26" width="112" height="72" rx="10" fill="#f2f6fd" stroke="#dbe7f7" />
      <rect x="18" y="26" width="112" height="16" rx="8" fill="#e6effb" />
      <circle cx="30" cy="34" r="3" fill="#b9d4f7" />
      <circle cx="40" cy="34" r="3" fill="#cfe0f7" />
      <rect x="32" y="54" width="52" height="7" rx="3.5" fill="#dbe7f7" />
      <rect x="32" y="68" width="80" height="6" rx="3" fill="#e9f0fa" />
      <rect x="32" y="81" width="62" height="6" rx="3" fill="#e9f0fa" />
      <circle cx="126" cy="86" r="16" fill="#fff" stroke="#cfe0f7" />
      <path d="M120 86h12M126 80v12" stroke="#b9d4f7" stroke-width="2.5" stroke-linecap="round" />
    </svg>
    <div class="empty-title">{{ title }}</div>
    <div v-if="hint" class="empty-hint">{{ hint }}</div>
    <el-button v-if="actionText" size="small" type="primary" plain @click="$emit('action')">
      {{ actionText }}
    </el-button>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    title?: string
    hint?: string
    actionText?: string
  }>(),
  { title: '暂无数据', hint: '', actionText: '' },
)

defineEmits<{ (e: 'action'): void }>()
</script>

<style scoped>
.empty-state {
  padding: 34px 16px 30px;
  text-align: center;
  background: #fbfdff;
  border: 1px dashed #dbe7f7;
  border-radius: 12px;
}

.empty-illu {
  width: 128px;
  height: 96px;
  margin: 0 auto 6px;
  display: block;
}

.empty-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.empty-hint {
  margin: 6px auto 12px;
  max-width: 420px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

.empty-state .el-button {
  margin-top: 4px;
}
</style>
