<template>
  <div class="pane">
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span>上传并解析</span>
          <span class="soft-tip">支持多选 PDF，单文件建议 10MB 以内；解析耗时约 20~60 秒</span>
        </div>
      </template>

      <el-upload
        ref="uploadRef"
        drag
        multiple
        accept=".pdf"
        :auto-upload="false"
        :file-list="fileList"
        :on-change="handleChange"
        :on-remove="handleRemove"
      >
        <div class="upload-hint">
          <div class="upload-icon">PDF</div>
          <div>将简历 PDF 拖到此处，或 <em>点击选择</em></div>
        </div>
      </el-upload>

      <div class="actions">
        <el-button
          type="primary"
          :loading="loading"
          :disabled="fileList.length === 0"
          @click="submit"
        >
          {{ loading ? 'AI 解析中...' : '开始 AI 解析' }}
        </el-button>
        <el-button :disabled="loading || fileList.length === 0" @click="clearFiles">清空</el-button>
      </div>

      <el-alert
        v-if="message"
        class="card-gap"
        :type="messageType"
        :title="message"
        show-icon
        :closable="false"
      />
    </el-card>

    <el-card v-if="previewList.length" class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>解析结果（待确认入库）</span>
          <div class="head-actions">
            <el-tag type="warning" effect="plain">共 {{ previewList.length }} 份待确认</el-tag>
          </div>
        </div>
      </template>

      <el-alert
        class="preview-tip"
        type="info"
        :closable="false"
        show-icon
        title="人工复核闸门：先核对 AI 解析出的字段，直接改错别字或补全内容，确认无误再点「确认入库」。入库后手机号/邮箱默认掩码展示，确需原文可在简历库点「查看完整信息」。"
      />

      <div class="preview-list">
        <div v-for="(item, idx) in previewList" :key="idx" class="preview-item">
          <div class="preview-item-head">
            <span class="preview-title">第 {{ idx + 1 }} 份</span>
            <span class="preview-score">完整度 {{ completeness(item) }}%</span>
            <el-button link type="danger" @click="previewList.splice(idx, 1)">移除</el-button>
          </div>

          <el-row :gutter="12">
            <el-col :span="8">
              <div class="field-label">姓名</div>
              <el-input v-model="item.xingming" size="small" placeholder="姓名" />
            </el-col>
            <el-col :span="8">
              <div class="field-label">联系方式</div>
              <el-input v-model="item.lianxi" size="small" placeholder="手机号" />
            </el-col>
            <el-col :span="8">
              <div class="field-label">邮箱</div>
              <el-input v-model="item.youxiang" size="small" placeholder="邮箱" />
            </el-col>
          </el-row>

          <div class="field-label">教育背景</div>
          <el-input v-model="item.beijing" type="textarea" :rows="2" size="small" />

          <div class="field-label">工作经历</div>
          <el-input v-model="item.jingli" type="textarea" :rows="3" size="small" />

          <div class="field-label">个人优势</div>
          <el-input v-model="item.youshi" type="textarea" :rows="3" size="small" />
        </div>
      </div>

      <div class="actions">
        <el-button @click="discardPreview">丢弃本次结果</el-button>
        <el-button type="primary" :loading="savingPreview" @click="confirmSave">确认入库</el-button>
      </div>

      <el-collapse v-if="rawJson" class="card-gap">
        <el-collapse-item title="查看工作流原始返回" name="raw">
          <pre class="raw-json">{{ rawJson }}</pre>
        </el-collapse-item>
      </el-collapse>
    </el-card>

    <el-row :gutter="16" class="stat-row">
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ library.length }}</div>
          <div class="mini-label">简历库份数</div>
          <div class="mini-foot">可复用于匹配 / 面试 / 推荐</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ avgCompleteness }}<small>%</small></div>
          <div class="mini-label">平均完整度</div>
          <div class="mini-foot">六个关键字段 + 经历描述长度</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ allSkillCount }}</div>
          <div class="mini-label">识别到的技能标签</div>
          <div class="mini-foot">从简历文本里自动抽取</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="card-gap" shadow="never">
      <template #header>
        <div class="card-head">
          <span>简历库</span>
          <div class="head-actions">
            <span class="soft-tip">
              {{ piiRevealed ? '当前为明文态（已记录审计）' : '共 ' + library.length + ' 份 · 敏感字段默认掩码' }}
            </span>
            <el-button link type="primary" :loading="piiLoading" @click="togglePii">
              {{ piiRevealed ? '隐藏敏感信息' : '查看完整信息' }}
            </el-button>
          </div>
        </div>
      </template>

      <TableSkeleton v-if="libraryLoading" :rows="3" :cols="5" />
      <EmptyState
        v-else-if="!library.length"
        title="简历库还是空的"
        hint="上传 PDF 简历走一次 AI 解析，确认后入库就能在匹配和面试里复用"
        action-text="回到上方上传"
        @action="scrollTop"
      />
      <el-table v-else :data="library" border stripe size="small">
        <el-table-column type="index" label="序号" width="64" align="center" />
        <el-table-column prop="xingming" label="姓名" width="76" />
        <el-table-column label="联系方式" width="120">
          <template #default="{ row }">
            <span :class="{ 'pii-plain': piiRevealed }">{{ displayField(row.lianxi) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="邮箱" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'pii-plain': piiRevealed }">{{ displayField(row.youxiang) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="beijing" label="教育背景" min-width="120" show-overflow-tooltip />
        <el-table-column prop="jingli" label="工作经历" min-width="120" show-overflow-tooltip />
        <el-table-column label="完整度" width="112" align="center">
          <template #default="{ row }">
            <el-progress
              :percentage="completeness(row)"
              :stroke-width="10"
              :color="completenessColor(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="技能标签" width="186">
          <template #default="{ row }">
            <div class="skill-tags">
              <el-tag
                v-for="(tag, i) in skillTags(row).slice(0, 3)"
                :key="i"
                size="small"
                effect="plain"
                type="primary"
              >{{ tag }}</el-tag>
              <span v-if="!skillTags(row).length" class="soft-tip">未识别</span>
              <span v-if="skillTags(row).length > 3" class="more-tag">
                +{{ skillTags(row).length - 3 }}
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="178" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-dropdown trigger="click" @command="(cmd: string) => handleExport(cmd, row)">
              <el-button link type="primary">导出</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="copy">复制纯文本</el-dropdown-item>
                  <el-dropdown-item command="pdf">导出 PDF（打印）</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button link type="danger" @click="removeResume(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="editVisible" title="在线编辑简历" width="680px">
      <el-form label-width="88px">
        <el-form-item label="姓名" required>
          <el-input v-model="editForm.xingming" maxlength="32" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="联系方式">
              <el-input v-model="editForm.lianxi" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="editForm.youxiang" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="教育背景">
          <el-input v-model="editForm.beijing" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="工作经历">
          <el-input v-model="editForm.jingli" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="个人优势">
          <el-input v-model="editForm.youshi" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type UploadFile, type UploadUserFile } from 'element-plus'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'
