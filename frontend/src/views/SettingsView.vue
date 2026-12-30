<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>设置与自检</h2>
        <p>一眼看清当前的运行环境、外部依赖配置情况和接口清单，出问题先在这里自检。</p>
      </div>
      <div class="head-right">
        <span class="soft-tip">版本 v{{ info.version || '—' }}</span>
        <el-button size="small" type="primary" :loading="checking" @click="runCheck">
          {{ checking ? '检查中...' : '重新自检' }}
        </el-button>
      </div>
    </div>

    <el-row :gutter="14">
      <el-col :span="8">
        <el-card shadow="never" class="ov-card">
          <div class="ov-label">服务版本</div>
          <div class="ov-value">v{{ info.version || '—' }}</div>
          <div class="ov-foot">服务时间 {{ shorten(info.serverTime) }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="ov-card">
          <div class="ov-label">数据库</div>
          <div class="ov-value small">{{ info.dbName || '—' }}</div>
          <div class="ov-foot">{{ info.dbUrl || '—' }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="ov-card">
          <div class="ov-label">自检结果</div>
          <div class="ov-value" :class="check.allPassed ? 'ok' : check.failed ? 'bad' : ''">
            {{ check.passed ?? '—' }} / {{ check.total ?? '—' }}
          </div>
          <div class="ov-foot">{{ check.allPassed ? '全部通过' : check.failed ? `有 ${check.failed} 项未通过` : '尚未检查' }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="card-gap">
      <template #header>
        <div class="card-head">
          <span>逐项自检</span>
          <span class="soft-tip">检查时间 {{ shorten(check.checkedAt) }}</span>
        </div>
      </template>
      <TableSkeleton v-if="checking && !check.items?.length" :rows="4" :cols="4" />
      <div v-else class="check-list">
        <div v-for="item in check.items || []" :key="item.key" class="check-item"
             :class="{ bad: !item.ok && !item.optional, warn: !item.ok && item.optional }">
          <span class="check-dot" :class="item.ok ? 'ok' : (item.optional ? 'warn' : 'bad')">
            {{ item.ok ? '✓' : (item.optional ? 'i' : '!') }}
          </span>
          <div class="check-main">
            <div class="check-name">{{ item.name }}</div>
            <div class="check-detail">{{ item.detail }}</div>
          </div>
          <span v-if="item.ms" class="check-ms">{{ item.ms }}ms</span>
        </div>
        <EmptyState v-if="!check.items?.length" title="还没有自检结果" hint="点右上角「重新自检」执行一次" />
      </div>
    </el-card>

    <el-row :gutter="14" class="card-gap">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>扣子工作流</span>
              <div class="head-inline">
                <span class="soft-tip">{{ info.coze?.tokenConfigured ? 'PAT 已配置' : 'PAT 未配置' }}</span>
                <el-button size="small" :loading="diagnosing" @click="runCozeDiagnose">检测连通性</el-button>
              </div>
            </div>
          </template>
          <el-table :data="info.coze?.workflows || []" size="small" border>
            <el-table-column prop="code" label="编号" width="70" align="center" />
            <el-table-column prop="name" label="用途" width="110" />
            <el-table-column prop="id" label="工作流 ID">
              <template #default="{ row }">
                <span class="mono" :class="{ muted: !row.id }">{{ row.id || '未配置' }}</span>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="cozeDiag" class="diag-box" :class="cozeDiag.ok ? 'diag-ok' : 'diag-bad'">
            <div class="diag-title">{{ cozeDiag.ok ? '✓ 扣子连接正常' : '! 扣子连接异常' }}</div>
            <div v-if="cozeDiag.tokenDetail">{{ cozeDiag.tokenDetail }}</div>
            <div v-if="cozeDiag.detail">{{ cozeDiag.detail }}</div>
            <div v-if="cozeDiag.hint" class="diag-hint">处理建议：{{ cozeDiag.hint }}</div>
            <div v-if="cozeDiag.debugUrl" class="diag-hint">
              调试链接：<a :href="cozeDiag.debugUrl" target="_blank" rel="noreferrer">查看扣子执行详情</a>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span class="card-head">数据表行数</span></template>
          <el-table :data="tableRows" size="small" border>
            <el-table-column prop="name" label="表名" width="180" />
            <el-table-column prop="rows" label="行数" width="80" align="center" />
            <el-table-column prop="tag" label="说明">
              <template #default="{ row }">
                <span class="soft-tip">{{ row.tag }}</span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="card-gap">
      <template #header>
        <div class="card-head">
          <span>接口清单</span>
          <span class="soft-tip">后端同时暴露 /xxx 与 /api/xxx 两套映射，前端统一走 /api</span>
        </div>
      </template>
      <el-table :data="apiRows" size="small" border stripe max-height="420">
        <el-table-column prop="method" label="方法" width="80" align="center">
          <template #default="{ row }">
            <span class="method" :class="row.method.toLowerCase()">{{ row.method }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="path" label="路径" width="280">
          <template #default="{ row }"><span class="mono">{{ row.path }}</span></template>
        </el-table-column>
        <el-table-column prop="desc" label="说明" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'

const info = ref<any>({})
const check = ref<any>({ items: [] })
const checking = ref(false)
const diagnosing = ref(false)
const cozeDiag = ref<any>(null)

const tableRows = computed(() => {
  const counts = info.value.tables || {}
  const remarks: Record<string, string> = {
    jb_resume: '简历库',
    jb_job_match: '岗位匹配',
    jb_interview: '模拟面试',
    jb_weekly_report: '求职周报',
    jb_career_plan: '岗位推荐',
    jb_jd_library: 'JD 模板库',
    jb_application: '投递追踪',
    jb_skill_gap: '技能缺口',
  }
  return Object.keys(counts).map((name) => ({
    name,
    rows: counts[name] ?? 0,
    tag: remarks[name] || '',
  }))
})

const apiRows = [
  { method: 'GET', path: '/api/health', desc: '健康检查' },
  { method: 'GET', path: '/api/system/info', desc: '运行环境与配置概览' },
  { method: 'GET', path: '/api/system/selfcheck', desc: '逐项自检' },
  { method: 'GET', path: '/api/system/coze-diagnose', desc: '扣子 PAT / 工作流连通性诊断' },
  { method: 'GET', path: '/api/analytics/summary', desc: '数据分析聚合' },
  { method: 'GET', path: '/api/resume/list', desc: '简历列表' },
  { method: 'POST', path: '/api/resume/upload?preview=true', desc: '上传解析（预览不入库）' },
  { method: 'POST', path: '/api/resume/save', desc: '确认入库' },
  { method: 'PUT', path: '/api/resume/{id}', desc: '在线编辑简历' },
  { method: 'DELETE', path: '/api/resume/{id}', desc: '删除简历（同时解绑投递）' },
  { method: 'GET', path: '/api/jd/list', desc: 'JD 库列表' },
  { method: 'POST', path: '/api/jd/save', desc: '新增 JD' },
  { method: 'PUT', path: '/api/jd/{id}', desc: '修改 JD' },
  { method: 'DELETE', path: '/api/jd/{id}', desc: '删除 JD' },
  { method: 'GET', path: '/api/application/list', desc: '投递列表（可按阶段筛选）' },
  { method: 'GET', path: '/api/application/stats', desc: '投递阶段统计' },
  { method: 'PUT', path: '/api/application/{id}/stage', desc: '拖拽换阶段' },
  { method: 'GET', path: '/api/skill/gaps', desc: '技能缺口聚合' },
  { method: 'POST', path: '/api/skill/toggle', desc: '勾选已补齐' },
  { method: 'GET', path: '/api/match/list', desc: '匹配历史' },
  { method: 'POST', path: '/api/match/run', desc: '执行岗位匹配（W2）' },
  { method: 'GET', path: '/api/interview/list', desc: '面试历史' },
  { method: 'GET', path: '/api/career/list', desc: '岗位推荐历史' },
  { method: 'GET', path: '/api/dashboard/stats', desc: '看板统计' },
  { method: 'POST', path: '/api/dashboard/report', desc: '生成 AI 周报（W4）' },
]

const shorten = (value?: string) => {
  if (!value) return '—'
  return value.replace('T', ' ')
}

const runCheck = async () => {
  checking.value = true
  try {
    const res: any = await http.get('/system/selfcheck')
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '自检失败')
      return
    }
    check.value = res.data || {}
    if (res.data?.allPassed) {
      const w = res.data?.warnings ?? 0
      ElMessage.success(w ? `必检项全部通过（另有 ${w} 项可选提示）` : '自检全部通过')
    } else {
      ElMessage.warning(`有 ${res.data?.failed ?? 0} 项需要处理`)
    }
  } catch {
    /* 拦截器已提示 */
  } finally {
    checking.value = false
  }
}

const runCozeDiagnose = async () => {
  diagnosing.value = true
  try {
    const res: any = await http.get('/system/coze-diagnose', { timeout: 90000 })
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '诊断失败')
      return
    }
    cozeDiag.value = res.data || {}
    if (cozeDiag.value.ok) {
      ElMessage.success('扣子连接正常')
    } else {
      ElMessage.warning('扣子连接异常，请按下方建议处理')
    }
  } catch {
    /* 拦截器已提示 */
  } finally {
    diagnosing.value = false
  }
}

