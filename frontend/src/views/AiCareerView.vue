<template>
  <div class="pane">
    <el-card shadow="never">
      <el-row :gutter="18">
        <el-col :span="9">
          <div class="field-label">选择简历</div>
          <el-select v-model="resumeId" placeholder="请选择简历" style="width: 100%">
            <el-option
              v-for="item in resumes"
              :key="item.id"
              :label="`${item.xingming}（ID ${item.id}）`"
              :value="item.id"
            />
          </el-select>
          <div v-if="!resumes.length" class="soft-tip" style="margin-top: 10px">
            还没有简历？先去 <router-link to="/ai-resume">AI 简历解析</router-link> 上传一份。
          </div>
        </el-col>
        <el-col :span="15">
          <div class="field-label">简历摘要</div>
          <div class="resume-box">{{ currentResumeText || '选择简历后这里显示内容摘要' }}</div>
        </el-col>
      </el-row>

      <div class="actions">
        <el-button type="primary" :loading="loading" @click="generate">
          {{ loading ? 'AI 生成中…' : 'AI 生成岗位推荐' }}
        </el-button>
      </div>
    </el-card>

    <el-alert
      v-if="message"
      class="card-gap"
      :type="messageType"
      :title="message"
      show-icon
      :closable="false"
    />

    <template v-if="plan">
      <el-row :gutter="16" class="card-gap stat-row">
        <el-col :span="8">
          <el-card shadow="never" class="mini-stat">
            <div class="mini-value">{{ jobs.length }}</div>
            <div class="mini-label">推荐方向</div>
            <div class="mini-foot">{{ jobs.length ? jobs.map((j) => j.job).filter(Boolean).join(' / ') : '暂无' }}</div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="never" class="mini-stat">
            <div class="mini-value">{{ salary.range || '—' }}</div>
            <div class="mini-label">AI 预测薪资区间</div>
            <div class="mini-foot">{{ salary.city ? `参考城市：${salary.city}` : '按简历学历 / 经验 / 技能测算' }}</div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="never" class="mini-stat">
            <div class="mini-value mini-value-sm">{{ outlook.competition || '—' }}</div>
            <div class="mini-label">竞争程度</div>
            <div class="mini-foot">{{ outlook.demand ? `岗位需求：${outlook.demand}` : '见下方就业预测' }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-card class="card-gap" shadow="never">
        <template #header>
          <div class="card-head">
            <span>推荐岗位</span>
            <span class="soft-tip">{{ jobs.length }} 个方向 · 按匹配度排序</span>
          </div>
        </template>

        <el-row :gutter="14">
          <el-col v-for="(job, index) in jobs" :key="index" :span="8">
            <div class="job-card">
              <div class="job-name">
                {{ job.job }}
                <el-tag size="small" :type="index === 0 ? 'success' : 'info'" effect="plain">
                  {{ index === 0 ? '最匹配' : '可尝试' }}
                </el-tag>
              </div>
              <div class="job-salary">{{ job.salary || '薪资待评估' }}</div>
              <div class="job-line">
                <span class="job-key">为什么匹配</span>{{ job.match_reason || '—' }}
              </div>
              <div class="job-line">
                <span class="job-key">还差什么</span>{{ job.gap || '—' }}
              </div>
            </div>
          </el-col>
          <el-col v-if="!jobs.length" :span="24">
            <el-empty description="工作流没有返回推荐岗位" />
          </el-col>
        </el-row>
      </el-card>

      <el-card class="card-gap" shadow="never">
        <template #header>
          <div class="card-head">
            <span>真实岗位链接</span>
            <span class="soft-tip">
              由工作流 W5 搜索节点实时检索招聘网站，链接来自本次生成结果 · 共 {{ jobLinks.length }} 条
            </span>
          </div>
        </template>

        <div v-if="jobLinks.length" class="link-list">
          <div v-for="(item, i) in jobLinks" :key="i" class="link-row">
            <div class="link-main">
              <div class="link-title">
                {{ item.job || '岗位待确认' }}
                <el-tag v-if="item.company && item.company !== '未知'" size="small" effect="plain">
                  {{ item.company }}
                </el-tag>
              </div>
              <div class="link-meta">
                <span v-if="item.city">{{ item.city }}</span>
                <span v-if="item.salary">{{ item.salary }}</span>
                <span v-if="item.source" class="link-reason">{{ item.source }}</span>
                <span v-if="item.reason" class="link-reason">{{ item.reason }}</span>
              </div>
            </div>
            <el-button size="small" type="primary" plain @click="openLink(item.url)">去查看</el-button>
          </div>
          <div class="soft-tip link-note">
            链接为公开搜索结果，岗位可能已关闭或已被平台下架；投递请在招聘平台内人工完成。
          </div>
        </div>
        <el-empty
          v-else
          :image-size="70"
          description="本次未检索到可用的岗位链接；推荐岗位、就业预测与薪资参考不受影响"
        />
      </el-card>

      <el-row :gutter="16" class="card-gap">
        <el-col :span="12">
          <el-card shadow="never" class="full-height">
            <template #header><span class="card-head">就业预测</span></template>
            <div class="kv"><span>行业趋势</span><em>{{ outlook.trend || '—' }}</em></div>
            <div class="kv"><span>岗位需求</span><em>{{ outlook.demand || '—' }}</em></div>
            <div class="kv"><span>竞争程度</span><em>{{ outlook.competition || '—' }}</em></div>
            <el-alert
              v-if="outlook.advice"
              class="card-gap"
              type="info"
              :closable="false"
              show-icon
              :title="'建议：' + outlook.advice"
            />
          </el-card>
        </el-col>
        <el-col :span="12">
          <el-card shadow="never" class="full-height">
            <template #header><span class="card-head">薪资预测</span></template>
            <div class="salary-range">{{ salary.range || '—' }}</div>
            <div class="kv"><span>参考城市</span><em>{{ salary.city || '—' }}</em></div>
            <div class="kv"><span>测算依据</span><em>{{ salary.basis || '—' }}</em></div>
          </el-card>
        </el-col>
      </el-row>

      <el-card class="card-gap" shadow="never">
        <template #header>
          <div class="card-head">
            <span>近期岗位薪资行情</span>
            <span class="soft-tip">{{ marketUpdated || '2026年11月' }} · 自动滚动播报，鼠标悬停暂停</span>
          </div>
        </template>

        <div v-if="hotJobs.length" class="hot-tip">
          本次推荐：<el-tag v-for="(j, i) in hotJobs" :key="i" size="small" effect="plain">{{ j }}</el-tag>
          <span class="soft-tip">下方行情表里同岗位行已高亮</span>
        </div>

        <div class="market-filter">
          <el-select v-model="filterCity" size="small" clearable placeholder="全部城市" style="width: 140px">
            <el-option v-for="city in cityOptions" :key="city" :label="city" :value="city" />
          </el-select>
          <el-select v-model="filterJob" size="small" clearable placeholder="全部岗位" style="width: 170px">
            <el-option v-for="job in jobOptions" :key="job" :label="job" :value="job" />
          </el-select>
          <div class="expect-box">
            <span class="expect-label">我的期望月薪</span>
            <el-input-number
              v-model="expectSalary"
              size="small"
              :min="0"
              :max="100"
              :step="1"
              :controls="false"
              placeholder="k"
              style="width: 84px"
            />
            <span class="expect-unit">k</span>
          </div>
          <span class="soft-tip">筛出 {{ filteredRows.length }} 条行情</span>
          <el-button class="market-add" size="small" type="primary" plain @click="openMarketCreate">
            添加行情
          </el-button>
          <el-button size="small" plain @click="marketManagerVisible = true">行情管理</el-button>
        </div>

        <div class="ticker-head">
          <span class="ticker-job">岗位</span>
          <span class="ticker-city">城市</span>
          <span class="ticker-salary">月薪区间</span>
          <span class="ticker-trend">招聘状态</span>
          <span v-if="expectSalary" class="ticker-gap">vs 期望</span>
        </div>

        <div class="ticker">
          <div class="ticker-track" :class="{ 'ticker-paused': false }">
            <div
              v-for="(item, i) in tickerRows"
              :key="'a' + i"
              class="ticker-row"
              :class="{ 'ticker-hot': isHotJob(item.job) }"
            >
              <span class="ticker-job">{{ item.job }}<a
                v-if="item.url"
                class="ticker-jump"
                :href="item.url"
                target="_blank"
                rel="noopener"
                title="打开来源网页"
                @click.stop
              >↗</a></span>
              <span class="ticker-city">{{ item.city }}</span>
              <span class="ticker-salary">{{ item.salary }}</span>
              <span
                class="ticker-trend"
                :class="item.trend && item.trend.startsWith('+') ? 'up' : item.trend && item.trend.startsWith('-') ? 'down' : 'flat'"
              >{{ item.trend }}</span>
              <span v-if="expectSalary" class="ticker-gap" :class="salaryGap(item).cls">
                {{ salaryGap(item).text }}
              </span>
            </div>
            <div v-if="!filteredRows.length" class="ticker-empty">
              当前筛选条件下没有行情数据，清空筛选再看看
            </div>
          </div>
        </div>

        <div class="soft-tip ticker-note">{{ marketNote }}</div>

        <!-- 行情新增/编辑弹窗 -->
        <el-dialog v-model="marketFormVisible" :title="marketForm.id ? '编辑行情' : '添加行情'" width="460px">
          <el-form label-width="76px">
            <el-form-item label="岗位" required>
              <el-input v-model="marketForm.job" maxlength="128" placeholder="如：Java 开发工程师（某某科技）" />
            </el-form-item>
            <el-form-item label="城市" required>
              <el-input v-model="marketForm.city" maxlength="32" placeholder="如：郑州（新增城市会自动出现在筛选里）" />
            </el-form-item>
            <el-form-item label="月薪区间">
              <el-input v-model="marketForm.salary" maxlength="64" placeholder="如 8-12K·13薪，留空显示 面议" />
            </el-form-item>
            <el-form-item label="招聘状态">
              <el-input v-model="marketForm.status" maxlength="16" placeholder="默认 在招" />
            </el-form-item>
            <el-form-item label="来源网址">
              <el-input v-model="marketForm.url" maxlength="512" placeholder="http/https 开头，填了行情行会出现 ↗ 跳转按钮" />
            </el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="marketFormVisible = false">取消</el-button>
            <el-button type="primary" :loading="marketSaving" @click="saveMarketForm">保存</el-button>
          </template>
        </el-dialog>

        <!-- 行情管理弹窗：逐行编辑 / 删除 / 打开来源 -->
        <el-dialog v-model="marketManagerVisible" title="行情管理" width="780px">
          <el-table :data="marketRows" size="small" max-height="420">
            <el-table-column prop="job" label="岗位" min-width="230" show-overflow-tooltip />
            <el-table-column prop="city" label="城市" width="70" />
            <el-table-column prop="salary" label="月薪" width="110" />
            <el-table-column prop="trend" label="状态" width="70" />
            <el-table-column label="网址" width="60">
              <template #default="{ row }">
                <a v-if="row.url" :href="row.url" target="_blank" rel="noopener">打开</a>
                <span v-else>—</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openMarketEdit(row)">编辑</el-button>
                <el-button link type="danger" size="small" @click="removeMarketRow(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <template #footer>
            <el-button size="small" type="primary" plain @click="openMarketCreate">新增一条</el-button>
            <el-button size="small" @click="marketManagerVisible = false">关闭</el-button>
          </template>
        </el-dialog>
      </el-card>
    </template>

    <el-card v-if="!plan" class="card-gap" shadow="never">
      <div class="empty-hint">
        <strong>生成后会得到三块结果</strong>
        <ul>
          <li>推荐岗位：3 个适合你的方向，每个给出匹配理由、能力缺口和对应薪资</li>
          <li>就业预测：行业趋势、岗位需求量、竞争程度，并给一条可执行建议</li>
          <li>薪资预测：按简历的学历/经验/技能给出区间、参考城市和测算依据</li>
          <li>近期就业形势：联网检索当前热门岗位、城市薪资行情与行情小结</li>
        </ul>
      </div>
    </el-card>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>推荐历史</span>
          <span class="soft-tip">
            共 {{ history.length }} 条
            <template v-if="history.length > 8">· 滚动查看全部</template>
          </span>
        </div>
      </template>

      <el-table v-loading="historyLoading" :data="history" border stripe size="small" class="history-table" max-height="360">
        <el-table-column type="index" label="序号" width="64" align="center" />
        <el-table-column label="简历" width="140">
          <template #default="{ row }">
            {{ row.resumeName || '未命名' }}
            <el-tag v-if="!row.resumeId" size="small" type="info" effect="plain">简历已删</el-tag>
            <span v-else class="id-tip">ID {{ row.resumeId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="生成时间" width="180" />
        <el-table-column label="推荐岗位" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ jobNames(row.jobsJson) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openHistory(row)">查看</el-button>
            <el-button link type="danger" size="small" @click="removeRecord(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/http'
import { onResumeChanged } from '@/utils/bus'

interface ResumeItem {
  id: number
  xingming?: string
  beijing?: string
  jingli?: string
  youshi?: string
}

interface JobItem {
  job?: string
  match_reason?: string
  gap?: string
  salary?: string
}

const resumes = ref<ResumeItem[]>([])
const resumeId = ref<number>()
const loading = ref(false)
const historyLoading = ref(false)
const message = ref('')
const messageType = ref<'success' | 'error' | 'warning' | 'info'>('info')
const history = ref<any[]>([])

const jobs = ref<JobItem[]>([])
const outlook = ref<Record<string, string>>({})
const salary = ref<Record<string, string>>({})
const market = ref<any>(null)
const plan = ref<any>(null)
/** 搜索节点返回的真实岗位链接 */
const jobLinks = ref<any[]>([])

const openLink = (url?: string) => {
  if (!url) {
    ElMessage.warning('这条结果没有链接')
    return
  }
  window.open(url, '_blank', 'noopener')
}

/** 滚动播报需要重复一份数据，实现无缝循环 */
const marketRows = computed<any[]>(() => {
  const list = market.value?.list
  return Array.isArray(list) ? list : []
})

/** 行情筛选：城市 / 岗位 */
const filterCity = ref('')
const filterJob = ref('')
/** 期望月薪（单位 k），用于和行情区间做对比 */
const expectSalary = ref<number>()

const cityOptions = computed(() => {
  const set = new Set<string>()
  marketRows.value.forEach((row) => row.city && set.add(String(row.city)))
  return Array.from(set)
})

const jobOptions = computed(() => {
  const set = new Set<string>()
  marketRows.value.forEach((row) => row.job && set.add(String(row.job)))
  return Array.from(set)
})

const filteredRows = computed(() =>
  marketRows.value.filter(
    (row) =>
      (!filterCity.value || row.city === filterCity.value) &&
      (!filterJob.value || row.job === filterJob.value),
  ),
)

const tickerRows = computed<any[]>(() => [...filteredRows.value, ...filteredRows.value])

/** 把「8-12k」这类区间拆成上下限（单位 k），解析不出来返回 null */
const parseSalaryRange = (text?: string): { low: number; high: number } | null => {
  if (!text) return null
  const nums = (text.match(/\d+(\.\d+)?/g) || []).map(Number)
  if (!nums.length) return null
  const low = nums[0]
  const high = nums.length > 1 ? nums[1] : nums[0]
  return { low, high }
}

/** 与期望月薪的对比结论 */
const salaryGap = (item: any) => {
  const range = parseSalaryRange(item.salary)
  const expect = Number(expectSalary.value)
  if (!range || !expect) return { text: '—', cls: 'flat' }
  if (range.high >= expect) {
    const over = range.high - expect
    return { text: over >= 2 ? `高于期望 ${Math.round(over)}k` : '达到期望', cls: 'up' }
  }
  return { text: `差 ${Math.round(expect - range.high)}k`, cls: 'down' }
}

const marketUpdated = computed(() => market.value?.updated || '')
const marketNote = computed(
  () => market.value?.note || '按主流招聘平台近期公开区间整理的市场参考数据，仅作趋势参考。',
)

/** 行情增删改：新增/编辑弹窗 + 管理弹窗；城市/岗位筛选选项由 marketRows 派生，增删后自动更新 */
const marketFormVisible = ref(false)
const marketManagerVisible = ref(false)
const marketSaving = ref(false)
const marketForm = reactive({ id: 0, job: '', city: '', salary: '', status: '', url: '' })

const openMarketCreate = () => {
  Object.assign(marketForm, { id: 0, job: '', city: '', salary: '', status: '', url: '' })
  marketFormVisible.value = true
}

const openMarketEdit = (row: any) => {
  Object.assign(marketForm, {
    id: Number(row.id) || 0,
    job: row.job || '',
    city: row.city || '',
    salary: row.salary || '',
    status: row.trend || row.status || '',
    url: row.url || '',
  })
  marketFormVisible.value = true
}

const saveMarketForm = async () => {
  if (!marketForm.job.trim() || !marketForm.city.trim()) {
    ElMessage.warning('岗位和城市必填')
    return
  }
  const url = marketForm.url.trim()
  if (url && !/^https?:\/\//.test(url)) {
    ElMessage.warning('网址必须以 http:// 或 https:// 开头')
    return
  }
  marketSaving.value = true
  try {
    const payload = {
      job: marketForm.job.trim(),
      city: marketForm.city.trim(),
      salary: marketForm.salary.trim(),
      status: marketForm.status.trim(),
      url,
    }
    const res: any = marketForm.id
      ? await http.put(`/career/market/${marketForm.id}`, payload)
      : await http.post('/career/market', payload)
    if (res?.code !== 0) return
    ElMessage.success(marketForm.id ? '已保存' : '已添加')
    marketFormVisible.value = false
    loadMarket()
  } finally {
    marketSaving.value = false
  }
}

const removeMarketRow = async (row: any) => {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.job || '未命名'}」这条行情？删除后城市筛选等会自动同步。`,
      '删除行情',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  const res: any = await http.delete(`/career/market/${row.id}`)
  if (res?.code !== 0) return
  ElMessage.success('已删除')
  loadMarket()
}

const loadMarket = async () => {
  try {
    const res: any = await http.get('/career/market')
    if (res?.code === 0) {
      market.value = res.data || null
    }
  } catch {
    market.value = null
  }
}

/** 本次推荐岗位名（用于在行情滚动里高亮同岗位行） */
const hotJobs = computed<string[]>(() => jobs.value.map((j) => j.job || '').filter(Boolean))

/** 把岗位名拆成关键词，用于与行情表里的岗位名做包含匹配 */
const jobTokens = (name: string) =>
  (name.match(/[\u4e00-\u9fa5]{2,}|[A-Za-z]{2,}/g) || []).filter(
    (t) => !['工程师', '开发', '岗位', '方向', '相关'].includes(t),
  )

const isHotJob = (marketJob?: string) => {
  if (!marketJob || !hotJobs.value.length) return false
  return hotJobs.value.some((job) => {
    if (marketJob.includes(job) || job.includes(marketJob)) return true
    const tokens = jobTokens(job)
    return tokens.length > 0 && tokens.some((t) => marketJob.includes(t))
  })
}

const currentResumeText = computed(() => {
  const r = resumes.value.find((item) => item.id === resumeId.value)
  if (!r) return ''
  return [r.beijing, r.jingli, r.youshi].filter(Boolean).join('\n').slice(0, 260)
})

const parseJson = (value: any) => {
  if (!value) return null
  if (typeof value === 'object') return value
  try {
    return JSON.parse(value)
  } catch {
    return null
  }
}

/** 历史行里把推荐岗位拼成一行岗位名 */
const jobNames = (jobsJson: any) => {
  const list = parseJson(jobsJson)
  if (!Array.isArray(list) || !list.length) return '—'
  return list.map((item: any) => item?.job).filter(Boolean).join(' / ')
}

const applyPlan = (row: any) => {
  plan.value = row
  const jobList = parseJson(row?.jobsJson)
  jobs.value = Array.isArray(jobList) ? jobList : []
  outlook.value = parseJson(row?.outlookJson) || {}
  salary.value = parseJson(row?.salaryJson) || {}
  const linksRaw = parseJson(row?.linksJson)
  const links = Array.isArray(linksRaw) ? linksRaw : Array.isArray(linksRaw?.job_links) ? linksRaw.job_links : []
  jobLinks.value = (Array.isArray(links) ? links : [])
    .filter((item: any) => item && (item.url || item.link))
    .map((item: any) => ({ ...item, url: item.url || item.link }))
    .slice(0, 8)
  // 行情滚动数据来自 /career/market，与单条记录无关，这里不要覆盖
}

/** 展示某条历史记录时，把简历选择器同步到该记录对应的简历，避免头部简历与下方结果不一致 */
const syncResume = (row: any) => {
  const rid = Number(row?.resumeId)
  if (!rid) return
  if (resumes.value.some((item) => Number(item.id) === rid)) {
    resumeId.value = rid
  }
}

const loadResumes = async () => {
  const res: any = await http.get('/resume/list')
  resumes.value = res?.code === 0 ? res.data || [] : []
  if (!resumeId.value && resumes.value.length) {
    resumeId.value = resumes.value[0].id
  }
}

const loadHistory = async () => {
  historyLoading.value = true
  try {
    const res: any = await http.get('/career/list')
    history.value = res?.code === 0 ? res.data || [] : []
    // 首次进入页面时，直接展示最近一次结果，避免主区域空白
    if (!plan.value && history.value.length) {
      applyPlan(history.value[0])
      syncResume(history.value[0])
    }
  } finally {
    historyLoading.value = false
  }
}

const generate = async () => {
  if (!resumeId.value) {
    ElMessage.warning('请先选择一份简历')
    return
  }
  loading.value = true
  message.value = ''
  try {
    const res: any = await http.post('/career/run', { resumeId: resumeId.value })
    if (res?.code !== 0) {
      messageType.value = 'error'
      message.value = res?.msg || '生成失败'
      return
    }
    applyPlan(res.data?.plan || {})
    if (!jobLinks.value.length) {
      messageType.value = 'warning'
      message.value = '推荐与预测已生成，本次未检索到可用的岗位链接'
      ElMessage.warning(message.value)
    } else {
      messageType.value = 'success'
      message.value = '推荐与预测已生成'
      ElMessage.success(message.value)
    }
    loadHistory()
  } catch (e: any) {
    messageType.value = 'error'
    message.value = e?.response?.data?.msg || e?.message || '生成失败，请确认工作流 W5 已配置并发布'
  } finally {
    loading.value = false
  }
}

const openHistory = (row: any) => {
  applyPlan(row)
  syncResume(row)
  message.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

const removeRecord = async (row: any) => {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.resumeName || '未命名'}」这条推荐记录？`,
      '删除推荐记录',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    const res: any = await http.delete(`/career/${row.id}`)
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
  loadMarket()
})

// 简历库入库/编辑/删除后立即同步本区块的简历下拉（单页布局下不会重新 onMounted）
const offResumeChanged = onResumeChanged(() => {
  loadResumes()
})

onBeforeUnmount(() => {
  offResumeChanged()
})
</script>

<style scoped>
.stat-row {
  margin-top: 16px;
}

.mini-stat {
  text-align: left;
}

.mini-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.2;
}