import { maskText } from '@/utils/pii'
import { notifyResumeChanged } from '@/utils/bus'

/** 技能词表：从简历文本里直接匹配，用于结构化展示 */
const SKILL_WORDS = [
  'Java', 'Spring Boot', 'Spring Cloud', 'MyBatis', 'MySQL', 'Redis', 'RabbitMQ', 'Kafka',
  'Vue', 'Vue3', 'React', 'TypeScript', 'JavaScript', 'HTML5', 'CSS3', 'Node.js',
  'Python', 'Django', 'Flask', 'Docker', 'Kubernetes', 'Linux', 'Git', 'Nginx',
  'uni-app', 'uniCloud', '小程序', '云开发', '鸿蒙', 'HarmonyOS', 'Android', 'iOS',
  'ECharts', 'Element Plus', 'Maven', 'JVM', '多线程', 'AI', '大模型', '工作流',
]

interface Resume {
  id?: number
  xingming?: string
  lianxi?: string
  youxiang?: string
  beijing?: string
  jingli?: string
  youshi?: string
  createTime?: string
}

const uploadRef = ref()
const fileList = ref<UploadUserFile[]>([])
const loading = ref(false)
const libraryLoading = ref(false)

/** 空态按钮：回到页面顶部的上传区 */
const scrollTop = () => window.scrollTo({ top: 0, behavior: 'smooth' })
const previewList = ref<Resume[]>([])
const savingPreview = ref(false)
const library = ref<Resume[]>([])
const message = ref('')
const messageType = ref<'success' | 'error' | 'warning' | 'info'>('info')
const rawJson = ref('')

