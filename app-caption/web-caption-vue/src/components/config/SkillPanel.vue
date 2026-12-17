<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useConfigStore } from '@/stores/config'
import type { SkillDefinition, SkillRevision } from '@/api/config'

const store = useConfigStore()
const editing = ref<SkillDefinition | null>(null)
const drawerVisible = ref(false)
const revisionVisible = ref(false)
const revisions = ref<SkillRevision[]>([])
const form = reactive({ role: '', template: '', note: '' })

function openEdit(item: SkillDefinition) {
  editing.value = item
  form.role = item.role
  form.template = item.template
  form.note = ''
  drawerVisible.value = true
}

async function openRevisions(item: SkillDefinition) {
  editing.value = item
  revisions.value = await store.loadRevisions(item.id)
  revisionVisible.value = true
}

async function publish() {
  if (!form.note.trim()) { ElMessage.warning('变更说明必填'); return }
  await store.publishSkill(editing.value!.id, { ...form })
  ElMessage.success('已发布新版本')
  drawerVisible.value = false
}

async function rollback(item: SkillRevision) {
  await ElMessageBox.confirm(`确认回滚到版本 ${item.version}？`, '回滚确认', { type: 'warning' })
  await store.rollbackSkill(editing.value!.id, item.version, `回滚自 v${item.version}`)
  ElMessage.success('已回滚')
  revisionVisible.value = false
}
</script>

<template>
  <div class="panel">
    <div class="head"><h3>Skill 模板</h3></div>
    <el-table :data="store.skills" size="small">
      <el-table-column prop="name" label="名称" min-width="160" />
      <el-table-column prop="code" label="编码" min-width="160" />
      <el-table-column prop="version" label="版本" width="70" />
      <el-table-column label="操作" width="160">
        <template #default="scope">
          <el-button link size="small" @click="openEdit(scope.row)">编辑</el-button>
          <el-button link size="small" @click="openRevisions(scope.row)">历史</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="drawerVisible" title="编辑 Skill" size="640px">
      <el-input v-model="form.role" disabled placeholder="角色" />
      <el-input v-model="form.template" type="textarea" :rows="12" class="template" />
      <el-input v-model="form.note" placeholder="变更说明（发布必填）" />
      <template #footer><el-button type="primary" @click="publish">发布新版本</el-button></template>
    </el-drawer>

    <el-drawer v-model="revisionVisible" title="版本历史" size="560px">
      <el-table :data="revisions" size="small">
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="note" label="说明" />
        <el-table-column label="操作" width="90">
          <template #default="scope"><el-button link size="small" @click="rollback(scope.row)">回滚</el-button></template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
.template { margin: 10px 0; }
</style>
