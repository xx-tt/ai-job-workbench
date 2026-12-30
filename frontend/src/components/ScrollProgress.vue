<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { findSection } from '@/nav'
import { activeSection, scrollToSection } from '@/utils/handoff'
import { settleReveals } from '@/directives/motion'

const progress = ref(0)
const showTop = ref(false)
const current = computed(() => findSection(activeSection.value))

let ticking = false
const measure = () => {
  const max = document.documentElement.scrollHeight - window.innerHeight
  progress.value = max > 0 ? Math.min(Math.max(window.scrollY / max, 0), 1) : 0
  showTop.value = window.scrollY > window.innerHeight * 0.8

  // 左侧动线竖线随滚动被主色"填满"，和侧栏高亮是同一套滚动进度
  const secs = document.querySelector<HTMLElement>('.secs')
  if (secs) {
    const rect = secs.getBoundingClientRect()
    const probe = window.innerHeight * 0.45
    const p = Math.min(Math.max((probe - rect.top) / Math.max(rect.height, 1), 0), 1)
    secs.style.setProperty('--rail-progress', `${(p * 100).toFixed(2)}%`)
  }
  settleReveals()
}

const onScroll = () => {
  if (ticking) return
  ticking = true
  requestAnimationFrame(() => {
    ticking = false
    measure()
  })
}

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('resize', onScroll)
  requestAnimationFrame(measure)
  // 区块内异步内容撑开高度后，滚动上限会变，补一次校准
  window.setTimeout(measure, 700)
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('resize', onScroll)
})
</script>

<template>
  <div class="progress-track" aria-hidden="true">
    <div class="progress-bar" :style="{ transform: `scaleX(${progress})` }" />
  </div>

  <Transition name="back-top">
    <button
      v-if="showTop"
      type="button"
      class="back-top"
      :title="`当前：${current.label} · 回到首屏`"
      @click="scrollToSection('top')"
    >
      <span class="bt-arrow">↑</span>
      <span class="bt-text">{{ current.num }} / 11</span>
    </button>
  </Transition>
</template>

<style scoped>
.progress-track {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  z-index: 3000;
  pointer-events: none;
}

.progress-bar {
  height: 100%;
  width: 100%;
  transform-origin: 0 50%;
  transform: scaleX(0);
  background: linear-gradient(90deg, #165dff 0%, #3d8bfd 55%, #0aa5c2 100%);
  box-shadow: 0 0 10px rgba(22, 93, 255, 0.45);
  transition: transform 0.08s linear;
}

.back-top {
  position: fixed;
  right: 34px;
  bottom: 106px;
  z-index: 1999;
  width: 42px;
  height: 52px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(8px);
  color: var(--ink-2);
  font-family: inherit;
  cursor: pointer;
  box-shadow: 0 6px 20px -10px rgba(29, 33, 41, 0.35);
  transition: transform 0.2s, border-color 0.2s, color 0.2s, box-shadow 0.2s;
}

.back-top:hover {
  transform: translateY(-3px);
  border-color: var(--brand);
  color: var(--brand);
  box-shadow: 0 10px 24px -12px rgba(22, 93, 255, 0.6);
}

.bt-arrow {
  font-size: 16px;
  line-height: 1;
  font-weight: 700;
}

.bt-text {
  font-size: 9.5px;
  letter-spacing: 0.02em;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
}

.back-top-enter-active,
.back-top-leave-active {
  transition: opacity 0.25s, transform 0.25s;
}

.back-top-enter-from,
.back-top-leave-to {
  opacity: 0;
  transform: translateY(10px);
}

@media (max-width: 720px) {
  .back-top {
    right: 20px;
    bottom: 100px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .progress-bar,
  .back-top,
  .back-top-enter-active,
  .back-top-leave-active {
    transition: none;
  }

  .back-top-enter-from,
  .back-top-leave-to {
    transform: none;
  }
}
</style>
