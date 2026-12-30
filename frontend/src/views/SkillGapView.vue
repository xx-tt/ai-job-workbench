<template>
  <div class="pane">
    <div class="pane-bar">
      <el-button size="small" @click="load">刷新</el-button>
    </div>

    <el-row :gutter="16" class="stat-row">
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ data.total ?? 0 }}</div>
          <div class="mini-label">去重后的缺口条目</div>
          <div class="mini-foot">来自全部岗位匹配记录</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ data.pendingCount ?? 0 }}</div>
          <div class="mini-label">待补齐</div>
          <div class="mini-foot">按出现次数从高到低排</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="mini-stat">
          <div class="mini-value">{{ progress }}<small>%</small></div>
          <div class="mini-label">补齐进度</div>
          <el-progress :percentage="progress" :stroke-width="8" :show-text="false" style="margin-top: 8px" />
        </el-card>
      </el-col>
    </el-row>

    <el-card class="card-gap" shadow="never" v-loading="loading">
      <template #header>
        <div class="card-head">
          <span>缺口条目</span>
          <span class="soft-tip">勾选后自动记住，下次进入仍是已补状态</span>
        </div>
      </template>

      <TableSkeleton v-if="loading" :rows="5" :cols="3" />

      <EmptyState
        v-else-if="!items.length"
        title="还没有缺口数据"
        hint="先到「AI 岗位匹配」跑一次，gap_points 会自动汇总到这里，勾选状态会持久保存"
        action-text="去 AI 岗位匹配"
        @action="goMatch"
      />

      <div v-else class="gap-list">
        <div
          v-for="item in visibleItems"
          :key="item.name"
          class="gap-item"
          :class="{ done: item.done }"
        >
          <el-checkbox :model-value="item.done" @change="toggle(item)" />
          <div class="gap-main">
            <div class="gap-name">{{ item.name }}</div>
            <div class="gap-meta">
              <span>出现 {{ item.count }} 次</span>
              <span v-if="item.from">· 最近来自 {{ item.from }}</span>
            </div>
          </div>
          <span class="freq-badge" :class="item.count >= 3 ? 'high' : item.count === 2 ? 'mid' : 'low'">
            {{ item.count >= 3 ? '高频' : item.count === 2 ? '重复' : '偶发' }}
          </span>
        </div>

        <div v-if="items.length > COLLAPSED_SIZE" class="gap-more">
          <el-button link type="primary" size="small" @click="expanded = !expanded">
            {{ expanded ? '收起，只看高优先级的几条' : `展开剩余 ${items.length - COLLAPSED_SIZE} 项` }}
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { scrollToSection } from '@/utils/handoff'
import http from '@/http'
import EmptyState from '@/components/EmptyState.vue'
import TableSkeleton from '@/components/TableSkeleton.vue'

interface GapItem {
  name: string
  count: number
  done: boolean
  from?: string
}

const loading = ref(false)
const data = ref<any>({})
const items = computed<GapItem[]>(() => data.value.items || [])

/** 缺口动辄几十条，默认只展示前几条，其余折叠，避免把单页拉得过长 */
const COLLAPSED_SIZE = 6
const expanded = ref(false)
const visibleItems = computed(() =>
  expanded.value ? items.value : items.value.slice(0, COLLAPSED_SIZE),
)

/** 空态按钮：滚回上面的岗位匹配区块 */
const goMatch = () => scrollToSection('match')

const progress = computed(() => {
  const total = data.value.total || 0
  if (!total) return 0
  return Math.round(((data.value.doneCount || 0) * 100) / total)
})

const load = async () => {
  loading.value = true
  try {
    const res: any = await http.get('/skill/gaps')
    if (res?.code === 0) data.value = res.data || {}
  } finally {
    loading.value = false
  }
}

const toggle = async (item: GapItem) => {
  const next = !item.done
  const res: any = await http.post('/skill/toggle', { name: item.name, done: next })
  if (res?.code !== 0) {
    ElMessage.error(res?.msg || '保存失败')
    return
  }
  item.done = next
  data.value.doneCount = items.value.filter((i) => i.done).length
  data.value.pendingCount = items.value.length - data.value.doneCount
}

onMounted(load)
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

.stat-row {
  margin-bottom: 16px;
}

.mini-stat {
  text-align: left;
}

.mini-value {
  font-size: 26px;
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

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  gap: 12px;
}

.gap-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.gap-item {
  display: flex;
  align-items: center;
  gap: 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 10px 12px;
  transition: background 0.15s, border-color 0.15s;
}

.gap-item:hover {
  border-color: #b9d4f7;
  background: #f9fcff;
}

.gap-item.done {
  background: #f5faf7;
  border-color: #d7ecdf;
}

.gap-main {
  flex: 1;
  min-width: 0;
}

.gap-name {
  font-size: 13px;
  color: var(--ink);
  line-height: 1.6;
}

.gap-item.done .gap-name {
  text-decoration: line-through;
  color: var(--muted);
}

.gap-meta {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--muted);
  display: flex;
  gap: 4px;
}

.freq-badge {
  flex-shrink: 0;
  font-size: 11px;
  padding: 1px 8px;
  border-radius: 8px;
  border: 1px solid #dde7f4;
  background: #f6f9ff;
  color: #55637a;
}

.freq-badge.high {
  background: #fdf3f3;
  border-color: #f0cdcd;
  color: #b23b3b;
}

.freq-badge.mid {
  background: #fdf8ec;
  border-color: #f0dfb9;
  color: #9a6a00;
}

.gap-more {
  display: flex;
  justify-content: center;
  padding-top: 4px;
}
</style>
