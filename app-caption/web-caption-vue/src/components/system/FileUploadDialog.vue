<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listCategories, listPeriods } from '@/api/config'
import { useSystemStore } from '@/stores/system'
import type { BusinessPeriod, FileCategory } from '@/types/capacity'

const props = defineProps<{ visible: boolean; batchId: number | null }>()
const emit = defineEmits<{ 'update:visible': [boolean] }>()
const store = useSystemStore()
const saving = ref(false)
const uploadedCount = ref(0)
const mode = ref<'upload' | 'paste'>('upload')
const files = ref<File[]>([])
const categories = ref<FileCategory[]>([])
const periods = ref<BusinessPeriod[]>([])
const form = reactive({
  fileName: '',
  content: '',
  remark: '',
  categoryId: null as number | null,
  periodId: null as number | null,
})

watch(() => props.visible, (visible) => {
  if (visible) void loadOptions()
})

async function loadOptions(): Promise<void> {
  try {
    const [categoryRows, periodRows] = await Promise.all([listCategories(), listPeriods()])
    categories.value = categoryRows
    periods.value = periodRows
  } catch {
    categories.value = []
    periods.value = []
  }
}

function selectFiles(event: Event): void {
  files.value = Array.from((event.target as HTMLInputElement).files ?? [])
}

async function submit() {
  if (!props.batchId) return
  if (mode.value === 'paste' && !form.content.trim()) {
    ElMessage.warning('请粘贴文件正文')
    return
  }
  if (mode.value === 'upload' && files.value.length === 0) {
    ElMessage.warning('请选择至少一个文件')
    return
  }
  saving.value = true
  uploadedCount.value = 0
  try {
    if (mode.value === 'paste') {
      await store.uploadFile(props.batchId, {
        content: form.content,
        fileName: form.fileName || 'paste.txt',
        categoryId: form.categoryId,
        periodId: form.periodId,
        remark: form.remark,
      })
      uploadedCount.value = 1
    } else {
      for (const file of files.value) {
        await store.uploadFile(props.batchId, {
          file,
          categoryId: form.categoryId,
          periodId: form.periodId,
          remark: form.remark,
        })
        if (store.error) throw new Error(store.error)
        uploadedCount.value += 1
      }
    }
    if (store.error) throw new Error(store.error)
    ElMessage.success(`文件已存储到后台（${uploadedCount.value} 个）`)
    files.value = []
    emit('update:visible', false)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '文件入库失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog :model-value="visible" title="新增后台文件" width="600px" @update:model-value="emit('update:visible', $event)">
    <el-tabs v-model="mode">
      <el-tab-pane label="上传文件" name="upload">
        <label class="file-picker">
          <strong>选择一个或多个运维文件</strong>
          <span>文件将上传至后台持久化存储，由智能体通过受控工具读取分析</span>
          <input type="file" multiple @change="selectFiles" />
        </label>
        <div v-if="files.length" class="file-list">
          <span v-for="file in files" :key="`${file.name}-${file.size}`">{{ file.name }}</span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="粘贴正文" name="paste">
        <el-input v-model="form.fileName" placeholder="文件名" />
        <el-input v-model="form.content" type="textarea" :rows="6" placeholder="粘贴正文" class="paste" />
      </el-tab-pane>
    </el-tabs>
    <div class="meta-grid">
      <el-select v-model="form.categoryId" clearable placeholder="文件类目（可选）">
        <el-option v-for="item in categories" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select v-model="form.periodId" clearable placeholder="业务时期（可选）">
        <el-option v-for="item in periods" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
    </div>
    <el-input v-model="form.remark" placeholder="备注（可选）" />
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ saving && files.length > 1 ? `上传中 ${uploadedCount}/${files.length}` : '存储到后台' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.paste { margin-top: 8px; }
.file-picker { display: grid; gap: 6px; padding: 18px; border: 1px dashed var(--app-border-strong); border-radius: 8px; background: var(--app-surface-muted); cursor: pointer; }
.file-picker strong { color: var(--app-text); font-size: 13px; }
.file-picker span { color: var(--app-text-muted); font-size: 11px; }
.file-picker input { margin-top: 6px; color: var(--app-text-secondary); }
.file-list { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
.file-list span { padding: 3px 8px; border: 1px solid var(--app-border); border-radius: 5px; color: var(--app-text-secondary); font-size: 11px; }
.meta-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin: 12px 0; }
@media (max-width: 600px) { .meta-grid { grid-template-columns: 1fr; } }
</style>