/** 按需揭示：列表默认展示后端返回的掩码值，点击后走 reveal 接口取原文（后端留审计日志） */
const piiRevealed = ref(false)
const piiLoading = ref(false)

const displayField = (value?: string) => (piiRevealed.value ? value || '' : maskText(value))

const togglePii = async () => {
  if (piiRevealed.value) {
    piiRevealed.value = false
    await loadLibrary()
    return
  }
  piiLoading.value = true
  try {
    library.value = await Promise.all(
      library.value.map(async (row) => {
        const res: any = await http.get(`/resume/${row.id}/reveal`)
        return res?.code === 0 && res.data ? { ...row, ...res.data } : row
      }),
    )
    piiRevealed.value = true
    ElMessage.info('已显示完整信息，本次查看已记录审计日志；再次点击可恢复掩码')
  } finally {
    piiLoading.value = false
  }
}

const editVisible = ref(false)
const editSaving = ref(false)
const editingId = ref<number>()
const editForm = reactive({
  xingming: '',
  lianxi: '',
  youxiang: '',
  beijing: '',
  jingli: '',
  youshi: '',
})

/** 简历完整度：6 个关键字段 + 经历描述长度 */
const completeness = (row: Resume) => {
  const fields = [row.xingming, row.lianxi, row.youxiang, row.beijing, row.jingli, row.youshi]
  const filled = fields.filter((v) => v && String(v).trim()).length
  const textLength = [row.beijing, row.jingli, row.youshi].join('').length
  const lengthScore = Math.min(1, textLength / 300) * 20
  return Math.round((filled / fields.length) * 80 + lengthScore)
}

const completenessColor = (row: Resume) => {
  const value = completeness(row)
  if (value >= 85) return '#1a9c6b'
  if (value >= 65) return '#1668dc'
  if (value >= 45) return '#d98600'
  return '#d64545'
}

/** 从简历文本抽取技能标签 */
const skillTags = (row: Resume) => {
  const text = [row.beijing, row.jingli, row.youshi].filter(Boolean).join(' ')
  if (!text) return []
  return SKILL_WORDS.filter((word) => text.toLowerCase().includes(word.toLowerCase()))
}

const avgCompleteness = computed(() => {
  if (!library.value.length) return 0
  const total = library.value.reduce((sum, row) => sum + completeness(row), 0)
  return Math.round(total / library.value.length)
})

const allSkillCount = computed(() => {
  const set = new Set<string>()
  library.value.forEach((row) => skillTags(row).forEach((tag) => set.add(tag)))
  return set.size
})

const handleChange = (file: UploadFile, files: UploadFile[]) => {
  if (!file.name.toLowerCase().endsWith('.pdf')) {
    ElMessage.warning(`${file.name} 不是 PDF，已忽略`)
    fileList.value = files.filter((f) => (f.name || '').toLowerCase().endsWith('.pdf'))
    return
  }
  fileList.value = files
}

const handleRemove = (_file: UploadFile, files: UploadFile[]) => {
  fileList.value = files
}

const clearFiles = () => {
  uploadRef.value?.clearFiles()
  fileList.value = []
  message.value = ''
  previewList.value = []
  rawJson.value = ''
}

const discardPreview = () => {
  previewList.value = []
  rawJson.value = ''
  message.value = ''
}

