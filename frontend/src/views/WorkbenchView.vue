<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import SectionShell from '@/components/SectionShell.vue'
import { scrollToSection } from '@/utils/handoff'
import { vCount, vReveal } from '@/directives/motion'
import http from '@/http'

import AiResumeView from '@/views/AiResumeView.vue'
import AiMatchView from '@/views/AiMatchView.vue'
import SkillGapView from '@/views/SkillGapView.vue'
import JdLibraryView from '@/views/JdLibraryView.vue'
import AiCareerView from '@/views/AiCareerView.vue'
import AiInterviewView from '@/views/AiInterviewView.vue'
import ApplicationBoardView from '@/views/ApplicationBoardView.vue'
import AiDashboardView from '@/views/AiDashboardView.vue'
import AnalyticsView from '@/views/AnalyticsView.vue'
import PromptLabView from '@/views/PromptLabView.vue'
import LlmMonitorView from '@/views/LlmMonitorView.vue'
import SettingsView from '@/views/SettingsView.vue'

const overview = ref<Record<string, any>>({})

const flows = [
  { wf: 'W1', name: '简历解析', desc: 'PDF → 结构化字段', to: 'resume' },
  { wf: 'W2', name: '岗位匹配', desc: '简历 × JD → 匹配分', to: 'match' },
  { wf: 'W3', name: '模拟面试', desc: '出题 · 逐题评分', to: 'interview' },
  { wf: 'W4', name: '求职周报', desc: '统计 → 周报复盘', to: 'dashboard' },
  { wf: 'W5', name: '岗位推荐', desc: '简历 → 方向与薪资', to: 'career' },
]

const num = (value: any) => (value === undefined || value === null ? '—' : value)

const kpis = computed(() => {
  const o = overview.value
  return [
    { label: '简历入库', value: num(o.resumeCount), unit: '份', foot: '解析确认后写入简历库' },
    {
      label: '岗位匹配',
      value: num(o.matchCount),
      unit: '次',
      foot: o.matchCount ? `平均 ${o.avgMatchScore ?? 0} 分 · 最高 ${o.bestMatchScore ?? 0} 分` : '还没有匹配记录',
    },
    {
      label: '模拟面试',
      value: num(o.interviewCount),
      unit: '场',
      foot: o.interviewCount ? `平均 ${o.avgInterviewScore ?? 0} 分` : '还没有面试记录',
    },
    { label: '可投递率', value: num(o.highMatchRate), unit: '%', foot: '匹配 75 分以上占比' },
  ]
})

const ledger = computed(() => {
  const o = overview.value
  return [
    { label: 'JD 模板', value: o.jdCount ?? 0 },
    { label: '投递记录', value: o.applicationCount ?? 0 },
    { label: '岗位推荐', value: o.careerCount ?? 0 },
    { label: 'AI 周报', value: o.reportCount ?? 0 },
  ]
})

const go = (id: string) => scrollToSection(id)

/** KPI 面板跟随鼠标的柔和光斑，静止时不可见，不干扰读数 */
const onPanelMove = (event: PointerEvent) => {
  const el = event.currentTarget as HTMLElement
  const rect = el.getBoundingClientRect()
  el.style.setProperty('--mx', `${(((event.clientX - rect.left) / rect.width) * 100).toFixed(1)}%`)
  el.style.setProperty('--my', `${(((event.clientY - rect.top) / rect.height) * 100).toFixed(1)}%`)
}

const loadOverview = async () => {
  try {
    const res: any = await http.get('/analytics/summary')
    if (res?.code === 0) overview.value = res.data?.overview || {}
  } catch {
    /* 拦截器已提示，首屏数字保持占位 */
  }
}

onMounted(loadOverview)
</script>