.mini-value-sm {
  font-size: 15px;
  line-height: 1.5;
}

.mini-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--ink);
}

.mini-foot {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--muted);
}

.hot-tip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 8px;
}

.ticker-row.ticker-hot {
  background: #eefaf3;
  border-radius: 6px;
}

.ticker-row.ticker-hot .ticker-job {
  font-weight: 600;
  color: #0d7a52;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.wf-tag {
  flex-shrink: 0;
  align-self: flex-start;
  margin-top: 4px;
  padding: 2px 10px;
  font-size: 12px;
  line-height: 22px;
  color: #1668dc;
  background: #f2f7ff;
  border: 1px solid #b7d4ff;
  border-radius: 4px;
  cursor: default;
}

.page-head h2 {  margin: 0 0 6px;
  font-size: 26px;
}

.page-head p {
  margin: 0;
  color: var(--muted);
  font-size: 13px;
}

.card-gap {
  margin-top: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  gap: 12px;
}

/* 推荐历史只露出一屏，剩余记录走表格内部滚轮，不把整页撑长 */
.history-table :deep(.el-scrollbar__bar.is-vertical) {
  display: block !important;
}
.history-table :deep(.el-scrollbar__thumb) {
  opacity: 0.55;
}
.history-table :deep(.el-scrollbar__thumb:hover) {
  opacity: 0.8;
}