const submit = async () => {
  if (!fileList.value.length) {
    ElMessage.warning('请先选择 PDF 简历')
    return
  }
  const form = new FormData()
  fileList.value.forEach((file) => {
    if (file.raw) form.append('files', file.raw)
  })
  form.append('preview', 'true')

  loading.value = true
  message.value = ''
  previewList.value = []
  rawJson.value = ''
  try {
    const res: any = await http.post('/resume/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    if (res?.code !== 0) {
      message.value = res?.msg || '解析失败'
      messageType.value = 'error'
      return
    }
    const data = res.data || {}
    previewList.value = (data.parsed || data.resumes || []).map((item: Resume) => ({ ...item }))
    // 后端已对原始返回脱敏，前端再做一次幂等兜底
    rawJson.value = maskText(data.rawData || JSON.stringify(data.raw, null, 2) || '')
    if (previewList.value.length) {
      message.value = `解析完成，共 ${previewList.value.length} 份，请核对字段后确认入库`
      messageType.value = 'success'
      uploadRef.value?.clearFiles()
      fileList.value = []
    } else {
      message.value = data.msg || '工作流执行成功，但没解析出简历内容'
      messageType.value = 'warning'
    }
  } catch {
    messageType.value = 'error'
  } finally {
    loading.value = false
  }
}

/** 确认入库：把预览里（可能已手工修正过）的字段写到简历库 */
const confirmSave = async () => {
  if (!previewList.value.length) {
    ElMessage.warning('没有待入库的简历')
    return
  }
  const invalid = previewList.value.some((item) => !item.xingming || !String(item.xingming).trim())
  if (invalid) {
    ElMessage.warning('每份简历的姓名不能为空（可填「未识别」）')
    return
  }
  savingPreview.value = true
  try {
    const res: any = await http.post('/resume/save', previewList.value)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '入库失败')
      return
    }
    const saved = res.data || []
    ElMessage.success(`已入库 ${saved.length} 份简历`)
    previewList.value = []
    rawJson.value = ''
    message.value = ''
    loadLibrary()
    // 广播给同页其他区块（W2/W3/W5/投递看板），让简历下拉立即包含新简历
    notifyResumeChanged()
  } finally {
    savingPreview.value = false
  }
}

const openEdit = async (row: Resume) => {
  editingId.value = row.id
  editForm.xingming = row.xingming || ''
  editForm.lianxi = row.lianxi || ''
  editForm.youxiang = row.youxiang || ''
  editForm.beijing = row.beijing || ''
  editForm.jingli = row.jingli || ''
  editForm.youshi = row.youshi || ''
  editVisible.value = true
  // 列表是掩码态，编辑必须取原文，否则保存会把 138****5678 写回库里（后端也有防回写保护）
  try {
    const res: any = row.id ? await http.get(`/resume/${row.id}/reveal`) : null
    if (res?.code === 0 && res.data) {
      editForm.xingming = res.data.xingming || ''
      editForm.lianxi = res.data.lianxi || ''
      editForm.youxiang = res.data.youxiang || ''
      ElMessage.info('已加载完整字段用于编辑（本次查看已记录审计日志）')
    }
  } catch {
    /* 拦截器已提示，保留掩码值，后端会阻止掩码回写 */
  }
}

const saveEdit = async () => {
  if (!editForm.xingming.trim()) {
    ElMessage.warning('姓名不能为空')
    return
  }
  editSaving.value = true
  try {
    const res: any = await http.put(`/resume/${editingId.value}`, { ...editForm })
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '保存失败')
      return
    }
    ElMessage.success('已保存')
    editVisible.value = false
    loadLibrary()
    // 改名/改内容也会影响其他区块下拉里的显示
    notifyResumeChanged()
  } finally {
    editSaving.value = false
  }
}

/** 导出：复制纯文本 / 打开打印页生成 PDF */
const toPlainText = (row: Resume) => {
  const lines = [
    `姓名：${row.xingming || ''}`,
    `联系方式：${maskText(row.lianxi)}`,
    `邮箱：${maskText(row.youxiang)}`,
    '',
    '【教育背景】',
    maskText(row.beijing),
    '',
    '【工作经历】',
    maskText(row.jingli),
    '',
    '【个人优势】',
    maskText(row.youshi),
  ]
  return lines.join('\n')
}