<template>
  <div class="workbench">
    <!-- 首屏：一句话定位 + 实时 KPI + 工作流链路 -->
    <section id="top" class="hero">
      <div class="hero-row">
        <div v-reveal class="hero-copy">
          <div class="hero-kicker">
            <span class="pulse" />
            <span>COZE WORKFLOW PIPELINE</span>
            <span class="k-extra">· 5 条工作流 · 34 个接口</span>
          </div>
          <h1>把整条求职流程，<br /><em>交给 AI 工作流</em></h1>
          <p class="hero-lede">
            从 PDF 简历解析，到岗位匹配、模拟面试与周报复盘——5 条扣子工作流串起求职全链路，
            结果全部沉淀在本地 MySQL，可回溯、可审计、可回归。
          </p>
          <div class="hero-cta">
            <button type="button" class="cta cta-primary" @click="go('resume')">
              <span class="cta-label">上传简历开始</span><i>→</i>
            </button>
            <button type="button" class="cta" @click="go('match')">直接做岗位匹配</button>
          </div>
        </div>

        <div v-reveal="110" class="hero-panel" @pointermove="onPanelMove">
          <div class="panel-cap">
            <span>实时数据</span>
            <span class="panel-src">来自本地 MySQL</span>
          </div>
          <div class="kpi-grid">
            <div v-for="(item, i) in kpis" :key="item.label" v-reveal="160 + i * 70" class="kpi">
              <div class="kpi-val">
                <span v-count="item.value" /><small>{{ item.unit }}</small>
              </div>
              <div class="kpi-label">{{ item.label }}</div>
              <div class="kpi-foot">{{ item.foot }}</div>
            </div>
          </div>
          <div class="ledger">
            <span v-for="item in ledger" :key="item.label" class="ledger-item">
              {{ item.label }} <b v-count="item.value" />
            </span>
          </div>
        </div>
      </div>

      <div class="pipe" aria-label="扣子工作流链路">
        <template v-for="(flow, index) in flows" :key="flow.wf">
          <button v-reveal="index * 80" type="button" class="pipe-node" @click="go(flow.to)">
            <span class="pipe-wf">{{ flow.wf }}</span>
            <b>{{ flow.name }}</b>
            <i>{{ flow.desc }}</i>
          </button>
          <span v-if="index < flows.length - 1" class="pipe-sep" aria-hidden="true">›</span>
        </template>
      </div>
    </section>

    <!-- 正文：一页到底的 11 个区块，顺序即求职动线 -->
    <div class="secs">
      <SectionShell id="resume"><AiResumeView /></SectionShell>
      <SectionShell id="match"><AiMatchView /></SectionShell>
      <SectionShell id="skill-gap"><SkillGapView /></SectionShell>
      <SectionShell id="jd-library"><JdLibraryView /></SectionShell>
      <SectionShell id="career"><AiCareerView /></SectionShell>
      <SectionShell id="interview"><AiInterviewView /></SectionShell>
      <SectionShell id="app-track"><ApplicationBoardView /></SectionShell>
      <SectionShell id="dashboard"><AiDashboardView /></SectionShell>
      <SectionShell id="analytics"><AnalyticsView /></SectionShell>
      <SectionShell id="ops">
        <div class="ops-grid">
          <div class="ops-block">
            <div class="ops-cap">
              <h3>Prompt 评测台</h3>
              <span>把「纯 JSON、字段一致、数组非空、不编造、第一人称」等软约束，变成可量化的字段合规率与回归用例</span>
            </div>
            <PromptLabView />
          </div>
          <div class="ops-block">
            <div class="ops-cap">
              <h3>AI 调用监控</h3>
              <span>每次扣子工作流与智能体对话的耗时、成败、退避重试与错误码统一审计，数据库不可用时回退进程内缓冲</span>
            </div>
            <LlmMonitorView />
          </div>
        </div>
      </SectionShell>
      <SectionShell id="settings"><SettingsView /></SectionShell>
    </div>
  </div>
</template>

<style scoped>
.workbench {
  padding: 0 0 40px;
}

/* ---------- Hero ---------- */
.hero {
  position: relative;
  padding-top: 52px;
  scroll-margin-top: 0;
}

.hero::before {
  content: '';
  position: absolute;
  left: -280px;
  right: -280px;
  top: -140px;
  height: 460px;
  background:
    radial-gradient(46% 100% at 22% 0%, rgba(22, 93, 255, 0.1), transparent 70%),
    radial-gradient(40% 100% at 86% 4%, rgba(22, 162, 200, 0.08), transparent 70%);
  pointer-events: none;
  z-index: 0;
}

