<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useConfigStore } from '@/stores/config'
import type { MetricDefinition } from '@/types/capacity'

const store = useConfigStore()
const editing = ref<MetricDefinition | null>(null)
const dialogVisible = ref(false)
const form = reactive({ code: '', name: '', dimension: '', unit: '', warnThreshold: '', critThreshold: '', weight: 1, promptHint: '' })

function openCreate() {
  editing.value = null
  Object.assign(form, { code: '', name: '', dimension: '', unit: '', warnThreshold: '', critThreshold: '', weight: 1, promptHint: '' })
  dialogVisible.value = true
}

function openEdit(item: MetricDefinition) {
  editing.value = item
  Object.assign(form, item)
  dialogVisible.value = true
}

async function save() {
  if (!form.code.trim() || !form.name.trim()) {
    ElMessage.warning('编码与名称必填')
    return
  }
  await store.saveMetric({ ...form }, editing.value?.id)
  ElMessage.success('已保存')
  dialogVisible.value = false
}

async function remove(item: MetricDefinition) {
  if (item.isMandatory) {
    ElMessage.warning('必选指标不可删除')
    return
  }
  await ElMessageBox.confirm(`确认删除指标「${item.name}」？`, '删除确认', { type: 'warning' })
  await store.removeMetric(item.id)
  ElMessage.success('已删除')
}
</script>

<template>
  <div class="panel">
    <div class="head">
      <h3>指标字典</h3>
      <el-button type="primary" size="small" @click="openCreate">新增指标</el-button>
    </div>
    <el-table :data="store.metrics" size="small">
      <el-table-column prop="name" label="名称" min-width="130" />
      <el-table-column prop="code" label="编码" min-width="130" />
      <el-table-column prop="unit" label="单位" width="70" />
      <el-table-column prop="warnThreshold" label="预警阈值" width="100" />
      <el-table-column prop="critThreshold" label="风险阈值" width="100" />
      <el-table-column label="必选" width="70">
        <template #default="scope"><el-tag size="small" :type="scope.row.isMandatory ? 'info' : 'default'">{{ scope.row.isMandatory ? '必选' : '自定义' }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="130">
        <template #default="scope">
          <el-button link size="small" @click="openEdit(scope.row)">编辑阈值</el-button>
          <el-button link size="small" type="danger" :disabled="scope.row.isMandatory" @click="remove(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑指标' : '新增指标'" width="520px">
      <el-form label-position="top">
        <el-form-item label="编码"><el-input v-model="form.code" :disabled="!!editing" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="单位"><el-input v-model="form.unit" /></el-form-item>
        <el-form-item label="预警阈值"><el-input v-model="form.warnThreshold" /></el-form-item>
        <el-form-item label="风险阈值"><el-input v-model="form.critThreshold" /></el-form-item>
        <el-form-item label="提示语"><el-input v-model="form.promptHint" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
</style>
