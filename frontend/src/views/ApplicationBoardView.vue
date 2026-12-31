<template>
  <div class="pane">
    <div class="pane-bar">
      <el-button size="small" @click="loadAll">刷新</el-button>
      <el-button type="primary" size="small" @click="openEditor()">新增投递</el-button>
    </div>

    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ stats.total ?? 0 }}</div>
          <div class="mini-label">累计投递</div>
          <div class="mini-foot">含待投递与已挂</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ stats.offerRate ?? 0 }}<small>%</small></div>
          <div class="mini-label">Offer 转化率</div>
          <div class="mini-foot">Offer 数 / 已投递之后的总数</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ stageCount('first') + stageCount('second') }}</div>
          <div class="mini-label">在面场次</div>
          <div class="mini-foot">一面 + 二面</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ stageCount('rejected') }}</div>
          <div class="mini-label">已挂</div>
          <div class="mini-foot">点开卡片可写复盘备注</div>
        </el-card>
      </el-col>
    </el-row>

    <div class="board" v-loading="loading">
      <div
        v-for="col in columns"
        :key="col.key"
        class="column"
        :class="{ 'drop-active': dragOverStage === col.key }"
        @dragover.prevent="dragOverStage = col.key"
        @dragleave="dragOverStage = ''"
        @drop.prevent="onDrop(col.key)"
      >
        <div class="column-head">
          <span class="column-name">{{ col.name }}</span>
          <span class="column-count">{{ col.items.length }}</span>
        </div>

        <div class="column-body">
          <div
            v-for="item in col.items"
            :key="item.id"
            class="app-card"
            draggable="true"
            @dragstart="onDragStart(item)"
            @dragend="dragId = undefined; dragOverStage = ''"
            @click="openEditor(item)"
          >
            <div class="card-top">
              <span class="company">{{ item.company }}</span>
              <el-tag v-if="item.salary" size="small" effect="plain">{{ item.salary }}</el-tag>
            </div>
            <div class="job">{{ item.jobTitle }}</div>
            <div class="meta">
              <span v-if="item.resumeName">{{ item.resumeName }}</span>
              <span v-if="item.channel">{{ item.channel }}</span>
              <span v-if="item.applyDate">· {{ item.applyDate }}</span>
            </div>
            <div v-if="item.note" class="note">{{ item.note }}</div>
          </div>

          <div v-if="!col.items.length" class="column-empty">拖到这里</div>
        </div>
      </div>
    </div>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>渠道分布</span>
          <span class="soft-tip">共 {{ stats.total ?? 0 }} 条投递</span>
        </div>
      </template>
      <TableSkeleton v-if="loading" :rows="3" :cols="5" />
      <EmptyState
        v-else-if="!list.length"
        title="还没有投递记录"
        hint="把投出去的岗位记一笔，进度会自动统计到统计卡和漏斗图"
        action-text="新增投递"
        @action="openCreate"
      />
      <div v-if="stats.channels && stats.channels.length" class="channel-row">
        <div v-for="c in stats.channels" :key="c.name" class="channel-chip">
          <span>{{ c.name }}</span>
          <strong>{{ c.count }}</strong>
        </div>
      </div>
      <span v-else class="soft-tip">还没有渠道数据，新增记录时填「来源渠道」就会统计在这里</span>
    </el-card>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>全部投递记录</span>
          <span class="soft-tip">表格视图，方便批量核对</span>
        </div>
      </template>
      <el-table :data="list" border stripe size="small">
        <el-table-column type="index" label="序号" width="64" align="center" />
        <el-table-column prop="company" label="公司" min-width="140" show-overflow-tooltip />
        <el-table-column prop="jobTitle" label="岗位" min-width="160" show-overflow-tooltip />
        <el-table-column label="阶段" width="100" align="center">
          <template #default="{ row }">
            <span class="stage-badge" :class="row.stage">{{ stageName(row.stage) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="channel" label="渠道" width="90" />
        <el-table-column prop="salary" label="薪资" width="100" />
        <el-table-column label="简历" width="120">
          <template #default="{ row }">
            {{ row.resumeName || '—' }}
            <el-tag v-if="row.resumeName && !row.resumeId" size="small" type="info" effect="plain">简历已删</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="applyDate" label="投递日期" width="110" />
        <el-table-column prop="note" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEditor(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑投递' : '新增投递'" width="560px">
      <el-form label-width="90px">
        <el-form-item label="公司" required>
          <el-input v-model="form.company" placeholder="如：某某科技有限公司" maxlength="128" />
        </el-form-item>
        <el-form-item label="岗位" required>
          <el-input v-model="form.jobTitle" placeholder="如：Java 后端开发工程师" maxlength="128" />
        </el-form-item>
        <el-form-item label="阶段">
          <el-select v-model="form.stage" style="width: 100%">
            <el-option v-for="col in columns" :key="col.key" :label="col.name" :value="col.key" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联简历">
          <el-select v-model="form.resumeId" placeholder="可不选" clearable style="width: 100%">
            <el-option
              v-for="r in resumes"
              :key="r.id"
              :label="`${r.xingming}（ID ${r.id}）`"
              :value="r.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="渠道">
          <el-input v-model="form.channel" placeholder="Boss / 官网 / 内推 / 招聘会" maxlength="32" />
        </el-form-item>
        <el-form-item label="薪资区间">
          <el-input v-model="form.salary" placeholder="如：6-10K" maxlength="32" />
        </el-form-item>
        <el-form-item label="投递日期">
          <el-date-picker v-model="form.applyDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.note" type="textarea" :rows="3" maxlength="512" show-word-limit placeholder="面试问题、HR 反馈、复盘要点" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/http'
import { onResumeChanged } from '@/utils/bus'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'

interface AppItem {
  id?: number
  resumeId?: number | null
  resumeName?: string
  company?: string
  jobTitle?: string
  stage?: string
  channel?: string
  salary?: string
  applyDate?: string
  note?: string
}

const STAGES = [
  { key: 'to_apply', name: '待投递' },
  { key: 'applied', name: '已投递' },
  { key: 'first', name: '一面' },
  { key: 'second', name: '二面' },
  { key: 'offer', name: 'Offer' },
  { key: 'rejected', name: '已挂' },
]

const loading = ref(false)
const saving = ref(false)
const list = ref<AppItem[]>([])
const resumes = ref<any[]>([])
const stats = ref<any>({})
const dialogVisible = ref(false)
const editingId = ref<number>()
const dragId = ref<number>()
const dragOverStage = ref('')

const form = reactive<AppItem>({
  company: '',
  jobTitle: '',
  stage: 'to_apply',
  resumeId: undefined,
  channel: '',
  salary: '',
  applyDate: '',
  note: '',
})

const columns = computed(() =>
  STAGES.map((stage) => ({
    ...stage,
    items: list.value.filter((item) => (item.stage || 'to_apply') === stage.key),
  })),
)

const stageName = (stage?: string) => STAGES.find((s) => s.key === stage)?.name || '待投递'

const stageCount = (stage: string) => {
  const row = (stats.value.stages || []).find((s: any) => s.key === stage)
  return row?.count ?? 0
}

const loadAll = async () => {
  loading.value = true
  try {
    const [listRes, statsRes, resumeRes]: any[] = await Promise.all([
      http.get('/application/list'),
      http.get('/application/stats'),
      http.get('/resume/list'),
    ])
    list.value = listRes?.code === 0 ? listRes.data || [] : []
    stats.value = statsRes?.code === 0 ? statsRes.data || {} : {}
    resumes.value = resumeRes?.code === 0 ? resumeRes.data || [] : []
  } finally {
    loading.value = false
  }
}

const fill = (item?: AppItem | null) => {
  form.company = item?.company || ''
  form.jobTitle = item?.jobTitle || ''
  form.stage = item?.stage || 'to_apply'
  form.resumeId = item?.resumeId ?? undefined
  form.channel = item?.channel || ''
  form.salary = item?.salary || ''
  form.applyDate = item?.applyDate || ''
  form.note = item?.note || ''
}

const openEditor = (item?: AppItem) => {
  editingId.value = item?.id
  fill(item || null)
  dialogVisible.value = true
}

/** 空态按钮：新增一条投递 */
const openCreate = () => openEditor()

const save = async () => {
  if (!form.company?.trim() || !form.jobTitle?.trim()) {
    ElMessage.warning('公司和岗位必填')
    return
  }
  saving.value = true
  try {
    const payload = { ...form }
    const res: any = editingId.value
      ? await http.put(`/application/${editingId.value}`, payload)
      : await http.post('/application/save', payload)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '保存失败')
      return
    }
    ElMessage.success(editingId.value ? '已更新' : '已新增')
    dialogVisible.value = false
    loadAll()
  } finally {
    saving.value = false
  }
}

const remove = async (row: AppItem) => {
  try {
    await ElMessageBox.confirm(`确认删除「${row.company} · ${row.jobTitle}」这条投递记录？`, '删除投递', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  const res: any = await http.delete(`/application/${row.id}`)
  if (res?.code !== 0) {
    ElMessage.error(res?.msg || '删除失败')
    return
  }
  ElMessage.success('已删除')
  loadAll()
}

const onDragStart = (item: AppItem) => {
  dragId.value = item.id
}

const onDrop = async (stage: string) => {
  const id = dragId.value
  dragOverStage.value = ''
  dragId.value = undefined
  if (!id) return
  const target = list.value.find((item) => item.id === id)
  if (target && (target.stage || 'to_apply') === stage) return
  const res: any = await http.put(`/application/${id}/stage`, null, { params: { stage } })
  if (res?.code !== 0) {
    ElMessage.error(res?.msg || '移动失败')
    return
  }
  ElMessage.success(`已移动到「${stageName(stage)}」`)
  loadAll()
}

onMounted(() => {
  loadAll()
  // 简历库入库/编辑/删除后立即同步投递看板的简历关联数据
  const offResumeChanged = onResumeChanged(loadAll)
  onBeforeUnmount(offResumeChanged)
})
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.page-head h2 {
  margin: 0 0 6px;
  font-size: 22px;
}

.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--muted);
}

.head-actions {
  display: flex;
  gap: 8px;
}

.stat-row {
  margin-bottom: 16px;
}

.mini-stat {
  text-align: left;
}

.mini-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--brand-dark);
}