.hero-row {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(360px, 0.95fr);
  gap: 44px;
  align-items: center;
}

.hero-kicker {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 12px 5px 8px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.72);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.1em;
  color: var(--ink-2);
}

.pulse {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--brand);
  box-shadow: 0 0 0 3px rgba(22, 93, 255, 0.16);
}

.hero h1 {
  margin: 18px 0 0;
  font-size: 42px;
  line-height: 1.22;
  font-weight: 800;
  letter-spacing: -0.02em;
  color: var(--ink);
}

.hero h1 em {
  font-style: normal;
  background: linear-gradient(92deg, #165dff 0%, #0aa5c2 92%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero-lede {
  margin: 18px 0 0;
  max-width: 540px;
  font-size: 14.5px;
  line-height: 1.85;
  color: var(--ink-2);
}

.hero-cta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 24px;
}

.cta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 18px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--surface);
  color: var(--ink);
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s, box-shadow 0.15s, transform 0.15s;
}

.cta:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.cta:active {
  transform: translateY(1px);
  box-shadow: none;
}

.cta i {
  font-style: normal;
  transition: transform 0.15s;
}

.cta:hover i {
  transform: translateX(3px);
}

.cta-primary {
  position: relative;
  overflow: hidden;
  border-color: transparent;
  background: var(--brand);
  color: #fff;
  box-shadow: 0 6px 16px -6px rgba(22, 93, 255, 0.65);
}

/* hover 时一道高光扫过主按钮，不做持续闪烁 */
.cta-primary::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: linear-gradient(110deg, transparent 32%, rgba(255, 255, 255, 0.3) 50%, transparent 68%);
  transform: translateX(-120%);
  transition: transform 0.6s ease;
  pointer-events: none;
}

.cta-primary:hover::after {
  transform: translateX(120%);
}

.cta-primary:hover {
  background: var(--brand-dark);
  color: #fff;
}

.cta-label {
  position: relative;
  z-index: 1;
}

.cta-primary i {
  position: relative;
  z-index: 1;
}

/* 右侧 KPI 面板 */
.hero-panel {
  position: relative;
  padding: 18px 18px 14px;
  border: 1px solid var(--line);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.86);
  box-shadow:
    0 1px 2px rgba(29, 33, 41, 0.03),
    0 18px 40px -28px rgba(22, 93, 255, 0.35);
  backdrop-filter: blur(6px);
  transition: box-shadow 0.3s, border-color 0.3s;
}

/* 鼠标位置驱动的柔光，hover 才可见 */
.hero-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: radial-gradient(260px circle at var(--mx, 50%) var(--my, 0%), rgba(22, 93, 255, 0.1), transparent 72%);
  opacity: 0;
  transition: opacity 0.3s;
  pointer-events: none;
}

.hero-panel:hover {
  border-color: rgba(22, 93, 255, 0.24);
  box-shadow:
    0 1px 2px rgba(29, 33, 41, 0.03),
    0 22px 48px -26px rgba(22, 93, 255, 0.45);
}

.hero-panel:hover::after {
  opacity: 1;
}

.hero-panel > * {
  position: relative;
  z-index: 1;
}

.hero.is-target .hero-panel {
  animation: hero-land 1.2s ease-out;
}

@keyframes hero-land {
  0%,
  30% {
    box-shadow: 0 0 0 4px rgba(22, 93, 255, 0.14), 0 18px 40px -28px rgba(22, 93, 255, 0.35);
  }
  100% {
    box-shadow: 0 1px 2px rgba(29, 33, 41, 0.03), 0 18px 40px -28px rgba(22, 93, 255, 0.35);
  }
}

.panel-cap {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 12px;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--ink);
}

