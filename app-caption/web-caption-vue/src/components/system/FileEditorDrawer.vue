<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useSystemStore } from '@/stores/system'
import { getFileContent, listFileVersions } from '@/api/ops'

const props = defineProps<{ visible: boolean; fileId: number | null }>()
const emit = defineEmits<{ 'update:visible': [boolean]; saved: [] }>()
const store = useSystemStore()
const content = ref('')
const remark = ref('')
const versions = ref<unknown[]>([])
const saving = ref(false)

watch(() => props.visible, async (value) => {
  if (!value || !props.fileId) return
  content.value = await getFileContent(props.fileId)
  versions.value = await listFileVersions(props.fileId)
  remark.value = ''
})

async function save() {
  if (!props.fileId) return
  saving.value = true
  try {
    await store.updateFile(props.fileId, { content: content.value, remark: remark.value || '内容编辑' })
    ElMessage.success('已保存新版本')
    emit('update:visible', false)
    emit('saved')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-drawer :model-value="visible" title="文件编辑" size="560px" @update:model-value="emit('update:visible', $event)">
    <el-input v-model="content" type="textarea" :rows="14" />
    <el-input v-model="remark" placeholder="变更说明（可选）" class="remark" />
    <el-collapse v-if="versions.length" class="versions">
      <el-collapse-item :title="`历史版本（${versions.length}）`">
        <pre>{{ versions }}</pre>
      </el-collapse-item>
    </el-collapse>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存新版本</el-button>
    </template>
  </el-drawer>
</template>

<style scoped>
.remark { margin-top: 8px; }
.versions { margin-top: 12px; }
</style>
