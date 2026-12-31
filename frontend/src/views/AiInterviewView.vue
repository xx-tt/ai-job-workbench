<template>
  <div class="pane">
    <el-card shadow="never">
      <el-row :gutter="18">
        <el-col :span="8">
          <div class="field-label">选择简历</div>
          <el-select v-model="resumeId" placeholder="请选择简历" style="width: 100%">
            <el-option
              v-for="item in resumes"
              :key="item.id"
              :label="`${item.xingming || '未命名'}（ID ${item.id}）`"
              :value="item.id"
            />
          </el-select>
        </el-col>
        <el-col :span="16">
          <div class="field-label">目标岗位 JD（可留空）</div>
          <el-input
            v-model="jdText"
            type="textarea"
            :rows="3"
            placeholder="粘贴 JD 会让题目更贴岗位；留空则只依据简历出题"
          />
        </el-col>
      </el-row>

      <div class="actions">
        <el-button
          type="primary"
          :loading="generating"
          :disabled="!resumeId"
          @click="generate"
        >
          {{ generating ? 'AI 出题中...' : '生成 5 道面试题' }}
        </el-button>
        <el-button v-if="questions.length" :disabled="scoring" @click="resetInterview">重新开始</el-button>
      </div>
    </el-card>

    <el-card v-if="questions.length" class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>作答区 · {{ interviewed ? '已评分' : '逐题作答' }}</span>
          <span class="soft-tip">
            已答 {{ answeredCount }} / {{ questions.length }} 题 · 面试记录 ID：{{ interviewId }} · 简历：{{ resumeName }}
          </span>
        </div>
      </template>

      <el-progress
        v-if="!interviewed"
        :percentage="answerProgress"
        :stroke-width="6"
        :show-text="false"
        style="margin-bottom: 4px"
      />

      <div v-for="(item, index) in questions" :key="index" class="question-block">
        <div class="q-title">
          <span class="q-index">Q{{ index + 1 }}</span>
          <el-tag size="small" effect="plain">{{ item.type || '技术' }}</el-tag>
          <span class="q-text">{{ item.q }}</span>
        </div>
        <el-input
          v-model="answers[index]"
          type="textarea"
          :rows="3"
          :disabled="interviewed"
          placeholder="写下你的回答要点，越具体 AI 评分越准"
        />
        <div v-if="details[index]" class="q-feedback">
          <div class="q-score">
            得分 <b>{{ details[index].score ?? '—' }}</b>
          </div>
          <div class="q-comment">{{ details[index].comment || details[index].error }}</div>
          <div v-if="details[index].suggestion" class="q-suggest">
            建议：{{ details[index].suggestion }}
          </div>
        </div>
      </div>

      <div class="actions">
        <el-button
          v-if="!interviewed"
          type="primary"
          :loading="scoring"
          @click="submit"
        >
          {{ scoring ? 'AI 逐题评分中（需等一会）...' : '提交并 AI 评分' }}
        </el-button>
      </div>
    </el-card>

    <el-card v-if="interviewed" class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>面试总评</span>
          <el-tag type="success" effect="dark">总分 {{ totalScore }}</el-tag>
        </div>
      </template>

      <el-row :gutter="18">
        <el-col :span="9">
          <div class="total-box">
            <el-progress
              type="dashboard"
              :percentage="totalScore || 0"
              :width="140"
              :color="scoreColor"
            />
            <div class="soft-tip">平均得分</div>
          </div>
        </el-col>
        <el-col :span="15">
          <div class="dim-title field-label">四维表现</div>
          <div ref="radarRef" class="radar-box"></div>
          <div class="dim-tags">
            <span v-for="(value, key) in dimensions" :key="key" class="dim-tag">
              {{ key }} <b>{{ value }}</b>
            </span>
          </div>
        </el-col>
      </el-row>

      <el-alert
        v-if="summaryComment"
        class="card-gap"
        type="info"
        :title="summaryComment"
        :closable="false"
        show-icon
      />
    </el-card>

    <el-card v-if="finishedHistory.length >= 2" class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>成绩趋势（近 {{ finishedHistory.length }} 场已完成面试）</span>
          <span class="soft-tip">
            最高 {{ maxHistoryScore }} · 最低 {{ minHistoryScore }}
          </span>
        </div>
      </template>
      <div ref="trendRef" class="trend-box"></div>
    </el-card>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>历史面试记录</span>
          <span class="soft-tip">共 {{ history.length }} 场</span>
        </div>
      </template>
      <el-table :data="history" border stripe size="small">
        <el-table-column type="index" label="序号" width="64" align="center" />
        <el-table-column prop="resumeName" label="简历" width="140">
          <template #default="{ row }">
            {{ row.resumeName || '未命名' }}
            <el-tag v-if="!row.resumeId" size="small" type="info" effect="plain">简历已删</el-tag>
            <span v-else class="id-tip">ID {{ row.resumeId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalScore" label="总分" width="80" align="center" />
        <el-table-column prop="status" label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'finished' ? 'success' : 'warning'">
              {{ row.status === 'finished' ? '已完成' : '进行中' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="目标岗位 JD" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.jdText">{{ row.jdText }}</span>
            <span v-else class="jd-empty">未填 JD · 按简历出题</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="操作" width="150" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openInterview(row)">
              {{ row.status === 'finished' ? '查看详情' : '继续作答' }}
            </el-button>
            <el-button link type="danger" size="small" @click="removeRecord(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import * as echarts from 'echarts/core'
import { LineChart, RadarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { ElMessage, ElMessageBox } from 'element-plus'
import { handoff } from '@/utils/handoff'
import http from '@/http'
import { onResumeChanged } from '@/utils/bus'

echarts.use([RadarChart, LineChart, GridComponent, TooltipComponent, CanvasRenderer])

interface Resume {
  id: number
  xingming?: string
}

interface Question {
  q: string
  type?: string
}

interface Detail {
  q?: string
  score?: number
  comment?: string
  suggestion?: string
  error?: string
}

const resumes = ref<Resume[]>([])
const resumeId = ref<number>()
const jdText = ref('')
const generating = ref(false)
const scoring = ref(false)
const questions = ref<Question[]>([])
const answers = ref<string[]>([])
const details = ref<Detail[]>([])
const interviewId = ref<number>()
const resumeName = ref('')
const interviewed = ref(false)
const totalScore = ref(0)
const dimensions = ref<Record<string, number>>({})
const summaryComment = ref('')
const history = ref<any[]>([])
const route = useRoute()

const radarRef = ref<HTMLElement>()
const trendRef = ref<HTMLElement>()
let radarChart: ReturnType<typeof echarts.init> | null = null
let trendChart: ReturnType<typeof echarts.init> | null = null

/** 已答题数 / 作答进度 */
const answeredCount = computed(() => answers.value.filter((a) => a && a.trim()).length)
const answerProgress = computed(() =>
  questions.value.length ? Math.round((answeredCount.value / questions.value.length) * 100) : 0,
)

/** 已完成且有分数的历史面试（按时间从早到晚） */
const finishedHistory = computed(() =>
  history.value
    .filter((item) => item.status === 'finished' && Number(item.totalScore) > 0)
    .slice()
    .reverse(),
)
const maxHistoryScore = computed(() =>
  finishedHistory.value.length
    ? Math.max(...finishedHistory.value.map((item) => Number(item.totalScore) || 0))
    : 0,
)
const minHistoryScore = computed(() =>
  finishedHistory.value.length
    ? Math.min(...finishedHistory.value.map((item) => Number(item.totalScore) || 0))
    : 0,
)

/** 四维雷达 */
const renderRadar = () => {
  const entries = Object.entries(dimensions.value || {}) as [string, number][]
  if (!radarRef.value || !entries.length) return
  if (!radarChart) radarChart = echarts.init(radarRef.value)
  radarChart.setOption(
    {
      tooltip: { show: false },
      radar: {
        indicator: entries.map(([name]) => ({ name, max: 100 })),
        radius: '66%',
        splitNumber: 4,
        axisName: { color: '#5a6b82', fontSize: 11 },
        splitLine: { lineStyle: { color: '#e6edf7' } },
        splitArea: { areaStyle: { color: ['#fbfdff', '#f4f9ff'] } },
        axisLine: { lineStyle: { color: '#e6edf7' } },
      },
      series: [
        {
          type: 'radar',
          symbolSize: 4,
          data: [
            {
              value: entries.map(([, value]) => value),
              name: '本场表现',
              areaStyle: { color: 'rgba(22,104,220,0.16)' },
              lineStyle: { color: '#1668dc', width: 2 },
              itemStyle: { color: '#1668dc' },
            },
          ],
        },
      ],
    },
    true,
  )
}

/** 成绩趋势折线 */
const renderTrend = () => {
  if (!trendRef.value || finishedHistory.value.length < 2) return
  if (!trendChart) trendChart = echarts.init(trendRef.value)
  const labels = finishedHistory.value.map((item) =>
    String(item.createTime || '').slice(5, 16).replace('T', ' '),
  )
  const scores = finishedHistory.value.map((item) => Number(item.totalScore) || 0)
  trendChart.setOption(
    {
      grid: { left: 20, right: 28, top: 30, bottom: 26, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: {
        type: 'category',
        data: labels,
        axisLabel: { color: '#8b97a8', fontSize: 11 },
        axisLine: { lineStyle: { color: '#e6edf7' } },
      },
      yAxis: {
        type: 'value',
        min: 0,
        max: 100,
        splitLine: { lineStyle: { color: '#eef2f8' } },
        axisLabel: { color: '#8b97a8', fontSize: 11 },
      },
      series: [
        {
          type: 'line',
          smooth: true,
          symbolSize: 7,
          data: scores,
          lineStyle: { width: 2, color: '#1668dc' },
          itemStyle: { color: '#1668dc' },
          areaStyle: { color: 'rgba(22,104,220,0.12)' },
          label: { show: true, position: 'top', fontSize: 10, color: '#3c4757' },
        },
      ],
    },
    true,
  )
}

const handleResize = () => {
  radarChart?.resize()
  trendChart?.resize()
}

watch(
  dimensions,
  () => {
    nextTick(renderRadar)
  },
  { deep: true },
)

watch(finishedHistory, () => {
  nextTick(renderTrend)
})

const scoreColor = computed(() => {
  const score = totalScore.value || 0
  if (score >= 85) return '#1a9c6b'
  if (score >= 70) return '#1668dc'
  if (score >= 55) return '#d98600'
  return '#d64545'
})

const generate = async () => {
  generating.value = true
  interviewed.value = false
  details.value = []
  dimensions.value = {}
  totalScore.value = 0
  summaryComment.value = ''
  try {
    const res: any = await http.post('/interview/generate', {
      resumeId: resumeId.value,
      jdText: jdText.value,
    })
    if (res?.code !== 0) return
    const data = res.data || {}
    questions.value = (data.questions || []).map((item: any) => ({
      q: item.q || String(item),
      type: item.type || '技术',
    }))
    answers.value = questions.value.map(() => '')
    interviewId.value = data.interviewId
    resumeName.value = data.resumeName || ''
    ElMessage.success(`已生成 ${questions.value.length} 道题`)
    loadHistory()
  } catch {
    /* 拦截器已提示 */
  } finally {
    generating.value = false
  }
}

const submit = async () => {
  const filled = answers.value.filter((a) => a && a.trim())
  if (!filled.length) {
    ElMessage.warning('至少回答一道题再提交')
    return
  }
  scoring.value = true
  try {
    const payload = questions.value.map((item, index) => ({
      q: item.q,
      answer: answers.value[index] || '',
    }))
    const res: any = await http.post('/interview/submit', {
      interviewId: interviewId.value,
      answers: payload,
    })
    if (res?.code !== 0) return
    const data = res.data || {}
    details.value = (data.details || []).map((d: any) => ({
      ...d,
      dimensions: d.dimensions,
    }))
    totalScore.value = data.totalScore || 0
    dimensions.value = data.dimensions || {}
    summaryComment.value = data.interview?.feedback ? safeComment(data.interview.feedback) : ''
    interviewed.value = true
    ElMessage.success(`评分完成，总分 ${totalScore.value}`)
    loadHistory()
  } catch {
    /* 拦截器已提示 */
  } finally {
    scoring.value = false
  }
}

const safeComment = (feedback: string) => {
  try {
    return JSON.parse(feedback).comment || ''
  } catch {
    return ''
  }
}

/** 安全解析后端存的 JSON 字符串（questions / answers / feedback 都是字符串） */
const parseJson = (value: any, fallback: any) => {
  if (!value) return fallback
  if (typeof value === 'object') return value
  try {
    return JSON.parse(value)
  } catch {
    return fallback
  }
}

/**
 * 打开历史面试：进行中 → 把题目和已有作答填回作答区继续答；
 * 已完成 → 回显题目、作答、逐题评分与总分四维。
 */
const openInterview = async (row: any) => {
  if (!row?.id) return
  try {
    const res: any = await http.get(`/interview/${row.id}`)
    if (res?.code !== 0) return
    const data = res.data || {}
    const qs = parseJson(data.questions, [])
    questions.value = (Array.isArray(qs) ? qs : []).map((item: any) => ({
      q: item.q || String(item),
      type: item.type || '技术',
    }))
    interviewId.value = data.id
    resumeName.value = data.resumeName || ''

    const finished = data.status === 'finished'
    const saved = finished ? parseJson(data.answers, []) : []
    details.value = finished ? (Array.isArray(saved) ? saved : []) : []
    answers.value = questions.value.map((_: any, index: number) => {
      const item = Array.isArray(saved) ? saved[index] : null
      return item?.answer || ''
    })

    totalScore.value = finished ? data.totalScore || 0 : 0
    const feedback = finished ? parseJson(data.feedback, {}) : {}
    dimensions.value = feedback?.dimensions || {}
    summaryComment.value = feedback?.comment || ''
    interviewed.value = finished

    window.scrollTo({ top: 420, behavior: 'smooth' })
    ElMessage.success(finished ? `已加载面试 ${data.id} 的评分详情` : `已加载面试 ${data.id}，可以继续作答`)
  } catch {
    /* 拦截器已提示 */
  }
}

const resetInterview = () => {
  questions.value = []
  answers.value = []
  details.value = []
  interviewed.value = false
  interviewId.value = undefined
  totalScore.value = 0
  dimensions.value = {}
  summaryComment.value = ''
}

const loadResumes = async () => {
  const res: any = await http.get('/resume/list')
  resumes.value = res?.code === 0 ? res.data || [] : []
  if (!resumeId.value && resumes.value.length) resumeId.value = resumes.value[0].id
}

const loadHistory = async () => {
  const res: any = await http.get('/interview/list')
  history.value = res?.code === 0 ? res.data || [] : []
}

/** 删除一场面试记录（二次确认） */
const removeRecord = async (row: any) => {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.resumeName || '未命名'}」这场面试记录（${row.totalScore ?? 0} 分）？删除后不可查看详情。`,
      '删除面试记录',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    const res: any = await http.delete(`/interview/${row.id}`)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '删除失败')
      return
    }
    ElMessage.success('已删除')
    loadHistory()
  } catch {
    ElMessage.error('删除失败，请稍后重试')
  }
}

onMounted(() => {
  // 从「AI 岗位匹配」页点「用这份 JD 去模拟面试」跳过来时，带上简历与 JD
  const queryResume = Number(route.query.resumeId)
  if (queryResume) resumeId.value = queryResume
  if (typeof route.query.jd === 'string') jdText.value = route.query.jd
  loadResumes()
  loadHistory()
  // 简历库入库/编辑/删除后立即同步简历下拉（单页布局下不会重新 onMounted）
  const offResumeChanged = onResumeChanged(loadResumes)
  onBeforeUnmount(offResumeChanged)
  // 便于演示/截图：地址栏带 ?interview=1 时自动打开该场面试详情
  const queryInterview = Number(route.query.interview)
  if (queryInterview) {
    openInterview({ id: queryInterview })
  }
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  radarChart?.dispose()
  trendChart?.dispose()
})

/** 岗位匹配「用这份 JD 去模拟面试」：同一页内带参跳转，回填简历与 JD */
watch(
  () => handoff.interview.seq,
  () => {
    if (handoff.interview.resumeId) resumeId.value = handoff.interview.resumeId
    if (handoff.interview.jd) jdText.value = handoff.interview.jd
  },
)
</script>

<style scoped>
.jd-empty {
  font-size: 12px;
  color: #9aa7b8;
}

.field-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}

.question-block {
  padding: 14px 0;
  border-bottom: 1px dashed var(--line);
}

.question-block:last-of-type {
  border-bottom: none;
}

.q-title {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 10px;
  font-size: 13.5px;
  line-height: 1.7;
}

.q-index {
  font-weight: 700;
  color: var(--brand);
  flex-shrink: 0;
}

.q-text {
  color: #25303f;
}

.q-feedback {
  margin-top: 10px;
  padding: 10px 12px;
  background: #f7f9fc;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 12.5px;
  line-height: 1.7;
}

.q-score b {
  color: var(--brand);
}

.q-comment {
  color: #3c4757;
  margin-top: 4px;
}

.q-suggest {
  color: var(--muted);
  margin-top: 4px;
}

.total-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.dim-title {
  margin-bottom: 6px;
}

.radar-box {
  width: 100%;
  height: 210px;
}

.trend-box {
  width: 100%;
  height: 220px;
}

.dim-tags {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 4px;
}

.dim-tag {
  font-size: 12px;
  color: #5a6b82;
  background: #f5f9ff;
  border: 1px solid #dce8f8;
  border-radius: 10px;
  padding: 1px 10px;
}

.dim-tag b {
  color: #1668dc;
}

.dim-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.dim-name {
  width: 64px;
  font-size: 12.5px;
    color: #3c4757;
  flex-shrink: 0;
}

.id-tip {
  margin-left: 6px;
  font-size: 11px;
  color: var(--muted);
}
</style>
