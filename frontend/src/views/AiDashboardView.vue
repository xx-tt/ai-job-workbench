<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>AI 求职看板</h2>
        <p>数据实时聚合，AI 生成每周求职周报。</p>
      </div>
      <el-tag
        type="primary"
        effect="plain"
        title="链路：后端聚合 stats_json → 扣子「求职周报」工作流（入参 stats_json / period）→ 回传 summary / highlights / todos / risk → 入库"
      >工作流 W4</el-tag>
    </div>

    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <el-card shadow="never" class="stat-card" @click="drillDown(card)">
          <div class="stat-top">
            <div class="stat-value">{{ card.value }}</div>
            <span v-if="card.delta !== null" class="stat-delta" :class="card.delta >= 0 ? 'up' : 'down'">
              {{ card.delta >= 0 ? '▲' : '▼' }} {{ Math.abs(card.delta) }}
            </span>
          </div>
          <div class="stat-label">
            {{ card.label }}
            <span class="drill-hint">查看 →</span>
          </div>
          <div class="stat-foot">{{ card.foot }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>近 7 天投递与面试活动</span>
          <span class="soft-tip">绿色柱：岗位匹配 · 蓝色柱：模拟面试</span>
        </div>
      </template>
      <div ref="dailyRef" class="daily-box"></div>
    </el-card>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>AI 求职周报</span>
          <div class="head-actions">
            <el-input v-model="period" size="small" placeholder="周期，留空自动取本周" style="width: 220px" />
            <el-button type="primary" size="small" :loading="generating" @click="generateReport">
              {{ generating ? 'AI 生成中...' : '生成 AI 周报' }}
            </el-button>
            <el-button size="small" :disabled="generating" @click="loadStats">刷新数据</el-button>
          </div>
        </div>
      </template>

      <div v-if="report">
        <div class="report-period">
          周期：{{ report.period }}
          <el-button link type="primary" size="small" @click="copyReportMarkdown">复制 Markdown</el-button>
          <el-button link type="primary" size="small" @click="downloadReportMarkdown">下载 .md</el-button>
          <el-button link type="danger" size="small" @click="removeReport">删除这份周报</el-button>
        </div>
        <p class="report-summary">{{ report.summary }}</p>

        <el-row :gutter="18">
          <el-col :span="12">
            <div class="panel panel-hit">
              <div class="panel-title">本周亮点</div>
              <ul>
                <li v-for="(item, index) in parseList(report.highlights)" :key="index">{{ item }}</li>
                <li v-if="!parseList(report.highlights).length" class="soft-tip">无</li>
              </ul>
            </div>
          </el-col>
          <el-col :span="12">
            <div class="panel panel-todo">
              <div class="panel-title">
                下周行动
                <span class="soft-tip">勾选即标记完成（本地）</span>
              </div>
              <ul class="todo-list">
                <li v-for="(item, index) in parseList(report.todos)" :key="index">
                  <label class="todo-item" :class="{ done: todoChecked[index] }">
                    <el-checkbox v-model="todoChecked[index]" />
                    <span>{{ item }}</span>
                  </label>
                </li>
                <li v-if="!parseList(report.todos).length" class="soft-tip">无</li>
              </ul>
            </div>
          </el-col>
        </el-row>

        <el-alert
          v-if="report.risk"
          class="card-gap"
          type="warning"
          show-icon
          :closable="false"
          :title="'风险提示：' + report.risk"
        />
      </div>
      <EmptyState
        v-else
        title="还没有生成过周报"
        hint="点右上角「生成 AI 周报」，AI 会读本周的统计数字写一份小结、亮点与下周行动"
        action-text="生成本周周报"
        @action="generateReport"
      />
    </el-card>

    <el-row :gutter="16" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">最近岗位匹配</span></template>
          <el-table :data="recentMatches" border stripe size="small">
            <el-table-column type="index" label="序号" width="60" align="center" />
            <el-table-column prop="resumeName" label="简历" width="120" />
            <el-table-column prop="score" label="分数" width="70" align="center" />
            <el-table-column prop="level" label="等级" width="80" align="center" />
            <el-table-column label="操作" width="70" align="center">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="removeMatch(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">最近模拟面试</span></template>
          <el-table :data="recentInterviews" border stripe size="small">
            <el-table-column type="index" label="序号" width="60" align="center" />
            <el-table-column prop="resumeName" label="简历" width="120" />
            <el-table-column prop="totalScore" label="总分" width="70" align="center" />
            <el-table-column prop="status" label="状态" width="80" align="center">
              <template #default="{ row }">
                {{ row.status === 'finished' ? '已完成' : '进行中' }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="70" align="center">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="removeInterview(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/http'
import { useRouter } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'

echarts.use([BarChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

interface WeeklyReport {
  id?: number
  period?: string
  summary?: string
  highlights?: string
  todos?: string
  risk?: string
}

const stats = ref<any>({})
const generating = ref(false)
const period = ref('')
const report = ref<WeeklyReport | null>(null)
const todoChecked = ref<Record<number, boolean>>({})
const dailyRef = ref<HTMLElement>()
let dailyChart: ReturnType<typeof echarts.init> | null = null
const router = useRouter()

const recentMatches = computed(() => stats.value.recentMatches || [])
const recentInterviews = computed(() => stats.value.recentInterviews || [])

const cards = computed(() => {
  const weekMatch = Number(stats.value.weekMatchCount ?? 0)
  const lastMatch = Number(stats.value.lastWeekMatchCount ?? 0)
  const weekInterview = Number(stats.value.weekInterviewCount ?? 0)
  const lastInterview = Number(stats.value.lastWeekInterviewCount ?? 0)
  return [
    {
      label: '简历库',
      value: stats.value.resumeCount ?? 0,
      foot: '份已解析入库',
      delta: null as number | null,
      to: '/ai-resume',
    },
    {
      label: '岗位匹配',
      value: stats.value.matchCount ?? 0,
      foot: `平均 ${stats.value.avgMatchScore ?? 0} 分 · 本周 ${weekMatch} 次`,
      delta: weekMatch - lastMatch,
      to: '/ai-match',
    },
    {
      label: '模拟面试',
      value: stats.value.interviewCount ?? 0,
      foot: `平均 ${stats.value.avgInterviewScore ?? 0} 分 · 本周 ${weekInterview} 场`,
      delta: weekInterview - lastInterview,
      to: '/ai-interview',
    },
    {
      label: 'AI 周报',
      value: stats.value.reportCount ?? 0,
      foot: report.value?.period ? `最近：${report.value.period}` : '还没生成周报',
      delta: null as number | null,
      to: '',
    },
  ]
})

/** 卡片下钻：跳到对应页面明细 */
const drillDown = (card: { label: string; to: string }) => {
  if (!card.to) {
    if (report.value) ElMessage.info(`当前展示的是 ${report.value.period} 的周报`)
    return
  }
  router.push(card.to)
}

/** 近 7 天活动量柱状图 */
const renderDaily = () => {
  const daily = stats.value.daily
  if (!Array.isArray(daily) || !daily.length || !dailyRef.value) return
  if (!dailyChart) dailyChart = echarts.init(dailyRef.value)
  dailyChart.setOption(
    {
      grid: { left: 16, right: 20, top: 34, bottom: 12, containLabel: true },
      legend: { top: 0, itemWidth: 12, itemHeight: 10, textStyle: { fontSize: 11, color: '#5a6b82' } },
      tooltip: { trigger: 'axis' },
      animation: true,
      animationDuration: 700,
      animationEasing: 'cubicOut',
      animationDelay: (idx: number) => idx * 20,
      xAxis: {
        type: 'category',
        data: daily.map((d: any) => d.date),
        axisLabel: { color: '#8b97a8', fontSize: 11 },
        axisLine: { lineStyle: { color: '#e6edf7' } },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#eef2f8' } },
        axisLabel: { color: '#8b97a8', fontSize: 11 },
      },
      series: [
        {
          name: '岗位匹配',
          type: 'bar',
          barWidth: 12,
          itemStyle: { color: '#1a9c6b', borderRadius: [4, 4, 0, 0] },
          data: daily.map((d: any) => d.match),
        },
        {
          name: '模拟面试',
          type: 'bar',
          barWidth: 12,
          itemStyle: { color: '#1668dc', borderRadius: [4, 4, 0, 0] },
          data: daily.map((d: any) => d.interview),
        },
      ],
    },
    true,
  )
}

function parseList(value?: string): string[] {
  if (!value) return []
  try {
    const parsed = JSON.parse(value)
    if (Array.isArray(parsed)) return parsed.map((v) => String(v))
  } catch {
    /* 纯文本 */
  }
  return [value]
}

const loadStats = async () => {
  const res: any = await http.get('/dashboard/stats')
  if (res?.code === 0) {
    stats.value = res.data || {}
    report.value = res.data?.latestReport || report.value
    todoChecked.value = {}
    await nextTick()
    renderDaily()
  }
}

const generateReport = async () => {
  generating.value = true
  try {
    const res: any = await http.post('/dashboard/report', { period: period.value })
    if (res?.code !== 0) return
    report.value = res.data?.report || null
    ElMessage.success('周报生成完成')
    loadStats()
  } catch {
    /* 拦截器已提示 */
  } finally {
    generating.value = false
  }
}

/** 通用确认 + 删除，返回是否成功 */
const confirmDelete = async (title: string, content: string, url: string) => {
  try {
    await ElMessageBox.confirm(content, title, {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return false
  }
  try {
    const res: any = await http.delete(url)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '删除失败')
      return false
    }
    ElMessage.success('已删除')
    return true
  } catch {
    ElMessage.error('删除失败，请稍后重试')
    return false
  }
}

const removeMatch = async (row: any) => {
  if (await confirmDelete('删除匹配记录', `确认删除「${row.resumeName || '未命名'}」这条匹配记录（${row.score} 分）？`, `/match/${row.id}`)) {
    loadStats()
  }
}

const removeInterview = async (row: any) => {
  if (await confirmDelete('删除面试记录', `确认删除「${row.resumeName || '未命名'}」这场面试记录（${row.totalScore ?? 0} 分）？`, `/interview/${row.id}`)) {
    loadStats()
  }
}

const removeReport = async () => {
  if (!report.value?.id) return
  if (await confirmDelete('删除周报', `确认删除周期为 ${report.value.period} 的这份周报？`, `/dashboard/report/${report.value.id}`)) {
    report.value = null
    loadStats()
  }
}

/** 把当前周报拼成 Markdown，供复制/下载 */
const buildReportMarkdown = () => {
  if (!report.value) return ''
  const lines: string[] = []
  lines.push(`# 求职周报 · ${report.value.period || ''}`)
  lines.push('')
  lines.push('## 总体小结')
  lines.push(report.value.summary || '（本次未生成小结）')
  const highlights = parseList(report.value.highlights)
  if (highlights.length) {
    lines.push('')
    lines.push('## 本周亮点')
    highlights.forEach((item, index) => lines.push(`${index + 1}. ${item}`))
  }
  const todos = parseList(report.value.todos)
  if (todos.length) {
    lines.push('')
    lines.push('## 下周行动')
    todos.forEach((item, index) => {
      const mark = todoChecked.value[index] ? 'x' : ' '
      lines.push(`- [${mark}] ${item}`)
    })
  }
  if (report.value.risk) {
    lines.push('')
    lines.push('## 风险提示')
    lines.push(report.value.risk)
  }
  lines.push('')
  lines.push(`> 数据来源：AI 求职工作台 · 周期 ${report.value.period || '未标注'}`)
  return lines.join('\n')
}

const copyReportMarkdown = async () => {
  const text = buildReportMarkdown()
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('Markdown 已复制')
  } catch {
    const area = document.createElement('textarea')
    area.value = text
    area.style.position = 'fixed'
    area.style.opacity = '0'
    document.body.appendChild(area)
    area.select()
    document.execCommand('copy')
    document.body.removeChild(area)
    ElMessage.success('Markdown 已复制')
  }
}

const downloadReportMarkdown = () => {
  const text = buildReportMarkdown()
  if (!text) return
  const name = `求职周报-${(report.value?.period || '未标注').replace(/[^\d~\-]/g, '') || 'latest'}.md`
  const blob = new Blob([text], { type: 'text/markdown;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
  ElMessage.success('已下载 Markdown 文件')
}

onMounted(loadStats)

onBeforeUnmount(() => {
  dailyChart?.dispose()
})
</script>

<style scoped>
.stat-card {
  text-align: left;
  cursor: pointer;
  transition: border-color 0.18s, box-shadow 0.18s, transform 0.18s;
}

.stat-card:hover {
  border-color: #b9d4f7;
  box-shadow: 0 4px 14px rgba(22, 104, 220, 0.1);
  transform: translateY(-1px);
}

.drill-hint {
  margin-left: 8px;
  font-size: 11px;
  color: var(--brand);
  opacity: 0;
  transition: opacity 0.18s;
}

.stat-card:hover .drill-hint {
  opacity: 1;
}

.stat-top {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.stat-delta {
  font-size: 12px;
  padding: 0 6px;
  border-radius: 8px;
}

.stat-delta.up {
  color: #c0392b;
  background: #fdf1ef;
}

.stat-delta.down {
  color: #1e7e34;
  background: #eef8f0;
}

.daily-box {
  width: 100%;
  height: 220px;
}

.todo-list {
  padding-left: 0 !important;
  list-style: none;
}

.todo-item {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  cursor: pointer;
}

.todo-item.done span {
  text-decoration: line-through;
  color: var(--muted);
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.2;
}

.stat-label {
  margin-top: 6px;
  font-size: 13px;
  color: var(--ink);
}

.stat-foot {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  gap: 12px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.report-period {
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 8px;
}

.report-summary {
  margin: 0 0 16px;
  font-size: 13.5px;
  line-height: 1.9;
  color: #2c3a4f;
}

.panel {
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 14px 16px;
  height: 100%;
}

.panel-hit {
  background: #f3fbf7;
  border-color: #cfe9dd;
}

.panel-todo {
  background: #f7faff;
  border-color: #dbe7f7;
}

.panel-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 10px;
}

.panel ul {
  margin: 0;
  padding-left: 18px;
}

.panel li {
  font-size: 12.5px;
  line-height: 1.85;
  color: #3c4757;
}
</style>
