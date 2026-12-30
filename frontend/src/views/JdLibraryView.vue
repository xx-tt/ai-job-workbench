<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>JD 库</h2>
        <p>把常用岗位 JD 存成模板，匹配和面试直接复用，不用反复粘贴。</p>
      </div>
      <el-button type="primary" @click="openEditor()">新建 JD</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :span="10">
        <el-card shadow="never" class="list-card">
          <template #header>
            <div class="card-head">
              <span>模板列表</span>
              <el-input
                v-model="keyword"
                size="small"
                placeholder="搜索岗位 / 公司 / 正文"
                clearable
                style="width: 180px"
                @input="loadList"
              />
            </div>
          </template>

          <TableSkeleton v-if="loading" :rows="5" :cols="3" />
          <EmptyState
            v-else-if="!list.length"
            title="还没有 JD 模板"
            hint="把常投岗位的 JD 存进来，匹配和模拟面试都能一键复用"
            action-text="新建第一条 JD"
            @action="createNew"
          />
          <div v-else class="jd-list">
            <div
              v-for="item in list"
              :key="item.id"
              class="jd-item"
              :class="{ active: item.id === currentId }"
              @click="select(item)"
            >
              <div class="jd-title">
                {{ item.title }}
                <el-tag v-if="item.company" size="small" effect="plain">{{ item.company }}</el-tag>
              </div>
              <div class="jd-meta">
                <span>{{ (item.content || '').slice(0, 60) }}…</span>
              </div>
              <div class="jd-tags" v-if="item.tags">
                <el-tag v-for="tag in splitTags(item.tags)" :key="tag" size="small" type="info" effect="plain">
                  {{ tag }}
                </el-tag>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>{{ current ? 'JD 详情 / 编辑' : '新建 JD 模板' }}</span>
              <div class="head-actions">
                <el-button v-if="current" size="small" @click="copyToClipboard">复制正文</el-button>
                <el-button v-if="current" size="small" @click="useInMatch">去岗位匹配</el-button>
                <el-button v-if="current" size="small" @click="useInInterview">去模拟面试</el-button>
                <el-button v-if="current" size="small" type="danger" plain @click="remove">删除</el-button>
              </div>
            </div>
          </template>

          <el-form label-width="80px">
            <el-form-item label="岗位名称" required>
              <el-input v-model="form.title" placeholder="如：Java 后端开发工程师" maxlength="128" show-word-limit />
            </el-form-item>
            <el-form-item label="公司">
              <el-input v-model="form.company" placeholder="可空" maxlength="128" />
            </el-form-item>
            <el-form-item label="标签">
              <el-input v-model="form.tags" placeholder="逗号分隔，如：Java,Spring Boot,MySQL" />
            </el-form-item>
            <el-form-item label="JD 正文" required>
              <el-input
                v-model="form.content"
                type="textarea"
                :rows="16"
                placeholder="把岗位职责、任职要求整段粘贴进来"
              />
            </el-form-item>
          </el-form>

          <div class="actions">
            <el-button type="primary" :loading="saving" @click="save">
              {{ current ? '保存修改' : '保存到 JD 库' }}
            </el-button>
            <el-button v-if="current" @click="openEditor()">新建一份</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'

interface JdTemplate {
  id?: number
  title?: string
  company?: string
  tags?: string
  content?: string
  updateTime?: string
}

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const list = ref<JdTemplate[]>([])
const current = ref<JdTemplate | null>(null)
const currentId = ref<number>()

const form = reactive({ title: '', company: '', tags: '', content: '' })

const splitTags = (tags?: string) =>
  (tags || '')
    .split(/[,，]/)
    .map((t) => t.trim())
    .filter(Boolean)

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await http.get('/jd/list', { params: { keyword: keyword.value || undefined } })
    list.value = res?.code === 0 ? res.data || [] : []
  } finally {
    loading.value = false
  }
}

const fill = (item?: JdTemplate | null) => {
  form.title = item?.title || ''
  form.company = item?.company || ''
  form.tags = item?.tags || ''
  form.content = item?.content || ''
}

const select = (item: JdTemplate) => {
  current.value = item
  currentId.value = item.id
  fill(item)
}

/** 传 null 表示新建 */
const openEditor = (item?: JdTemplate) => {
  current.value = item || null
  currentId.value = item?.id
  fill(item || null)
}

/** 空态按钮：直接进入新建编辑器 */
const createNew = () => {
  openEditor()
}

const save = async () => {
  if (!form.title.trim()) {
    ElMessage.warning('请填写岗位名称')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请粘贴 JD 正文')
    return
  }
  saving.value = true
  try {
    const payload = { ...form }
    const res: any = currentId.value
      ? await http.put(`/jd/${currentId.value}`, payload)
      : await http.post('/jd/save', payload)
    if (res?.code !== 0) {
      ElMessage.error(res?.msg || '保存失败')
      return
    }
    ElMessage.success(currentId.value ? '已保存修改' : '已存入 JD 库')
    await loadList()
    if (res.data?.id) select(res.data)
  } finally {
    saving.value = false
  }
}

const remove = async () => {
  if (!currentId.value) return
  try {
    await ElMessageBox.confirm(`确认删除「${form.title}」这份 JD 模板？`, '删除 JD', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  const res: any = await http.delete(`/jd/${currentId.value}`)
  if (res?.code !== 0) {
    ElMessage.error(res?.msg || '删除失败')
    return
  }
  ElMessage.success('已删除')
  current.value = null
  currentId.value = undefined
  fill(null)
  loadList()
}

const copyToClipboard = async () => {
  try {
    await navigator.clipboard.writeText(form.content || '')
    ElMessage.success('JD 正文已复制')
  } catch {
    ElMessage.warning('浏览器拒绝了剪贴板访问，请手动选中复制')
  }
}

/** 带去匹配页：把 JD 放进 query，匹配页自动填充 */
const useInMatch = () => {
  router.push({ path: '/ai-match', query: { jd: form.content, title: form.title } })
}

/** 带去面试页：同样走 query 预填 */
const useInInterview = () => {
  router.push({ path: '/ai-interview', query: { jd: form.content } })
}

onMounted(loadList)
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

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}

.head-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.jd-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 640px;
  overflow: auto;
}

.jd-item {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 10px 12px;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}

.jd-item:hover {
  border-color: #b9d4f7;
  background: #f7fbff;
}

.jd-item.active {
  border-color: #1668dc;
  background: #eff6ff;
}

.jd-title {
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 6px;
}

.jd-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.6;
}

.jd-tags {
  margin-top: 6px;
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 4px;
}
</style>
