<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>数据分析</h2>
        <p>简历、匹配、面试、投递、技能缺口的全景统计，全部来自本地数据库，不调用工作流。</p>
      </div>
      <div class="head-right">
        <span class="soft-tip">数据截止 {{ dataDate }}</span>
        <el-button size="small" :loading="loading" @click="load">刷新数据</el-button>
      </div>
    </div>

    <el-row :gutter="14">
      <el-col :span="6" v-for="card in overviewCards" :key="card.label">
        <el-card shadow="never" class="ov-card">
          <div class="ov-value">{{ card.value }}</div>
          <div class="ov-label">{{ card.label }}</div>
          <div class="ov-foot">{{ card.foot }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="card-gap">
      <template #header>
        <div class="card-head">
          <span>数据量总览</span>
          <span class="soft-tip">共 {{ totalRows }} 条业务数据</span>
        </div>
      </template>
      <TableSkeleton v-if="loading" :rows="2" :cols="5" />
      <el-table v-else :data="volumeRows" size="small" border stripe>
        <el-table-column prop="name" label="数据表" width="180" />
        <el-table-column prop="rows" label="行数" width="90" align="center" />
        <el-table-column prop="desc" label="用途" />
        <el-table-column label="占比" width="240">
          <template #default="{ row }">
            <div class="vol-bar">
              <span class="vol-fill" :style="{ width: row.pct + '%' }" />
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-row :gutter="14" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">匹配分数分档</span></template>
          <div ref="scoreRef" class="chart-box"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">匹配等级分布</span></template>
          <div ref="levelRef" class="chart-box"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>匹配平均分走势</span>
              <span class="soft-tip">按天聚合，最多 30 天</span>
            </div>
          </template>
          <div ref="matchTrendRef" class="chart-box"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">面试得分序列</span></template>
          <div ref="interviewRef" class="chart-box"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>投递阶段漏斗</span>
              <span class="soft-tip">数据来自投递追踪看板</span>
            </div>
          </template>
          <div v-if="stageHasData" ref="stageRef" class="chart-box"></div>
          <EmptyState
            v-else
            title="还没有投递记录"
            hint="到「投递追踪」里记一条，阶段漏斗就会开始统计"
          />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>技能缺口补齐进度</span>
              <span class="soft-tip">勾选状态来自技能缺口清单</span>
            </div>
          </template>
          <div class="skill-box">
            <div class="skill-ratio">
              <div class="skill-num">{{ skill.rate }}<span>%</span></div>
              <div class="skill-sub">
                已补齐 {{ skill.done }} / {{ skill.total }} 项，待补 {{ skill.pending }} 项
              </div>
              <el-progress :percentage="skill.rate" :stroke-width="12" :show-text="false" class="skill-bar" />
            </div>
            <div class="top-gaps">
              <div class="top-title">高频缺口 Top {{ topGaps.length }}</div>
              <ul>
                <li v-for="(gap, index) in topGaps" :key="index">
                  <span class="rank">{{ index + 1 }}</span>
                  <span class="gap-name" :class="{ done: gap.done }">{{ gap.name }}</span>
                  <span class="gap-count">×{{ gap.count }}</span>
                </li>
                <li v-if="!topGaps.length" class="soft-tip">还没有匹配记录，暂时聚合不出缺口</li>
              </ul>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { ElMessage } from 'element-plus'
import http from '@/http'
import TableSkeleton from '@/components/TableSkeleton.vue'
import EmptyState from '@/components/EmptyState.vue'

echarts.use([BarChart, LineChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

interface Overview {
  resumeCount?: number
  matchCount?: number
  avgMatchScore?: number
  bestMatchScore?: number
  interviewCount?: number
  avgInterviewScore?: number
  reportCount?: number
  jdCount?: number
  applicationCount?: number
  careerCount?: number
  highMatchRate?: number
}

const loading = ref(true)
const dataDate = ref('')
const overview = ref<Overview>({})
const scoreBuckets = ref<any[]>([])
const levelBuckets = ref<any[]>([])
const matchTrend = ref<any[]>([])
const interviewPoints = ref<any[]>([])
const stageFunnel = ref<any[]>([])
const skill = ref({ total: 0, done: 0, pending: 0, rate: 0 })
const topGaps = ref<any[]>([])

const scoreRef = ref<HTMLElement>()
const levelRef = ref<HTMLElement>()
const matchTrendRef = ref<HTMLElement>()
const interviewRef = ref<HTMLElement>()
const stageRef = ref<HTMLElement>()
const charts: Array<ReturnType<typeof echarts.init> | null> = []

const overviewCards = computed(() => [
  { label: '简历总数', value: overview.value.resumeCount ?? 0, foot: '份已解析入库' },
  { label: '匹配次数', value: overview.value.matchCount ?? 0, foot: `平均 ${overview.value.avgMatchScore ?? 0} 分 · 最高 ${overview.value.bestMatchScore ?? 0}` },
  { label: '面试场次', value: overview.value.interviewCount ?? 0, foot: `平均 ${overview.value.avgInterviewScore ?? 0} 分` },
  { label: '可投递率', value: `${overview.value.highMatchRate ?? 0}%`, foot: '75 分以上占比' },
])

const volumeRows = computed(() => {
  const rows = [
    { name: 'jb_resume', rows: overview.value.resumeCount ?? 0, desc: '简历库' },
    { name: 'jb_job_match', rows: overview.value.matchCount ?? 0, desc: '岗位匹配历史' },
    { name: 'jb_interview', rows: overview.value.interviewCount ?? 0, desc: '模拟面试记录' },
    { name: 'jb_weekly_report', rows: overview.value.reportCount ?? 0, desc: 'AI 求职周报' },
    { name: 'jb_jd_library', rows: overview.value.jdCount ?? 0, desc: 'JD 模板库' },
    { name: 'jb_application', rows: overview.value.applicationCount ?? 0, desc: '投递追踪记录' },
    { name: 'jb_skill_gap', rows: skill.value.total, desc: '技能缺口清单（聚合后）' },
    { name: 'jb_career_plan', rows: overview.value.careerCount ?? 0, desc: '岗位推荐记录' },
  ]
  const total = Math.max(1, rows.reduce((sum, row) => sum + row.rows, 0))
  return rows.map((row) => ({ ...row, pct: Math.round((row.rows / total) * 100) }))
})

const totalRows = computed(() => volumeRows.value.reduce((sum, row) => sum + row.rows, 0))

/** 投递阶段全为 0 时不出图，改显示空态 */
const stageHasData = computed(() => stageFunnel.value.some((item) => (item.count ?? 0) > 0))

const axisStyle = {
  axisLabel: { color: '#8b97a8', fontSize: 11 },
  axisLine: { lineStyle: { color: '#e6edf7' } },
}

const renderCharts = () => {
  charts.forEach((chart) => chart?.dispose())
  charts.length = 0

  if (scoreRef.value) {
    const chart = echarts.init(scoreRef.value)
    chart.setOption({
      grid: { left: 16, right: 20, top: 16, bottom: 12, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: scoreBuckets.value.map((i) => i.name), ...axisStyle },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#eef2f8' } }, ...axisStyle },
      series: [
        {
          type: 'bar',
          barWidth: 26,
          itemStyle: { borderRadius: [6, 6, 0, 0], color: '#1668dc' },
          data: scoreBuckets.value.map((i) => i.count),
          label: { show: true, position: 'top', fontSize: 11, color: '#5a6b82' },
        },
      ],
      animationDuration: 700,
      animationEasing: 'cubicOut',
    })
    charts.push(chart)
  }

  if (levelRef.value) {
    const chart = echarts.init(levelRef.value)
    chart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}：{c} 条（{d}%）' },
      legend: { bottom: 4, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 11, color: '#5a6b82' } },
      series: [
        {
          type: 'pie',
          radius: ['42%', '68%'],
          center: ['50%', '44%'],
          itemStyle: { borderColor: '#fff', borderWidth: 2 },
          label: { show: false },
          data: levelBuckets.value.map((item) => ({ name: item.name, value: item.count })),
          color: ['#1a9c6b', '#1668dc', '#e8a33d', '#8b97a8', '#c0392b'],
        },
      ],
      animationDuration: 700,
    })
    charts.push(chart)
  }

  if (matchTrendRef.value) {
    const chart = echarts.init(matchTrendRef.value)
    chart.setOption({
      grid: { left: 16, right: 24, top: 30, bottom: 12, containLabel: true },
      tooltip: { trigger: 'axis' },
      legend: { top: 0, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 11, color: '#5a6b82' } },
      xAxis: { type: 'category', data: matchTrend.value.map((i) => i.date), ...axisStyle },
      yAxis: [
        {
          type: 'value',
          name: '平均分',
          max: 100,
          nameTextStyle: { fontSize: 10, color: '#8b97a8' },
          splitLine: { lineStyle: { color: '#eef2f8' } },
          ...axisStyle,
        },
        {
          type: 'value',
          name: '次数',
          minInterval: 1,
          nameTextStyle: { fontSize: 10, color: '#8b97a8' },
          splitLine: { show: false },
          ...axisStyle,
        },
      ],
      series: [
        {
          name: '平均分',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          lineStyle: { width: 2.5, color: '#16a2c8' },
          itemStyle: { color: '#16a2c8' },
          areaStyle: { color: 'rgba(22,162,200,0.1)' },
          data: matchTrend.value.map((i) => i.avg),
        },
        {
          name: '次数',
          type: 'bar',
          yAxisIndex: 1,
          barWidth: 14,
          itemStyle: { color: 'rgba(22,104,220,0.4)', borderRadius: [4, 4, 0, 0] },
          data: matchTrend.value.map((i) => i.count),
        },
      ],
      animationDuration: 700,
    })
    charts.push(chart)
  }

  if (interviewRef.value) {
    const chart = echarts.init(interviewRef.value)
    chart.setOption({
      grid: { left: 16, right: 24, top: 24, bottom: 12, containLabel: true },
      tooltip: {
        trigger: 'axis',
        formatter: (params: any) => {
          const item = params[0]
          const point = interviewPoints.value[item.dataIndex] || {}
          return `${point.date} · ${point.resumeName}<br/>得分 ${item.value}`
        },
      },
      xAxis: { type: 'category', data: interviewPoints.value.map((_, i) => `第 ${i + 1} 场`), ...axisStyle },
      yAxis: { type: 'value', max: 100, splitLine: { lineStyle: { color: '#eef2f8' } }, ...axisStyle },
      series: [
        {
          type: 'line',
          smooth: true,
          symbol: 'circle',
          symbolSize: 7,
          lineStyle: { width: 2.5, color: '#1a9c6b' },
          itemStyle: { color: '#1a9c6b' },
          markLine: {
            silent: true,
            symbol: 'none',
            lineStyle: { type: 'dashed', color: '#e8a33d' },
            label: { formatter: '80 分线', fontSize: 10, color: '#e8a33d' },
            data: [{ yAxis: 80 }],
          },
          data: interviewPoints.value.map((i) => i.score),
        },
      ],
      animationDuration: 700,
    })
    charts.push(chart)
  }

  if (stageRef.value) {
    const chart = echarts.init(stageRef.value)
    chart.setOption({
      grid: { left: 16, right: 24, top: 16, bottom: 12, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: stageFunnel.value.map((i) => i.name), ...axisStyle },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#eef2f8' } }, ...axisStyle },
      series: [
        {
          type: 'bar',
          barWidth: 26,
          itemStyle: {
            borderRadius: [6, 6, 0, 0],
            color: (params: any) => {
              const palette = ['#8b97a8', '#1668dc', '#16a2c8', '#1a9c6b', '#e8a33d', '#c0392b']
              return palette[params.dataIndex % palette.length]
            },
          },
          label: { show: true, position: 'top', fontSize: 11, color: '#5a6b82' },
          data: stageFunnel.value.map((i) => i.count),
        },
      ],
      animationDuration: 700,
    })
    charts.push(chart)
  }
}

