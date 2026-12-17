<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createAlertRule, deleteAlertRule, listAlertRules, updateAlertRule } from '@/api/forecast'
import type { AlertRule } from '@/types/capacity'

const props = defineProps<{ visible: boolean }>()
const emit = defineEmits<{ changed: [] }>()
const rules = ref<AlertRule[]>([])
const dialogVisible = ref(false)
const editing = ref<AlertRule | null>(null)
const form = reactive({ name: '', dayThreshold: 7, saturationThreshold: 85, requireMissingPlaybook: true, enabled: true, sortOrder: 0 })

async function load() {
  try { rules.value = await listAlertRules() } catch (ex) { ElMessage.error(ex instanceof Error ? ex.message : '加载失败') }
}

watch(() => props.visible, (value) => { if (value) void load() }, { immediate: true })

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', dayThreshold: 7, saturationThreshold: 85, requireMissingPlaybook: true, enabled: true, sortOrder: 0 })
  dialogVisible.value = true
}

function openEdit(item: AlertRule) {
  editing.value = item
  Object.assign(form, item)
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim()) { ElMessage.warning('规则名称必填'); return }
  if (editing.value) await updateAlertRule(editing.value.id, { ...form })
  else await createAlertRule({ ...form })
  ElMessage.success('已保存')
  dialogVisible.value = false
  await load()
  emit('changed')
}

async function remove(item: AlertRule) {
  await ElMessageBox.confirm(`确认删除规则「${item.name}」？`, '删除确认', { type: 'warning' })
  await deleteAlertRule(item.id)
  await load()
  emit('changed')
}
</script>

<template>
  <section class="app-card">
    <div class="head"><h3>预警规则</h3><el-button type="primary" size="small" @click="openCreate">新建规则</el-button></div>
    <el-table :data="rules" size="small">
      <el-table-column prop="name" label="规则" min-width="140" />
      <el-table-column prop="dayThreshold" label="天数阈值" width="100" />
      <el-table-column prop="saturationThreshold" label="饱和度阈值" width="110" />
      <el-table-column label="需缺预案" width="90"><template #default="scope">{{ scope.row.requireMissingPlaybook ? '是' : '否' }}</template></el-table-column>
      <el-table-column label="启用" width="70"><template #default="scope">{{ scope.row.enabled ? '是' : '否' }}</template></el-table-column>
      <el-table-column label="操作" width="110">
        <template #default="scope">
          <el-button link size="small" @click="openEdit(scope.row)">编辑</el-button>
          <el-button link size="small" type="danger" @click="remove(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑规则' : '新建规则'" width="480px">
      <el-form label-position="top">
        <el-form-item label="规则名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="天数阈值"><el-input-number v-model="form.dayThreshold" :min="0" /></el-form-item>
        <el-form-item label="饱和度阈值"><el-input-number v-model="form.saturationThreshold" :min="0" :max="100" /></el-form-item>
        <el-form-item label="必须缺少预案"><el-switch v-model="form.requireMissingPlaybook" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </section>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
section { padding: 14px; }
</style>
