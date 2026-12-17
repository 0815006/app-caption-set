<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useConfigStore } from '@/stores/config'
import type { BusinessPeriod, FileCategory } from '@/types/capacity'

const store = useConfigStore()
const periodVisible = ref(false)
const categoryVisible = ref(false)
const editingPeriod = ref<BusinessPeriod | null>(null)
const editingCategory = ref<FileCategory | null>(null)
const periodForm = reactive({ code: '', name: '', importance: '', defaultMultiplier: 1 })
const categoryForm = reactive({ code: '', name: '', boundSkillId: null as number | null, description: '' })

function openPeriod(item?: BusinessPeriod) {
  editingPeriod.value = item ?? null
  Object.assign(periodForm, { code: item?.code ?? '', name: item?.name ?? '', importance: item?.importance ?? '', defaultMultiplier: item?.defaultMultiplier ?? 1 })
  periodVisible.value = true
}

function openCategory(item?: FileCategory) {
  editingCategory.value = item ?? null
  Object.assign(categoryForm, { code: item?.code ?? '', name: item?.name ?? '', boundSkillId: item?.boundSkillId ?? null, description: item?.description ?? '' })
  categoryVisible.value = true
}

async function savePeriod() {
  if (!periodForm.code.trim() || !periodForm.name.trim()) { ElMessage.warning('编码与名称必填'); return }
  await store.savePeriod({ ...periodForm }, editingPeriod.value?.id)
  ElMessage.success('已保存时期')
  periodVisible.value = false
}

async function saveCategory() {
  if (!categoryForm.code.trim() || !categoryForm.name.trim()) { ElMessage.warning('编码与名称必填'); return }
  await store.saveCategory({ ...categoryForm }, editingCategory.value?.id)
  ElMessage.success('已保存类目')
  categoryVisible.value = false
}

async function removePeriod(item: BusinessPeriod) {
  await ElMessageBox.confirm(`确认删除时期「${item.name}」？`, '删除确认', { type: 'warning' })
  await store.removePeriod(item.id)
}

async function removeCategory(item: FileCategory) {
  await ElMessageBox.confirm(`确认删除类目「${item.name}」？`, '删除确认', { type: 'warning' })
  await store.removeCategory(item.id)
}
</script>

<template>
  <div class="grid">
    <section class="app-card">
      <div class="head"><h3>业务时期</h3><el-button size="small" @click="openPeriod()">新增时期</el-button></div>
      <el-table :data="store.periods" size="small">
        <el-table-column prop="name" label="名称" />
        <el-table-column prop="code" label="编码" />
        <el-table-column prop="importance" label="重要度" width="90" />
        <el-table-column prop="defaultMultiplier" label="默认倍率" width="90" />
        <el-table-column label="操作" width="110">
          <template #default="scope">
            <el-button link size="small" @click="openPeriod(scope.row)">编辑</el-button>
            <el-button link size="small" type="danger" @click="removePeriod(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <section class="app-card">
      <div class="head"><h3>文件类目</h3><el-button size="small" @click="openCategory()">新增类目</el-button></div>
      <el-table :data="store.categories" size="small">
        <el-table-column prop="name" label="名称" />
        <el-table-column prop="code" label="编码" />
        <el-table-column label="绑定 Skill" min-width="120">
          <template #default="scope">{{ store.skills.find((skill) => skill.id === scope.row.boundSkillId)?.name || '未绑定' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="scope">
            <el-button link size="small" @click="openCategory(scope.row)">编辑</el-button>
            <el-button link size="small" type="danger" @click="removeCategory(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="periodVisible" :title="editingPeriod ? '编辑时期' : '新增时期'" width="480px">
      <el-form label-position="top">
        <el-form-item label="编码"><el-input v-model="periodForm.code" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="periodForm.name" /></el-form-item>
        <el-form-item label="重要度"><el-input v-model="periodForm.importance" /></el-form-item>
        <el-form-item label="默认倍率"><el-input-number v-model="periodForm.defaultMultiplier" :min="0.1" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="periodVisible = false">取消</el-button><el-button type="primary" @click="savePeriod">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="categoryVisible" :title="editingCategory ? '编辑类目' : '新增类目'" width="480px">
      <el-form label-position="top">
        <el-form-item label="编码"><el-input v-model="categoryForm.code" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="categoryForm.name" /></el-form-item>
        <el-form-item label="绑定 Skill">
          <el-select v-model="categoryForm.boundSkillId" clearable>
            <el-option v-for="skill in store.skills" :key="skill.id" :label="skill.name" :value="skill.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="categoryForm.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="categoryVisible = false">取消</el-button><el-button type="primary" @click="saveCategory">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.grid { display: grid; gap: 16px; }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
section { padding: 14px; }
</style>
