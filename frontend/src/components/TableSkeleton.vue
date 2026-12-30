<template>
  <div class="table-skeleton" :style="{ '--rows': rows }">
    <div class="sk-head">
      <span v-for="i in cols" :key="'h' + i" class="sk-cell sk-cell-head" />
    </div>
    <div v-for="r in rows" :key="'r' + r" class="sk-row">
      <span v-for="i in cols" :key="'c' + r + '-' + i" class="sk-cell" :class="{ wide: i === cols }" />
    </div>
  </div>
</template>

<script setup lang="ts">
withDefaults(defineProps<{ rows?: number; cols?: number }>(), { rows: 4, cols: 4 })
</script>

<style scoped>
.table-skeleton {
  border: 1px solid var(--line);
  border-radius: 10px;
  overflow: hidden;
  background: #fff;
}

.sk-head,
.sk-row {
  display: grid;
  grid-template-columns: 0.7fr 1.4fr 1fr 2fr 0.8fr;
  gap: 0;
}

.sk-head {
  background: #f7faff;
  border-bottom: 1px solid var(--line);
}

.sk-row {
  border-bottom: 1px solid #f2f6fd;
}

.sk-row:last-child {
  border-bottom: none;
}

.sk-cell {
  height: 18px;
  margin: 12px 10px;
  border-radius: 6px;
  background: linear-gradient(90deg, #eef3fa 25%, #f7fafd 37%, #eef3fa 63%);
  background-size: 400% 100%;
  animation: sk-shine 1.4s ease infinite;
}

.sk-cell-head {
  height: 14px;
  background: linear-gradient(90deg, #e3ecf9 25%, #eff5fc 37%, #e3ecf9 63%);
  background-size: 400% 100%;
  animation: sk-shine 1.4s ease infinite;
}

@keyframes sk-shine {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}
</style>