const loadInfo = async () => {
  const res: any = await http.get('/system/info')
  if (res?.code === 0) info.value = res.data || {}
}

onMounted(async () => {
  await loadInfo()
  await runCheck()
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

.ov-label {
  font-size: 12.5px;
  color: var(--muted);
}

.ov-value {
  margin-top: 6px;
  font-size: 24px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.2;
}

.ov-value.small {
  font-size: 18px;
}

.ov-value.ok {
  color: #1a9c6b;
}

.ov-value.bad {
  color: #c0392b;
}

.ov-foot {
  margin-top: 5px;
  font-size: 11.5px;
  color: var(--muted);
  word-break: break-all;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}

.check-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.check-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid #e6f4ea;
  background: #f8fdf9;
  border-radius: 10px;
}

.check-item.bad {
  border-color: #f7dcd8;
  background: #fdf7f6;
}

.check-item.warn {
  border-color: #f6e6c8;
  background: #fdfaf3;
}

.check-dot {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
  background: #1a9c6b;
}

.check-dot.bad {
  background: #c0392b;
}

.check-dot.warn {
  background: #b7791f;
}

.check-main {
  flex: 1;
  min-width: 0;
}

.check-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.check-detail {
  font-size: 11.5px;
  color: var(--muted);
  margin-top: 2px;
  word-break: break-all;
}

.check-ms {
  font-size: 11px;
  color: var(--muted);
}

.mono {
  font-family: Consolas, 'Courier New', monospace;
  font-size: 11.5px;
  color: #3c4757;
  word-break: break-all;
}

.mono.muted {
  color: #c0392b;
}

.method {
  font-size: 11px;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 4px;
  background: #eef4ff;
  color: #1668dc;
}

.method.post {
  background: #eefaf3;
  color: #1a9c6b;
}

.method.put {
  background: #fff6e8;
  color: #b57c19;
}

.method.delete {
  background: #fdf0ee;
  color: #c0392b;
}

.head-inline {
  display: flex;
  align-items: center;
  gap: 8px;
}

.diag-box {
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.7;
  word-break: break-all;
}

.diag-ok {
  background: #eefaf3;
  border: 1px solid #bfe8d5;
  color: #1b6f4b;
}

.diag-bad {
  background: #fdf0ee;
  border: 1px solid #f3cec7;
  color: #a33a2b;
}

.diag-title {
  font-weight: 700;
  margin-bottom: 2px;
}

.diag-hint {
  margin-top: 4px;
  opacity: 0.92;
}
</style>