const load = async () => {
  loading.value = true
  try {
    const res: any = await http.get('/analytics/summary')
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '统计数据加载失败')
      return
    }
    const data = res.data || {}
    overview.value = data.overview || {}
    scoreBuckets.value = data.scoreBuckets || []
    levelBuckets.value = data.levelBuckets || []
    matchTrend.value = data.matchTrend || []
    interviewPoints.value = data.interviewPoints || []
    stageFunnel.value = data.stageFunnel || []
    skill.value = data.skill || { total: 0, done: 0, pending: 0, rate: 0 }
    topGaps.value = data.topGaps || []
    dataDate.value = data.dataDate || ''
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

onMounted(load)

onBeforeUnmount(() => {
  charts.forEach((chart) => chart?.dispose())
})
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.head-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ov-card {
  text-align: left;
}

.ov-value {
  font-size: 26px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.2;
}

.ov-label {
  margin-top: 6px;
  font-size: 13px;
  color: var(--ink);
}

.ov-foot {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}

.chart-box {
  width: 100%;
  height: 240px;
}

.vol-bar {
  height: 10px;
  border-radius: 6px;
  background: #f1f5fb;
  overflow: hidden;
}

.vol-fill {
  display: block;
  height: 100%;
  border-radius: 6px;
  background: linear-gradient(90deg, #4a9bf5, #1668dc);
}

.skill-box {
  display: flex;
  gap: 18px;
  height: 240px;
}

.skill-ratio {
  flex: 0 0 190px;
  padding-top: 28px;
}

.skill-num {
  font-size: 38px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.1;
}

.skill-num span {
  font-size: 16px;
  margin-left: 2px;
}

.skill-sub {
  margin: 6px 0 12px;
  font-size: 12px;
  color: var(--muted);
}

.skill-bar {
  width: 100%;
}

.top-gaps {
  flex: 1;
  min-width: 0;
}

.top-title {
  font-size: 12.5px;
  font-weight: 600;
  margin-bottom: 8px;
}

.top-gaps ul {
  margin: 0;
  padding: 0;
  list-style: none;
}

.top-gaps li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 0;
  border-bottom: 1px dashed #eef2f8;
  font-size: 12px;
}

.rank {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #eef4ff;
  color: var(--brand);
  font-size: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.gap-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #3c4757;
}

.gap-name.done {
  color: var(--muted);
  text-decoration: line-through;
}

.gap-count {
  color: var(--muted);
  font-size: 11px;
}
</style>