.panel-src {
  font-size: 11px;
  font-weight: 400;
  color: var(--muted);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.kpi {
  padding: 14px 14px 12px;
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  background: #fbfcfe;
  transition: border-color 0.15s, background 0.15s;
}

.kpi:hover {
  border-color: rgba(22, 93, 255, 0.28);
  background: #fff;
}

.kpi-val {
  font-size: 30px;
  line-height: 1.1;
  font-weight: 800;
  letter-spacing: -0.02em;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

.kpi-val small {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
  letter-spacing: 0;
}

.kpi-label {
  margin-top: 2px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.kpi-foot {
  margin-top: 4px;
  font-size: 11px;
  line-height: 1.5;
  color: var(--muted);
}

.ledger {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  font-size: 11.5px;
  color: var(--muted);
}

.ledger-item b {
  margin-left: 2px;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

/* 工作流链路 */
.pipe {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: stretch;
  gap: 8px;
  margin-top: 44px;
  padding-bottom: 14px;
}

/* 链路下方一条缓慢流动的光带，暗示 W1→W5 的数据流向 */
.pipe::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  border-radius: 2px;
  background: linear-gradient(90deg, transparent, rgba(22, 93, 255, 0.55), rgba(10, 165, 194, 0.5), transparent);
  background-size: 38% 100%;
  background-repeat: no-repeat;
  animation: pipe-flow 7s linear infinite;
  pointer-events: none;
}

@keyframes pipe-flow {
  from {
    background-position: -38% 0;
  }
  to {
    background-position: 138% 0;
  }
}

.pipe-node {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--surface);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s, box-shadow 0.15s, transform 0.15s;
}

.pipe-node:hover {
  border-color: rgba(22, 93, 255, 0.4);
  box-shadow: 0 10px 24px -18px rgba(22, 93, 255, 0.5);
  transform: translateY(-2px);
}

.pipe-node:active {
  transform: translateY(0);
}

.pipe-node:hover .pipe-wf {
  letter-spacing: 0.14em;
}

.pipe-wf {
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--brand);
  transition: letter-spacing 0.2s;
}

.pipe-node b {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.pipe-node i {
  font-style: normal;
  font-size: 11.5px;
  color: var(--muted);
}

.pipe-sep {
  display: flex;
  align-items: center;
  font-size: 18px;
  color: #c9cdd4;
  line-height: 1;
}

/* ---------- 区块容器 ---------- */
.secs {
  position: relative;
  margin-top: 8px;
}

.secs::before {
  content: '';
  position: absolute;
  left: 19px;
  top: 92px;
  bottom: 72px;
  width: 2px;
  /* --rail-progress 由滚动进度组件实时写入，竖线随阅读进度被主色填满 */
  background: linear-gradient(
    to bottom,
    var(--brand) 0,
    var(--brand) var(--rail-progress, 0%),
    var(--line) var(--rail-progress, 0%),
    var(--line) 100%
  );
  -webkit-mask-image: linear-gradient(to bottom, transparent, #000 60px, #000 calc(100% - 60px), transparent);
  mask-image: linear-gradient(to bottom, transparent, #000 60px, #000 calc(100% - 60px), transparent);
  z-index: 0;
}

.ops-grid {
  display: flex;
  flex-direction: column;
  gap: 28px;
}

.ops-block {
  padding-top: 22px;
  border-top: 1px dashed var(--line);
}

.ops-block:first-child {
  padding-top: 0;
  border-top: none;
}

.ops-cap {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px 12px;
  margin-bottom: 12px;
}

.ops-cap h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.ops-cap span {
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

@media (max-width: 1080px) {
  .hero {
    padding-top: 36px;
  }

  .hero-row {
    grid-template-columns: 1fr;
    gap: 28px;
  }

  .hero h1 {
    font-size: 36px;
  }

  .pipe {
    flex-wrap: wrap;
    margin-top: 32px;
  }

  .pipe-node {
    flex: 1 1 calc(50% - 8px);
  }

  .pipe-sep {
    display: none;
  }
}

@media (max-width: 720px) {
  .hero h1 {
    font-size: 30px;
  }

  .hero-kicker {
    font-size: 10.5px;
    letter-spacing: 0.06em;
  }

  .k-extra {
    display: none;
  }

  .hero-lede {
    font-size: 13.5px;
  }

  .hero-panel {
    padding: 14px;
  }

  .kpi-val {
    font-size: 26px;
  }

  .secs::before {
    display: none;
  }

  .pipe-node {
    flex: 1 1 100%;
  }
}
</style>
