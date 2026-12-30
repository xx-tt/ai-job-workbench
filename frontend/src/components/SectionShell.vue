<script setup lang="ts">
import { computed } from 'vue'
import { SECTIONS, findSection } from '@/nav'
import { activeSection, scrollToSection } from '@/utils/handoff'
import { vReveal } from '@/directives/motion'

const props = defineProps<{ id: string }>()

const meta = computed(() => findSection(props.id))
const isActive = computed(() => activeSection.value === props.id)
const next = computed(() => {
  const index = SECTIONS.findIndex((item) => item.id === props.id)
  return index >= 0 ? SECTIONS[index + 1] : undefined
})
</script>

<template>
  <section :id="id" class="sec" :class="{ 'is-active': isActive }">
    <div class="sec-rail" aria-hidden="true">
      <span class="sec-num">{{ meta.num }}</span>
    </div>

    <div class="sec-main">
      <header v-reveal class="sec-head">
        <div class="sec-title">
          <div class="sec-eyebrow">
            {{ meta.en }}
            <span v-if="meta.wf" class="sec-wf" :title="`由扣子工作流 ${meta.wf} 提供能力`">{{ meta.wf }}</span>
          </div>
          <h2>{{ meta.label }}</h2>
          <p>{{ meta.lede }}</p>
        </div>

        <button v-if="next" class="sec-next" type="button" @click="scrollToSection(next.id)">
          <span>下一步</span>
          <b>{{ next.label }}</b>
          <i>↓</i>
        </button>
      </header>

      <div v-reveal="90" class="sec-body">
        <slot />
      </div>
    </div>
  </section>
</template>

<style scoped>
.sec {
  display: flex;
  gap: 22px;
  padding-top: 64px;
  scroll-margin-top: 24px;
}

.sec-rail {
  flex: 0 0 40px;
  width: 40px;
  display: flex;
  justify-content: center;
}

.sec-num {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 1px solid var(--line);
  background: var(--surface);
  color: var(--ink-2);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.02em;
  font-variant-numeric: tabular-nums;
  display: grid;
  place-items: center;
  box-shadow: 0 1px 2px rgba(29, 33, 41, 0.04);
  transition: border-color 0.25s, color 0.25s, background 0.25s, box-shadow 0.25s;
}

/* 当前区块的序号圆点点亮，和侧栏高亮、左侧进度线保持同一状态 */
.sec.is-active .sec-num {
  border-color: rgba(22, 93, 255, 0.45);
  background: var(--brand-soft);
  color: var(--brand);
  box-shadow: 0 0 0 4px rgba(22, 93, 255, 0.08);
}

/* 点击导航后的落点反馈：一圈扩散的光环 + 标题短暂着色 */
.sec.is-target .sec-num {
  animation: target-ring 1.3s ease-out;
}

.sec.is-target .sec-head h2 {
  animation: target-title 1.3s ease-out;
}

@keyframes target-ring {
  0% {
    box-shadow: 0 0 0 0 rgba(22, 93, 255, 0.45);
  }
  70% {
    box-shadow: 0 0 0 14px rgba(22, 93, 255, 0);
  }
  100% {
    box-shadow: 0 0 0 4px rgba(22, 93, 255, 0.08);
  }
}

@keyframes target-title {
  0%,
  35% {
    color: var(--brand);
  }
  100% {
    color: var(--ink);
  }
}

.sec-main {
  flex: 1;
  min-width: 0;
}

.sec-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  padding-bottom: 18px;
}

.sec-title {
  min-width: 0;
}

.sec-eyebrow {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: var(--muted);
}

.sec-wf {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 7px;
  border-radius: 999px;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.sec-head h2 {
  margin: 8px 0 0;
  font-size: 24px;
  line-height: 1.3;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.sec-head p {
  margin: 8px 0 0;
  max-width: 760px;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--ink-2);
}

.sec-next {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: var(--surface);
  color: var(--muted);
  font-size: 12px;
  font-family: inherit;
  cursor: pointer;
  transition: color 0.15s, border-color 0.15s, background 0.15s;
}

.sec-next b {
  font-weight: 600;
  color: var(--ink-2);
}

.sec-next i {
  font-style: normal;
}

.sec-next:hover {
  border-color: var(--brand);
  color: var(--brand);
  background: var(--brand-soft);
}

.sec-next:hover b {
  color: var(--brand);
}

.sec-body {
  min-width: 0;
}

@media (max-width: 900px) {
  .sec {
    padding-top: 44px;
  }

  .sec-next {
    display: none;
  }
}

@media (max-width: 720px) {
  .sec {
    padding-top: 36px;
  }

  .sec-rail {
    display: none;
  }

  .sec-head h2 {
    font-size: 21px;
  }
}
</style>
