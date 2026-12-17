<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useSystemStore } from '@/stores/system'

const props = defineProps<{ visible: boolean; batchId: number | null }>()
const emit = defineEmits<{ 'update:visible': [boolean] }>()
const store = useSystemStore()
const saving = ref(false)
const mode = ref<'upload' | 'paste'>('upload')
const file = ref<File | null>(null)
const form = reactive({ fileName: '', content: '', remark: '' })

async function submit() {
  if (!props.batchId) return
  saving.value = true
  try {
    if (mode.value === 'paste') {
      await store.uploadFile(props.batchId, { content: form.content, fileName: form.fileName, remark: form.remark })
    } else if (file.value) {
      await store.uploadFile(props.batchId, { file: file.value, remark: form.remark })
    } else {
      ElMessage.warning('请选择文件或粘贴正文')
      return
    }
    ElMessage.success('文件已入库')
    emit('update:visible', false)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog :model-value="visible" title="新增文件" width="520px" @update:model-value="emit('update:visible', $event)">
    <el-tabs v-model="mode">
      <el-tab-pane label="上传文件" name="upload">
        <input type="file" @change="(event) => (file = (event.target as HTMLInputElement).files?.[0] ?? null)" />
      </el-tab-pane>
      <el-tab-pane label="粘贴正文" name="paste">
        <el-input v-model="form.fileName" placeholder="文件名" />
        <el-input v-model="form.content" type="textarea" :rows="6" placeholder="粘贴正文" class="paste" />
      </el-tab-pane>
    </el-tabs>
    <el-input v-model="form.remark" placeholder="备注（可选）" />
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.paste { margin-top: 8px; }
</style>
