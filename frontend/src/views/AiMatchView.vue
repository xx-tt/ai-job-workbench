<template>
  <div class="pane">
    <el-card shadow="never">
      <el-row :gutter="18">
        <el-col :span="8">
          <div class="field-label">选择简历</div>
          <el-select
            v-model="resumeId"
            placeholder="请选择简历"
            style="width: 100%"
            :loading="loadingResumes"
            @change="onResumeChange"
          >
            <el-option
              v-for="item in resumes"
              :key="item.id"
              :label="`${item.xingming || '未命名'}（ID ${item.id}）`"
              :value="item.id"
            />
          </el-select>
          <div v-if="currentResume" class="resume-brief">
            <div><b>教育：</b>{{ currentResume.beijing || '—' }}</div>
            <div><b>经历：</b>{{ currentResume.jingli || '—' }}</div>
            <div><b>优势：</b>{{ currentResume.youshi || '—' }}</div>
          </div>
          <div v-else class="soft-tip card-gap">
            还没有简历？先去
            <router-link to="/ai-resume">AI 简历解析</router-link>
            上传一份。
          </div>
        </el-col>

        <el-col :span="16">
          <div class="field-label">岗位 JD</div>
          <div class="jd-toolbar">
            <el-select
              v-model="pickedJdId"
              placeholder="从 JD 库选择"
              size="small"
              clearable
              filterable
              style="width: 210px"
              @change="applyLibraryJd"
            >
              <el-option
                v-for="item in jdLibrary"
                :key="item.id"
                :label="item.title"
                :value="item.id"
              />
            </el-select>
            <el-select
              v-model="pickedHistoryId"
              placeholder="复用历史 JD"
              size="small"
              clearable
              filterable
              style="width: 210px"
              @change="applyHistoryJd"
            >
              <el-option
                v-for="item in historyJdOptions"
                :key="item.id"
                :label="item.label"
                :value="item.id"
              />
            </el-select>
            <router-link to="/jd-library" class="jd-link">管理 JD 库</router-link>
            <span v-if="jdTitle" class="jd-title">当前：{{ jdTitle }}</span>
          </div>
          <el-input
            v-model="jdText"
            type="textarea"
            :rows="9"
            placeholder="把招聘网站上的岗位描述整段粘进来，越完整匹配越准"
            maxlength="6000"
            show-word-limit
          />
        </el-col>
      </el-row>

      <div class="actions">
        <el-button type="primary" :loading="loading" :disabled="!resumeId || !jdText" @click="runMatch">
          {{ loading ? 'AI 分析中...' : '开始 AI 匹配' }}
        </el-button>
        <el-button :disabled="loading" @click="fillDemoJd">填入示例 JD</el-button>
      </div>
    </el-card>

    <el-card v-if="result" class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>匹配结果</span>
          <el-tag :type="levelType" effect="dark">{{ result.level || '未知' }}</el-tag>
        </div>
      </template>

      <el-row :gutter="18">
        <el-col :span="7">
          <div class="score-box">
            <el-progress
              type="dashboard"
              :percentage="result.score || 0"
              :width="160"
              :color="scoreColor"
            />
            <div class="score-note">综合匹配度</div>
            <div v-if="avgScore !== null" class="score-compare" :class="scoreDelta >= 0 ? 'better' : 'worse'">
              {{ scoreDelta >= 0 ? '高于' : '低于' }}历史平均 {{ Math.abs(scoreDelta) }} 分（均值 {{ avgScore }}）
            </div>
          </div>
        </el-col>
        <el-col :span="17">
          <div class="suggestion-box">
            <div class="suggest-head">
              <div class="field-label" style="margin-bottom: 0">补强建议</div>
              <el-button
                link
                type="primary"
                size="small"
                @click="goInterview"
              >用这份 JD 去模拟面试 →</el-button>
            </div>
            <p>{{ result.suggestion || '工作流未返回建议' }}</p>
            <div class="meta-row">
              <span>简历：{{ result.resumeName }}</span>
              <span>命中 {{ hitPoints.length }} 项 / 缺口 {{ gapPoints.length }} 项</span>
            <span>记录 ID：{{ result.id }}</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <el-row class="card-gap">
        <el-col :span="24">
          <div class="panel panel-hit">
            <div class="panel-title">命中点 · {{ hitPoints.length }}</div>
            <ul>
              <li v-for="(item, index) in hitPoints" :key="index">{{ item }}</li>
              <li v-if="!hitPoints.length" class="soft-tip">无</li>
            </ul>
          </div>
        </el-col>
      </el-row>

      <el-row class="card-gap">
        <el-col :span="24">
          <div class="panel panel-hard">
            <div class="panel-title">
              硬性条件缺口 · {{ gapPoints.length }} 项
              <span class="soft-tip">逐条核对 JD 的硬性要求，补齐一条少一条；勾选状态统一在「技能缺口清单」维护</span>
            </div>
            <ol class="hard-list">
              <li v-for="(item, index) in gapPoints" :key="index">
                <span class="hard-text">{{ item }}</span>
              </li>
              <li v-if="!gapPoints.length" class="soft-tip">这份 JD 没有识别出硬性条件缺口</li>
            </ol>
            <div v-if="gapPoints.length" class="hard-foot">
              <router-link to="/skill-gap">去技能缺口清单统一勾选 →</router-link>
            </div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>历史匹配记录</span>
          <span class="soft-tip">共 {{ history.length }} 条</span>
        </div>
      </template>
      <el-table :data="history" border stripe size="small">
        <el-table-column type="index" label="序号" width="64" align="center" />
        <el-table-column prop="resumeName" label="简历" width="130">
          <template #default="{ row }">
            {{ row.resumeName || '未命名' }}
            <el-tag v-if="!row.resumeId" size="small" type="info" effect="plain">简历已删</el-tag>
            <span v-else class="id-tip">ID {{ row.resumeId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="匹配度" width="150" align="center">
          <template #default="{ row }">
            <el-progress
              :percentage="row.score || 0"
              :stroke-width="10"
              :show-text="true"
              :color="barColor(row.score)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="level" label="等级" width="90" align="center" />
        <el-table-column prop="suggestion" label="建议" min-width="260" show-overflow-tooltip />
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="操作" width="90" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" @click="removeRecord(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { handoff, sendToInterview } from '@/utils/handoff'
import http from '@/http'
import { onResumeChanged } from '@/utils/bus'

interface Resume {
  id: number
  xingming?: string
  beijing?: string
  jingli?: string
  youshi?: string
}

interface MatchRecord {
  id?: number
  resumeId?: number | null
  resumeName?: string
  jdText?: string
  score?: number
  level?: string
  hitPoints?: string
  gapPoints?: string
  suggestion?: string
  createTime?: string
}

interface JdItem {
  id: number
  title: string
  company?: string
  content?: string
}

const resumes = ref<Resume[]>([])
const resumeId = ref<number>()
const jdText = ref('')
const jdTitle = ref('')
const jdLibrary = ref<JdItem[]>([])
const pickedJdId = ref<number>()
const pickedHistoryId = ref<number>()
const loading = ref(false)
const loadingResumes = ref(false)
const result = ref<MatchRecord | null>(null)
const history = ref<MatchRecord[]>([])
const route = useRoute()

/** 历史记录里可以复用的 JD（去掉空串和重复内容） */
const historyJdOptions = computed(() => {
  const seen = new Set<string>()
  return history.value
    .filter((row) => (row.jdText || '').trim().length > 20)
    .filter((row) => {
      const text = (row.jdText || '').trim()
      if (seen.has(text)) return false
      seen.add(text)
      return true
    })
    .map((row) => ({
      id: row.id as number,
      label: `${row.resumeName || '未命名'} · ${row.score ?? 0} 分 · ${(row.jdText || '').slice(0, 24)}...`,
    }))
})

/** 历史平均分（用来和本次匹配做对比） */
const avgScore = computed(() => {
  const scores = history.value.map((r) => Number(r.score) || 0).filter((n) => n > 0)
  if (!scores.length) return null
  return Math.round(scores.reduce((a, b) => a + b, 0) / scores.length)
})

const scoreDelta = computed(() => (result.value?.score || 0) - (avgScore.value || 0))

const barColor = (score?: number) => {
  const value = Number(score) || 0
  if (value >= 85) return '#1a9c6b'
  if (value >= 70) return '#1668dc'
  if (value >= 55) return '#d98600'
  return '#d64545'
}

/** 带着当前 JD 跳到下方「模拟面试」区块 */
const goInterview = () => {
  sendToInterview((jdText.value || '').slice(0, 3000), Number(resumeId.value) || 0)
}

const currentResume = computed(() => resumes.value.find((r) => r.id === resumeId.value) || null)

const hitPoints = computed(() => parseList(result.value?.hitPoints))
const gapPoints = computed(() => parseList(result.value?.gapPoints))

const levelType = computed(() => {
  const level = result.value?.level || ''
  if (level.includes('很高')) return 'success'
  if (level.includes('较高')) return 'primary'
  if (level.includes('一般')) return 'warning'
  return 'danger'
})

const scoreColor = computed(() => {
  const score = result.value?.score || 0
  if (score >= 85) return '#1a9c6b'
  if (score >= 70) return '#1668dc'
  if (score >= 55) return '#d98600'
  return '#d64545'
})

function parseList(value?: string): string[] {
  if (!value) return []
  try {
    const parsed = JSON.parse(value)
    if (Array.isArray(parsed)) return parsed.map((v) => String(v))
  } catch {
    /* 纯文本时下面按行切 */
  }
  return value
    .split(/\n|；|;/)
    .map((v) => v.trim())
    .filter(Boolean)
}

const onResumeChange = () => {
  result.value = null
}

const fillDemoJd = () => {
  jdTitle.value = '示例 JD'
  jdText.value = `岗位：Java 后端开发工程师（校招）
职责：
1. 参与公司业务系统的后端服务开发，负责接口设计与实现；
2. 使用 Spring Boot + MyBatis 完成业务模块，编写 RESTful 接口；
3. 对接第三方服务（文件存储、AI 工作流平台等），完成鉴权与异常处理；
4. 参与数据库表设计与 SQL 优化。

要求：
1. 熟悉 Java 基础、集合、多线程，了解 JVM 基本机制；
2. 熟悉 Spring Boot、MyBatis，能独立完成 CRUD 与接口联调；
3. 熟悉 MySQL，能写基础 SQL 与索引优化；
4. 有前端 Vue 使用经验者优先；
5. 有 AI 应用（大模型/工作流）接入经验者优先。`
}

const runMatch = async () => {
  loading.value = true
  result.value = null
  try {
    const res: any = await http.post('/match/run', {
      resumeId: resumeId.value,
      jdText: jdText.value,
    })
    if (res?.code !== 0) return
    result.value = res.data?.match || null
    ElMessage.success('匹配完成')
    loadHistory()
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

const loadResumes = async () => {
  loadingResumes.value = true
  try {
    const res: any = await http.get('/resume/list')
    resumes.value = res?.code === 0 ? res.data || [] : []
    if (!resumeId.value && resumes.value.length) {
      resumeId.value = resumes.value[0].id
    }
  } finally {
    loadingResumes.value = false
  }
}

const loadHistory = async () => {
  const res: any = await http.get('/match/list')
  history.value = res?.code === 0 ? res.data || [] : []
}

const loadJdLibrary = async () => {
  const res: any = await http.get('/jd/list')
  jdLibrary.value = res?.code === 0 ? res.data || [] : []
}

/** 从 JD 库下拉选中：把正文填进匹配输入框 */
const applyLibraryJd = (id?: number) => {
  const item = jdLibrary.value.find((jd) => jd.id === id)
  if (!item) return
  jdText.value = item.content || ''
  jdTitle.value = item.company ? `${item.title}（${item.company}）` : item.title
  pickedHistoryId.value = undefined
  result.value = null
}

/** 复用历史 JD */
const applyHistoryJd = (id?: number) => {
  const row = history.value.find((item) => item.id === id)
  if (!row) return
  jdText.value = row.jdText || ''
  jdTitle.value = `历史记录 #${row.id}`
  pickedJdId.value = undefined
  result.value = null
}

/** 删除一条匹配记录（二次确认） */
const removeRecord = async (row: MatchRecord) => {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.resumeName || '未命名'}」这条匹配记录（${row.score} 分）？`,
      '删除匹配记录',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    const res: any = await http.delete(`/match/${row.id}`)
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
  loadResumes()
  loadHistory()
  loadJdLibrary()
  // 简历库入库/编辑/删除后立即同步简历下拉（单页布局下不会重新 onMounted）
  const offResumeChanged = onResumeChanged(loadResumes)
  onBeforeUnmount(offResumeChanged)
  // 从 JD 库 / 模拟面试页跳过来时带着 jd 参数，直接回填
  const jdFromQuery = route.query.jd
  if (typeof jdFromQuery === 'string' && jdFromQuery.trim()) {
    jdText.value = jdFromQuery
    const titleFromQuery = route.query.title
    jdTitle.value = typeof titleFromQuery === 'string' ? titleFromQuery : '来自 JD 库'
  }
  const resumeFromQuery = route.query.resumeId
  if (typeof resumeFromQuery === 'string' && resumeFromQuery) {
    resumeId.value = Number(resumeFromQuery) || undefined
  }
})

/** JD 库「去岗位匹配」：同一页内带参跳转，组件不重挂载，靠序号触发回填 */
watch(
  () => handoff.match.seq,
  () => {
    jdText.value = handoff.match.jd
    jdTitle.value = handoff.match.title || '来自 JD 库'
    pickedJdId.value = undefined
    pickedHistoryId.value = undefined
    result.value = null
  },
)
</script>

<style scoped>
.field-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  margin-bottom: 8px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.resume-brief {
  margin-top: 12px;
  padding: 12px;
  background: #f7f9fc;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.7;
  color: #3c4757;
  max-height: 240px;
  overflow: auto;
}

@media (max-width: 760px) {
  .resume-brief {
    max-height: none;
    margin-bottom: 16px;
  }
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}

.score-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
}

.score-note {
  font-size: 12px;
  color: var(--muted);
}

.score-compare {
  font-size: 11.5px;
  padding: 2px 10px;
  border-radius: 10px;
}

.score-compare.better {
  color: #1a9c6b;
  background: #eef9f4;
}

.score-compare.worse {
  color: #c0392b;
  background: #fdf1ef;
}

.suggest-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.meta-row {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 11.5px;
  color: var(--muted);
}

.suggestion-box {
  background: #f7faff;
  border: 1px solid #dbe7f7;
  border-radius: 10px;
  padding: 14px 16px;
  height: 100%;
}

.suggestion-box p {
  margin: 8px 0 12px;
  font-size: 13px;
  line-height: 1.8;
  color: #31405a;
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

.panel-gap {
  background: #fff8f6;
  border-color: #f5d9d3;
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

.id-tip {
  margin-left: 6px;
  font-size: 11px;
  color: var(--muted);
}

.jd-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.jd-link {
  font-size: 12px;
  color: var(--brand);
  text-decoration: none;
}

.jd-title {
  font-size: 11.5px;
  color: var(--muted);
}

.panel-hard {
  background: #fffaf3;
  border-color: #f2e0c2;
}

.hard-list {
  margin: 0;
  padding-left: 20px;
}

.hard-list li {
  font-size: 12.5px;
  line-height: 1.9;
  color: #3c4757;
}

.hard-text {
  display: inline;
}

.hard-foot {
  margin-top: 10px;
  font-size: 12px;
}

.hard-foot a {
  color: var(--brand);
  text-decoration: none;
}
</style>
