<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>AI 调用监控</h2>
        <p>
          每次扣子工作流与智能体对话的耗时、成败、退避重试与错误码统一审计；
          数据库不可用时自动回退到进程内环形缓冲，保证「可观测性」本身不成为单点。
        </p>
      </div>
      <div class="head-right">
        <span class="soft-tip">缓存命中率 {{ cache.hitRate ?? 0 }}% · {{ cache.entries ?? 0 }} 项</span>
        <el-button size="small" :loading="loading" @click="load">刷新</el-button>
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

    <el-row :gutter="14" class="card-gap">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>按场景调用量与成功率</span>
              <span class="soft-tip">W1~W5 + 助手流式/非流式</span>
            </div>
          </template>
          <div v-if="stats.byScene?.length" ref="sceneRef" class="chart-box"></div>
          <EmptyState v-else title="还没有调用记录" hint="使用任意 AI 功能后，这里会按场景统计成功率与平均耗时" />
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>失败错误码分布</span>
              <span class="soft-tip">4024 限流 · 5000 临时故障</span>
            </div>
          </template>
          <div v-if="stats.errorDistribution?.length" ref="errorRef" class="chart-box"></div>
          <EmptyState v-else title="暂无失败调用" hint="所有已审计调用均成功，没有需要降级的错误码" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="card-gap">
      <template #header>
        <div class="card-head">
          <span>最近调用明细</span>
          <span class="soft-tip">错误摘要已脱敏，最多展示 20 条</span>
        </div>
      </template>
      <TableSkeleton v-if="loading" :rows="4" :cols="7" />
      <el-table v-else :data="stats.recent || []" size="small" border stripe>
        <el-table-column label="场景" width="130">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ sceneLabel(row.scene) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="86" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'success' ? 'success' : 'danger'">
              {{ row.status === 'success' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="retryCount" label="重试" width="70" align="center" />
        <el-table-column prop="errorCode" label="错误码" width="100" align="center">
          <template #default="{ row }">{{ row.errorCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="耗时" width="100" align="right">
          <template #default="{ row }">{{ row.costMs }} ms</template>
        </el-table-column>
        <el-table-column label="输入 / 输出" width="130" align="right">
          <template #default="{ row }">{{ row.inputChars }} / {{ row.outputChars }} 字</template>
        </el-table-column>
        <el-table-column prop="createTime" label="时间" min-width="160" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'

echarts.use([BarChart, LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const loading = ref(true)
const stats = ref<any>({})
const cache = ref<any>({})
const sceneRef = ref<HTMLElement>()
const errorRef = ref<HTMLElement>()
const charts: Array<ReturnType<typeof echarts.init> | null> = []

const sceneLabel = (scene: string) =>
  ({
    W1: 'W1 简历解析', W2: 'W2 岗位匹配', W3: 'W3 模拟面试',
    W4: 'W4 求职周报', W5: 'W5 岗位推荐',
    assistant: '助手（轮询）', assistant_stream: '助手（流式）',
  }[scene] || scene)

const overviewCards = computed(() => [
  { label: '总调用次数', value: stats.value.total ?? 0, foot: '含工作流与智能体对话' },
  { label: '成功率', value: `${stats.value.successRate ?? 100}%`, foot: `失败 ${stats.value.failed ?? 0} 次` },
  { label: '平均耗时', value: `${stats.value.avgCostMs ?? 0} ms`, foot: '按场景加权平均' },
  { label: '累计退避重试', value: stats.value.totalRetries ?? 0, foot: '4024 / 5000 自动重试' },
])

const axisStyle = {
  axisLabel: { color: '#8b97a8', fontSize: 11 },
  axisLine: { lineStyle: { color: '#e6edf7' } },
}

const renderCharts = () => {
  charts.forEach((chart) => chart?.dispose())
  charts.length = 0

  if (sceneRef.value && stats.value.byScene?.length) {
    const rows = stats.value.byScene
    const chart = echarts.init(sceneRef.value)
    chart.setOption({
      grid: { left: 16, right: 20, top: 34, bottom: 12, containLabel: true },
      tooltip: { trigger: 'axis' },
      legend: { top: 2, right: 8, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 11, color: '#5a6b82' } },
      xAxis: { type: 'category', data: rows.map((i: any) => sceneLabel(i.scene)), ...axisStyle },
      yAxis: [
        { type: 'value', name: '调用数', minInterval: 1, splitLine: { lineStyle: { color: '#eef2f8' } }, ...axisStyle },
        { type: 'value', name: '成功率%', min: 0, max: 100, splitLine: { show: false }, ...axisStyle },
      ],
      series: [
        {
          name: '调用数', type: 'bar', barWidth: 24,
          itemStyle: { borderRadius: [5, 5, 0, 0], color: '#1668dc' },
          data: rows.map((i: any) => i.total),
        },
        {
          name: '成功率', type: 'line', yAxisIndex: 1, smooth: true,
          itemStyle: { color: '#1a7a4f' },
          data: rows.map((i: any) => (i.total ? Math.round((i.success / i.total) * 100) : 0)),
        },
      ],
      animationDuration: 700,
    })
    charts.push(chart)
  }

  if (errorRef.value && stats.value.errorDistribution?.length) {
    const rows = stats.value.errorDistribution
    const chart = echarts.init(errorRef.value)
    chart.setOption({
      grid: { left: 16, right: 20, top: 16, bottom: 12, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: rows.map((i: any) => i.code || '未知'), ...axisStyle },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#eef2f8' } }, ...axisStyle },
      series: [
        {
          type: 'bar', barWidth: 36,
          itemStyle: { borderRadius: [6, 6, 0, 0], color: '#d97706' },
          data: rows.map((i: any) => i.count),
          label: { show: true, position: 'top', fontSize: 11, color: '#5a6b82' },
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
    const [s, c] = await Promise.all([
      http.get('/llm-monitor/stats'),
      http.get('/llm-monitor/cache'),
    ])
    stats.value = s.data || {}
    cache.value = c.data || {}
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => charts.forEach((chart) => chart?.dispose()))
</script>

<style scoped>
.head-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.ov-card {
  border-top: 3px solid var(--brand);
}

.ov-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.25;
}

.ov-label {
  font-size: 13px;
  color: var(--ink);
  margin-top: 4px;
}

.ov-foot {
  font-size: 11.5px;
  color: var(--muted);
  margin-top: 4px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-weight: 600;
}

.chart-box {
  height: 260px;
}
</style>