const handleExport = async (cmd: string, row: Resume) => {
  if (cmd === 'copy') {
    const text = toPlainText(row)
    try {
      await navigator.clipboard.writeText(text)
      ElMessage.success('已复制（敏感信息已掩码）')
    } catch {
      // 剪贴板被浏览器策略拦住时的兜底：写一个隐藏 textarea 再 execCommand
      const area = document.createElement('textarea')
      area.value = text
      area.style.position = 'fixed'
      area.style.opacity = '0'
      document.body.appendChild(area)
      area.select()
      document.execCommand('copy')
      document.body.removeChild(area)
      ElMessage.success('已复制（敏感信息已掩码）')
    }
    return
  }
  exportPdf(row)
}

/** 用新窗口 + 打印生成 PDF，不引入额外依赖 */
const exportPdf = (row: Resume) => {
  const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${escapeHtml(row.xingming || '简历')}</title>
<style>
body{font-family:"Microsoft YaHei",sans-serif;color:#1f2733;margin:36px;line-height:1.75;font-size:14px}
h1{font-size:22px;margin:0 0 6px}
.meta{color:#6b7785;font-size:13px;margin-bottom:18px}
h2{font-size:15px;margin:18px 0 6px;padding-bottom:4px;border-bottom:1px solid #e4e9f0}
p{white-space:pre-wrap;margin:0}
</style></head><body>
<h1>${escapeHtml(row.xingming || '未命名')}</h1>
<div class="meta">${escapeHtml(maskText(row.lianxi))}${row.youxiang ? ' · ' + escapeHtml(maskText(row.youxiang)) : ''}</div>
<h2>教育背景</h2><p>${escapeHtml(maskText(row.beijing))}</p>
<h2>工作经历</h2><p>${escapeHtml(maskText(row.jingli))}</p>
<h2>个人优势</h2><p>${escapeHtml(maskText(row.youshi))}</p>
</body></html>`
  const win = window.open('', '_blank', 'width=820,height=900')
  if (!win) {
    ElMessage.warning('浏览器拦截了新窗口，请允许弹窗后重试')
    return
  }
  win.document.write(html)
  win.document.close()
  win.focus()
  setTimeout(() => win.print(), 400)
}

const escapeHtml = (text: string) =>
  String(text).replace(/[&<>"']/g, (ch) =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch] as string),
  )


const loadLibrary = async () => {
  libraryLoading.value = true
  try {
    const res: any = await http.get('/resume/list')
    library.value = res?.code === 0 ? res.data || [] : []
  } finally {
    libraryLoading.value = false
  }
}

/** 删除一份简历（需二次确认） */
const removeResume = async (row: Resume) => {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.xingming || '未命名'}」这份简历？删除后简历库不再显示，历史匹配与面试记录保留。`,
      '删除简历',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    const res: any = await http.delete(`/resume/${row.id}`)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '删除失败')
      return
    }
    ElMessage.success('已删除')
    loadLibrary()
    // 让其他区块的简历下拉同步移除已删简历
    notifyResumeChanged()
  } catch {
    ElMessage.error('删除失败，请稍后重试')
  }
}

onMounted(loadLibrary)
</script>

<style scoped>
.stat-row {
  margin-top: 16px;
}

.mini-stat {
  text-align: left;
}

.mini-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--brand-dark);
  line-height: 1.15;
}

.mini-value small {
  font-size: 13px;
  margin-left: 2px;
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

.skill-tags {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.more-tag {
  font-size: 11px;
  color: var(--muted);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}

.upload-hint {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 18px 0;
  color: var(--muted);
  font-size: 13px;
}

.upload-icon {
  width: 54px;
  height: 54px;
  border-radius: 12px;
  border: 1px dashed #b9c8dd;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  color: var(--brand);
  background: #f7faff;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}

.preview-tip {
  margin-bottom: 12px;
}

.preview-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.preview-item {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 12px 14px 4px;
  background: #fbfdff;
}

.preview-item-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.preview-title {
  font-size: 13px;
  font-weight: 600;
}

.preview-score {
  font-size: 12px;
  color: var(--muted);
  flex: 1;
}

.field-label {
  font-size: 12px;
  color: var(--muted);
  margin: 8px 0 4px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* 按需揭示后的原文用淡黄底标出，提醒当前是明文态 */
.pii-plain {
  background: #fff8e6;
  border-radius: 3px;
  padding: 1px 4px;
  color: #8a5a00;
}
</style>
