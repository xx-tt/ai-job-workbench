<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>Prompt 评测台</h2>
        <p>
          把 Prompt 里的「纯 JSON、字段一致、数组非空、不编造、第一人称」软约束转成可量化的字段合规率与回归用例，
          支持样例离线评测与真实工作流在线评测两种模式。
        </p>
      </div>
      <div class="head-right">
        <el-select v-model="scene" size="small" clearable placeholder="全部场景" style="width: 120px">
          <el-option v-for="s in scenes" :key="s" :label="s" :value="s" />
        </el-select>
        <el-select v-model="mode" size="small" style="width: 148px">
          <el-option label="样例回归（离线）" value="sample" />
          <el-option label="真实工作流（在线）" value="live" />
        </el-select>
        <el-button type="primary" size="small" :loading="evaluating" @click="runEval">运行评测</el-button>
      </div>
    </div>

    <el-row :gutter="14">
      <el-col :span="5" v-for="card in overviewCards" :key="card.label">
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
          <span>本轮评测结果</span>
          <span v-if="lastResult" class="soft-tip">
            模式：{{ lastResult.mode === 'live' ? '真实工作流' : '样例回归' }}
            · 通过 {{ lastResult.passed }}/{{ lastResult.total }}
            <span v-if="lastResult.liveFallbacks"> · {{ lastResult.liveFallbacks }} 条回退样例</span>
          </span>
        </div>
      </template>
      <EmptyState
        v-if="!lastResult"
        title="还没有运行评测"
        hint="点右上角「运行评测」，对 W1~W5 的输出契约与历史问题用例做一次回归"
      />
      <template v-else>
        <el-row :gutter="14" class="res-summary">
          <el-col :span="6">
            <div class="metric-label">通过率</div>
            <div class="metric-value" :class="lastResult.passRate >= 80 ? 'good' : 'bad'">{{ lastResult.passRate }}%</div>
          </el-col>
          <el-col :span="6">
            <div class="metric-label">平均字段合规率</div>
            <div class="metric-value">{{ lastResult.avgCompliance }}%</div>
          </el-col>
          <el-col :span="12">
            <div class="metric-label">高频问题</div>
            <div class="issue-tags">
              <el-tag v-for="item in lastResult.topIssues" :key="item.issue" size="small" type="warning" effect="plain">
                {{ item.issue }} ×{{ item.count }}
              </el-tag>
              <span v-if="!lastResult.topIssues?.length" class="soft-tip">无违规项，全部通过</span>
            </div>
          </el-col>
        </el-row>

        <el-table :data="lastResult.details" size="small" border stripe class="card-gap">
          <el-table-column prop="scene" label="场景" width="70" align="center" />
          <el-table-column prop="caseName" label="评测用例" min-width="180" />
          <el-table-column prop="caseType" label="类型" width="110">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ caseTypeLabel(row.caseType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="version" label="版本" width="80" align="center" />
          <el-table-column label="结果" width="90" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.passed ? 'success' : 'danger'">
                {{ row.passed ? '通过' : '未通过' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="合规率" width="130">
            <template #default="{ row }">
              <el-progress :percentage="row.complianceRate" :stroke-width="8" :show-text="false" />
              <span class="soft-tip">{{ row.complianceRate }}%</span>
            </template>
          </el-table-column>
          <el-table-column label="问题明细" min-width="200">
            <template #default="{ row }">
              <el-tag v-for="issue in row.issues" :key="issue" size="small" type="danger" effect="plain" class="issue-chip">
                {{ issue }}
              </el-tag>
              <span v-if="!row.issues?.length" class="soft-tip">字段完整、格式合规</span>
            </template>
          </el-table-column>
        </el-table>
      </template>
    </el-card>

    <el-row :gutter="14" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>Prompt 版本与输出契约</span>
              <el-button link type="primary" size="small" @click="dialogVisible = true">新增版本</el-button>
            </div>
          </template>
          <el-table :data="versions" size="small" border stripe>
            <el-table-column prop="scene" label="场景" width="64" align="center" />
            <el-table-column prop="version" label="版本" width="76" align="center" />
            <el-table-column prop="title" label="说明" min-width="180" show-overflow-tooltip />
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'active' ? 'success' : 'info'">
                  {{ row.status === 'active' ? '启用' : '归档' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="expand-box">
                  <div class="expand-title">系统提示词模板</div>
                  <pre class="raw-json">{{ row.systemPrompt }}</pre>
                  <div class="expand-title">输出字段契约</div>
                  <pre class="raw-json">{{ prettyJson(row.constraintsJson) }}</pre>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>评测用例（含历史问题回归）</span>
              <span class="soft-tip">共 {{ cases.length }} 条</span>
            </div>
          </template>
          <el-table :data="cases" size="small" border stripe>
            <el-table-column prop="scene" label="场景" width="64" align="center" />
            <el-table-column prop="name" label="用例名称" min-width="180" show-overflow-tooltip />
            <el-table-column prop="caseType" label="类型" width="110">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ caseTypeLabel(row.caseType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="expand-box">
                  <div class="expand-title">样例输出</div>
                  <pre class="raw-json">{{ row.sampleOutput || '（留空，live 模式将调用真实工作流）' }}</pre>
                  <div class="expand-title">期望断言</div>
                  <pre class="raw-json">{{ prettyJson(row.expectedJson) }}</pre>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="dialogVisible" title="新增 Prompt 版本" width="560px">
      <el-form :model="form" label-width="90px" size="small">
        <el-form-item label="场景">
          <el-select v-model="form.scene" style="width: 100%">
            <el-option v-for="s in scenes" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="版本号"><el-input v-model="form.version" placeholder="如 v2.0" /></el-form-item>
        <el-form-item label="版本说明"><el-input v-model="form.title" placeholder="简述本次 Prompt 调整" /></el-form-item>
        <el-form-item label="提示词模板">
          <el-input v-model="form.systemPrompt" type="textarea" :rows="3" placeholder="支持 {{var}} 变量占位" />
        </el-form-item>
        <el-form-item label="输出契约 JSON">
          <el-input v-model="form.constraintsJson" type="textarea" :rows="3" placeholder='{"requiredFields":["score"],"rules":["no_code_fence"]}' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button size="small" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" size="small" :loading="saving" @click="saveVersion">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'

const scenes = ['W1', 'W2', 'W3', 'W4', 'W5']
const scene = ref('')
const mode = ref('sample')
const evaluating = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const overview = ref<any>({})
const versions = ref<any[]>([])
const cases = ref<any[]>([])
const lastResult = ref<any>(null)

const form = reactive({
  scene: 'W1',
  version: '',
  title: '',
  systemPrompt: '',
  constraintsJson: '{"requiredFields":[],"rules":["no_code_fence","pure_json"]}',
})

const overviewCards = computed(() => [
  { label: 'Prompt 版本', value: overview.value.versionCount ?? 0, foot: '覆盖 W1~W5 场景' },
  { label: '评测用例', value: overview.value.caseCount ?? 0, foot: '含幻觉/视角回归用例' },
  { label: '累计评测', value: overview.value.runCount ?? 0, foot: '逐条落库可追溯' },
  { label: '最近通过率', value: `${overview.value.recentPassRate ?? 0}%`, foot: `平均合规 ${overview.value.avgCompliance ?? 0}%` },
])

const caseTypeLabel = (type: string) =>
  ({ contract: '字段契约', hallucination: '幻觉回归', perspective: '视角回归', boundary: '边界值' }[type] || type)

const prettyJson = (text?: string) => {
  if (!text) return ''
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

const loadData = async () => {
  const query = scene.value ? `?scene=${scene.value}` : ''
  const [ov, vs, cs] = await Promise.all([
    http.get('/prompt-lab/overview'),
    http.get(`/prompt-lab/versions${query}`),
    http.get(`/prompt-lab/cases${query}`),
  ])
  overview.value = ov.data || {}
  versions.value = vs.data || []
  cases.value = cs.data || []
}

const runEval = async () => {
  evaluating.value = true
  try {
    const params = new URLSearchParams({ mode: mode.value })
    if (scene.value) params.set('scene', scene.value)
    const res: any = await http.post(`/prompt-lab/eval?${params.toString()}`)
    lastResult.value = res.data
    ElMessage.success(`评测完成：通过 ${res.data.passed}/${res.data.total} · 平均合规 ${res.data.avgCompliance}%`)
    await loadData()
  } finally {
    evaluating.value = false
  }
}

const saveVersion = async () => {
  saving.value = true
  try {
    const res: any = await http.post('/prompt-lab/versions', form)
    if (res.code === 0) {
      ElMessage.success('Prompt 版本已保存')
      dialogVisible.value = false
      await loadData()
    }
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.head-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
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

.res-summary {
  padding: 4px 0 6px;
}

.metric-label {
  font-size: 12px;
  color: var(--muted);
}

.metric-value {
  font-size: 24px;
  font-weight: 700;
  margin-top: 2px;
  color: var(--brand-dark);
}

.metric-value.good {
  color: #1a7a4f;
}

.metric-value.bad {
  color: #b23b3b;
}

.issue-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 6px;
}

.issue-chip {
  margin: 2px 4px 2px 0;
}

.expand-box {
  padding: 6px 12px;
}

.expand-title {
  font-size: 12px;
  color: var(--muted);
  margin: 8px 0 4px;
}

.raw-json {
  max-height: 190px;
  font-family: Consolas, 'Courier New', monospace;
}
</style>