.field-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
}

.resume-box {
  height: 96px;
  overflow-y: auto;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fafbfd;
  font-size: 12.5px;
  line-height: 1.8;
  white-space: pre-wrap;
  color: #45536a;
}

.actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.empty-hint {
  font-size: 13px;
  color: #45536a;
  line-height: 1.9;
}

.empty-hint strong {
  display: block;
  margin-bottom: 4px;
  color: var(--ink);
}

.empty-hint ul {
  margin: 0;
  padding-left: 18px;
}

.ticker-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 2px 8px;
  font-size: 12px;
  color: var(--muted);
  border-bottom: 1px solid #eef2f8;
  font-weight: 600;
}

.ticker {
  height: 176px;
  overflow: hidden;
  position: relative;
}

.ticker::before,
.ticker::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  height: 18px;
  z-index: 2;
  pointer-events: none;
}

.ticker::before {
  top: 0;
  background: linear-gradient(180deg, #fff 30%, rgba(255, 255, 255, 0));
}

.ticker::after {
  bottom: 0;
  background: linear-gradient(0deg, #fff 30%, rgba(255, 255, 255, 0));
}

.ticker-track {
  animation: ticker-up 22s linear infinite;
}

.ticker:hover .ticker-track {
  animation-play-state: paused;
}

@keyframes ticker-up {
  from {
    transform: translateY(0);
  }
  to {
    transform: translateY(-50%);
  }
}

.ticker-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 2px;
  border-bottom: 1px dashed #eef2f8;
  font-size: 12.5px;
  color: #45536a;
}

.ticker-job {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ticker-city {
  width: 54px;
  flex-shrink: 0;
  text-align: left;
  color: var(--muted);
}

.ticker-salary {
  width: 78px;
  flex-shrink: 0;
  text-align: right;
  font-weight: 700;
  color: #0f6b4b;
}

.ticker-trend {
  width: 50px;
  flex-shrink: 0;
  text-align: center;
  font-size: 11px;
  line-height: 18px;
  border-radius: 9px;
}

.ticker-trend.up {
  color: #c0392b;
  background: #fdf0ee;
}

.ticker-trend.down {
  color: #1e7e34;
  background: #eef8f0;
}

.ticker-trend.flat {
  color: #6b7789;
  background: #f2f4f7;
}

.ticker-gap {
  width: 92px;
  flex-shrink: 0;
  text-align: center;
  font-size: 11px;
  line-height: 18px;
  border-radius: 9px;
}

.ticker-gap.up {
  color: #0f6b4b;
  background: #eefaf3;
}

.ticker-gap.down {
  color: #b57c19;
  background: #fff6e8;
}

.ticker-gap.flat {
  color: #6b7789;
  background: #f2f4f7;
}

.ticker-empty {
  padding: 30px 0;
  text-align: center;
  font-size: 12px;
  color: var(--muted);
}

.market-filter {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.market-add {
  margin-left: auto;
}

/* 行情行内跳转来源网页的按钮 */
.ticker-jump {
  margin-left: 6px;
  color: var(--el-color-primary);
  text-decoration: none;
  font-size: 12px;
}

.ticker-jump:hover {
  text-decoration: underline;
}

.expect-box {
  display: flex;
  align-items: center;
  gap: 6px;
}

.expect-label {
  font-size: 12px;
  color: var(--muted);
}

.expect-unit {
  font-size: 12px;
  color: var(--muted);
}

.ticker-note {
  margin-top: 10px;
  font-size: 11.5px;
}

/* 真实岗位链接 */
.link-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.link-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.link-row:hover {
  border-color: var(--brand, #3b82f6);
  box-shadow: 0 2px 10px rgba(59, 130, 246, 0.08);
}

.link-main {
  min-width: 0;
}

.link-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text, #1f2937);
}

.link-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.link-reason {
  flex-basis: 100%;
}

.link-note {
  margin-top: 4px;
  font-size: 11.5px;
}

.job-card {
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 14px 16px;
  height: 100%;
  min-height: 200px;
  background: linear-gradient(180deg, #f8fbff 0%, #fff 60%);
}

.job-name {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--ink);
  display: flex;
  align-items: flex-start;
  gap: 8px;
  line-height: 1.45;
  min-height: 46px;
}

.job-salary {
  margin: 6px 0 10px;
  font-size: 18px;
  font-weight: 700;
  color: #1668dc;
}

.job-line {
  font-size: 12.5px;
  line-height: 1.8;
  color: #4a5768;
  margin-bottom: 6px;
}

.job-key {
  display: inline-block;
  margin-right: 6px;
  color: var(--muted);
}

.kv {
  display: flex;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px dashed #eef2f8;
  font-size: 13px;
}

.kv span {
  width: 76px;
  flex-shrink: 0;
  color: var(--muted);
}

.kv em {
  font-style: normal;
  line-height: 1.8;
  color: #35414f;
}

.salary-range {
  font-size: 30px;
  font-weight: 700;
  color: #0f6b4b;
  margin: 6px 0 14px;
}

.full-height {
  height: 100%;
}

.id-tip {
  margin-left: 6px;
  font-size: 11px;
  color: var(--muted);
}
</style>
