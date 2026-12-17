<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useConfigStore } from '@/stores/config'
import type { ModelRoutingView } from '@/api/config'

const store = useConfigStore()
const editing = ref<ModelRoutingView | null>(null)
const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  name: '', providerLabel: '', modelName: '', baseUrl: '', apiKey: '',
  tokenLimit: 128000, chunkStrategy: '', isPrimary: false, enabled: true, description: '',
  priceInputPer1k: 0, priceOutputPer1k: 0, sortOrder: 0,
})

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', providerLabel: '', modelName: '', baseUrl: '', apiKey: '', tokenLimit: 128000, chunkStrategy: '', isPrimary: false, enabled: true, description: '', priceInputPer1k: 0, priceOutputPer1k: 0, sortOrder: 0 })
  dialogVisible.value = true
}

function openEdit(item: ModelRoutingView) {
  editing.value = item
  Object.assign(form, { ...item, apiKey: '' })
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim()) { ElMessage.warning('名称必填'); return }
  saving.value = true
  try {
    await store.saveModel({ ...form, apiKey: form.apiKey || undefined }, editing.value?.id)
    ElMessage.success('已保存')
    dialogVisible.value = false
  } finally {
    saving.value = false
  }
}

async function remove(item: ModelRoutingView) {
  await ElMessageBox.confirm(`确认删除模型「${item.name}」？`, '删除确认', { type: 'warning' })
  await store.removeModel(item.id)
}

async function ping(item: ModelRoutingView) {
  const result = await store.pingModel(item.id)
  if (result.success) ElMessage.success(`连通成功 ${result.latencyMs}ms`)
  else ElMessage.error(result.message || '连通失败')
}
</script>

<template>
  <div class="panel">
    <div class="head"><h3>模型引擎</h3><el-button type="primary" size="small" @click="openCreate">新增模型</el-button></div>
    <el-table :data="store.models" size="small">
      <el-table-column prop="name" label="名称" min-width="140" />
      <el-table-column prop="modelName" label="模型" min-width="140" />
      <el-table-column prop="baseUrl" label="Base URL" min-width="180" />
      <el-table-column label="密钥" width="90">
        <template #default="scope"><el-tag size="small" :type="scope.row.hasApiKey ? 'success' : 'info'">{{ scope.row.hasApiKey ? '已配置' : '未配置' }}</el-tag></template>
      </el-table-column>
      <el-table-column label="主引擎" width="80">
        <template #default="scope">{{ scope.row.isPrimary ? '是' : '' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="scope">
          <el-button link size="small" @click="ping(scope.row)">Ping</el-button>
          <el-button link size="small" @click="openEdit(scope.row)">编辑</el-button>
          <el-button link size="small" type="danger" @click="remove(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑模型' : '新增模型'" width="600px">
      <el-form label-position="top">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="模型名"><el-input v-model="form.modelName" /></el-form-item>
        <el-form-item label="Base URL"><el-input v-model="form.baseUrl" /></el-form-item>
        <el-form-item label="API Key">
          <el-input v-model="form.apiKey" type="password" show-password :placeholder="editing?.hasApiKey ? '留空保持不变' : '请输入密钥'" />
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
</style>
