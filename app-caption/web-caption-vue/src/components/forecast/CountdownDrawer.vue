<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createCountdown, deleteCountdown, listCountdowns, updateCountdown } from '@/api/forecast'
import { formatTime } from '@/utils/format'
import type { ManagedSystem, SpecialEventCountdown } from '@/types/capacity'

const props = defineProps<{ visible: boolean; systems: ManagedSystem[] }>()
const emit = defineEmits<{ 'update:visible': [boolean]; changed: [] }>()
const items = ref<SpecialEventCountdown[]>([])
const editing = ref<SpecialEventCountdown | null>(null)
const dialogVisible = ref(false)
const form = reactive({ systemId: null as number | null, eventName: '', targetDate: null as number | null, targetMultiplier: 1.5 })

async function load() {
  try { items.value = await listCountdowns() } catch (ex) { ElMessage.error(ex instanceof Error ? ex.message : '加载失败') }
}

watch(() => props.visible, (value) => { if (value) void load() }, { immediate: true })

function openCreate() {
  editing.value = null
  Object.assign(form, { systemId: props.systems[0]?.id ?? null, eventName: '', targetDate: null, targetMultiplier: 1.5 })
  dialogVisible.value = true
}

function openEdit(item: SpecialEventCountdown) {
  editing.value = item
  Object.assign(form, { systemId: item.systemId, eventName: item.eventName, targetDate: item.targetDate, targetMultiplier: item.targetMultiplier })
  dialogVisible.value = true
}

async function save() {
  if (!form.systemId || !form.eventName.trim() || !form.targetDate) { ElMessage.warning('系统、事项与目标日期必填'); return }
  const payload = { systemId: form.systemId!, eventName: form.eventName, targetDate: form.targetDate!, targetMultiplier: form.targetMultiplier }
  if (editing.value) await updateCountdown(editing.value.id, payload)
  else await createCountdown(payload)
  ElMessage.success('已保存')
  dialogVisible.value = false
  await load()
  emit('changed')
}

async function remove(item: SpecialEventCountdown) {
  await ElMessageBox.confirm(`确认删除事项「${item.eventName}」？`, '删除确认', { type: 'warning' })
  await deleteCountdown(item.id)
  await load()
  emit('changed')
}

function daysLeft(item: SpecialEventCountdown): number {
  return Math.ceil((item.targetDate - Date.now()) / 86_400_000)
}
</script>

<template>
  <el-drawer :model-value="visible" title="倒计时事项" size="560px" @update:model-value="emit('update:visible', $event)">
    <div class="head"><el-button type="primary" size="small" @click="openCreate">新建事项</el-button></div>
    <el-table :data="items" size="small">
      <el-table-column prop="eventName" label="事项" min-width="140" />
      <el-table-column label="剩余天数" width="100">
        <template #default="scope">{{ daysLeft(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="目标日期" width="160">
        <template #default="scope">{{ formatTime(scope.row.targetDate) }}</template>
      </el-table-column>
      <el-table-column prop="targetMultiplier" label="倍率" width="70" />
      <el-table-column label="操作" width="110">
        <template #default="scope">
          <el-button link size="small" @click="openEdit(scope.row)">编辑</el-button>
          <el-button link size="small" type="danger" @click="remove(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-drawer>

  <el-dialog v-model="dialogVisible" :title="editing ? '编辑事项' : '新建事项'" width="480px" append-to-body>
    <el-form label-position="top">
      <el-form-item label="系统"><el-select v-model="form.systemId"><el-option v-for="item in systems" :key="item.id" :label="item.name" :value="item.id" /></el-select></el-form-item>
      <el-form-item label="事项名称"><el-input v-model="form.eventName" /></el-form-item>
      <el-form-item label="目标日期"><el-date-picker v-model="form.targetDate" type="date" value-format="x" /></el-form-item>
      <el-form-item label="目标倍率"><el-input-number v-model="form.targetMultiplier" :min="0.1" :step="0.1" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
  </el-dialog>
</template>

<style scoped>
.head { display: flex; justify-content: flex-end; margin-bottom: 10px; }
</style>
