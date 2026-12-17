<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useSystemStore } from '@/stores/system'

const emit = defineEmits<{ 'file-selected': [number] }>()
const store = useSystemStore()
const creating = ref(false)
const form = reactive({ title: '', operatorName: '', captureWindow: '', remark: '' })

async function createBatch() {
  if (!store.current || !form.title.trim()) {
    ElMessage.warning('请填写批次标题')
    return
  }
  creating.value = true
  try {
    await store.createBatch({ systemId: store.current.system.id, ...form })
    ElMessage.success('批次已创建')
    form.title = ''
    form.operatorName = ''
    form.captureWindow = ''
    form.remark = ''
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="batch-panel">
    <div class="head">
      <h3>投喂批次</h3>
      <el-button type="primary" size="small" :loading="creating" @click="createBatch">新建批次</el-button>
    </div>
    <el-empty v-if="store.batches.length === 0" description="暂无批次" :image-size="64" />
    <el-collapse v-else>
      <el-collapse-item v-for="batch in store.batches" :key="batch.id" :name="batch.id">
        <template #title>{{ batch.title }}</template>
        <el-button size="small" @click="emit('file-selected', batch.id); store.loadFiles(batch.id)">查看文件</el-button>
      </el-collapse-item>
    </el-collapse>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
h3 { margin: 0; font-size: 14px; }
.batch-panel { margin-top: 16px; }
</style>
