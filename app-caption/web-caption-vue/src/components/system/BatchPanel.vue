<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listPeriods } from '@/api/config'
import { useSystemStore } from '@/stores/system'
import type { BusinessPeriod } from '@/types/capacity'

const emit = defineEmits<{ 'batch-selected': [number]; 'file-requested': [number] }>()
const store = useSystemStore()
const creating = ref(false)
const periods = ref<BusinessPeriod[]>([])
const form = reactive({
  title: '',
  periodId: null as number | null,
  operatorName: '',
  captureWindow: '',
  remark: '',
})

onMounted(async () => {
  try { periods.value = await listPeriods() } catch { periods.value = [] }
})

async function createBatch() {
  if (!store.current || !form.title.trim()) {
    ElMessage.warning('请填写批次标题')
    return
  }
  creating.value = true
  try {
    await store.createBatch({ systemId: store.current.system.id, ...form })
    if (store.error) throw new Error(store.error)
    ElMessage.success('批次已创建')
    form.title = ''
    form.periodId = null
    form.operatorName = ''
    form.captureWindow = ''
    form.remark = ''
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '批次创建失败')
  } finally {
    creating.value = false
  }
}

function periodName(id: number | null): string {
  return periods.value.find((item) => item.id === id)?.name ?? '未指定时期'
}
</script>

<template>
  <div class="batch-panel">
    <div class="head">
      <h3>投喂批次</h3>
      <el-button type="primary" size="small" :loading="creating" @click="createBatch">新建批次</el-button>
    </div>
    <div class="batch-form">
      <el-input v-model="form.title" placeholder="批次标题，如生产峰值联合巡检" />
      <el-select v-model="form.periodId" clearable placeholder="业务时期">
        <el-option v-for="item in periods" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-input v-model="form.captureWindow" placeholder="采集窗口" />
      <el-input v-model="form.operatorName" placeholder="采集人" />
    </div>
    <el-empty v-if="store.batches.length === 0" description="暂无批次" :image-size="64" />
    <el-collapse v-else>
      <el-collapse-item v-for="batch in store.batches" :key="batch.id" :name="batch.id">
        <template #title>
          <span class="batch-title">{{ batch.title }}</span>
          <el-tag size="small" effect="plain">{{ periodName(batch.periodId) }}</el-tag>
        </template>
        <div class="batch-meta">
          <span>采集窗口：{{ batch.captureWindow || '未填写' }}</span>
          <span>采集人：{{ batch.operatorName || '未填写' }}</span>
        </div>
        <div class="batch-actions">
          <el-button size="small" @click="emit('batch-selected', batch.id)">查看文件</el-button>
          <el-button size="small" type="primary" @click="emit('file-requested', batch.id)">新增文件</el-button>
        </div>
      </el-collapse-item>
    </el-collapse>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
.batch-panel { margin-top: 16px; }
.batch-form { display: grid; grid-template-columns: 1.5fr 1fr 1fr 1fr; gap: 8px; margin-bottom: 12px; }
.batch-title { margin-right: 8px; }
.batch-meta { display: flex; flex-wrap: wrap; gap: 16px; color: var(--app-text-muted); font-size: 12px; }
.batch-actions { display: flex; gap: 8px; margin-top: 10px; }
@media (max-width: 900px) { .batch-form { grid-template-columns: 1fr 1fr; } }
@media (max-width: 600px) { .batch-form { grid-template-columns: 1fr; } }
</style>