.mini-value small {
  font-size: 13px;
}

.mini-label {
  margin-top: 4px;
  font-size: 13px;
}

.mini-foot {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--muted);
}

.board {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.column {
  background: #f6f9fd;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 10px;
  min-height: 320px;
  display: flex;
  flex-direction: column;
  transition: border-color 0.15s, background 0.15s;
}

.column.drop-active {
  border-color: #1668dc;
  background: #eef5ff;
}

.column-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.column-name {
  font-size: 13px;
  font-weight: 600;
}

.column-count {
  font-size: 11px;
  color: #fff;
  background: #b6c6da;
  border-radius: 8px;
  padding: 0 6px;
}

.column-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.app-card {
  background: #fff;
  border: 1px solid #e3ebf5;
  border-radius: 8px;
  padding: 9px 10px;
  cursor: grab;
  box-shadow: 0 1px 2px rgba(15, 40, 80, 0.04);
}

.app-card:active {
  cursor: grabbing;
}

.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.company {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.job {
  margin-top: 3px;
  font-size: 12px;
  color: #3c4757;
}

.meta {
  margin-top: 4px;
  font-size: 11px;
  color: var(--muted);
  display: flex;
  flex-wrap: wrap;
  gap: 3px;
}

.note {
  margin-top: 5px;
  font-size: 11px;
  color: #7a8aa0;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.column-empty {
  border: 1px dashed #dbe5f2;
  border-radius: 8px;
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #a9b6c6;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  gap: 12px;
}

.channel-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.channel-chip {
  display: flex;
  align-items: center;
  gap: 6px;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 12px;
  color: #3c4757;
}

.channel-chip strong {
  color: var(--brand-dark);
}

.stage-badge {
  display: inline-block;
  font-size: 11.5px;
  padding: 1px 8px;
  border-radius: 8px;
  background: #f2f6fc;
  color: #55637a;
  border: 1px solid #dde7f4;
}

.stage-badge.applied {
  background: #f3f8ff;
  color: #1668dc;
  border-color: #cfe1fb;
}

.stage-badge.first,
.stage-badge.second {
  background: #fdf8ec;
  color: #9a6a00;
  border-color: #f0dfb9;
}

.stage-badge.offer {
  background: #f2faf6;
  color: #1a7a4f;
  border-color: #c4e6d4;
}

.stage-badge.rejected {
  background: #fdf3f3;
  color: #b23b3b;
  border-color: #f0cdcd;
}

@media (max-width: 1200px) {
  .board {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
