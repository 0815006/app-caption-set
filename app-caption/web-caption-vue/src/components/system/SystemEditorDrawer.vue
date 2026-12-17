<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { ManagedSystem } from '@/types/capacity'
import { useSystemStore } from '@/stores/system'

const props = defineProps<{ visible: boolean; editing?: ManagedSystem | null }>()
const emit = defineEmits<{ 'update:visible': [boolean]; saved: [] }>()
const store = useSystemStore()
const saving = ref(false)

const form = reactive({
  name: '',
  code: '',
  businessLine: '',
  tier: 'P2',
  owner: '',
  architecture: '',
})

watch(() => props.visible, (value) => {
  if (!value) return
  Object.assign(form, {
    name: props.editing?.name ?? '',
    code: props.editing?.code ?? '',
    businessLine: props.editing?.businessLine ?? '',
    tier: props.editing?.tier ?? 'P2',
    owner: props.editing?.owner ?? '',
    architecture: props.editing?.architecture ?? '',
  })
})

async function save() {
  if (!form.name.trim() || !form.code.trim()) {
    ElMessage.warning('名称与编码必填')
    return
  }
  saving.value = true
  try {
    await store.saveSystem({ ...form }, props.editing?.id)
    ElMessage.success('保存成功')
    emit('update:visible', false)
    emit('saved')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-drawer :model-value="visible" title="系统接入" size="480px" @update:model-value="emit('update:visible', $event)">
    <el-form label-position="top">
      <el-form-item label="系统名称" required><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="系统编码" required><el-input v-model="form.code" /></el-form-item>
      <el-form-item label="业务线"><el-input v-model="form.businessLine" /></el-form-item>
      <el-form-item label="重要等级"><el-input v-model="form.tier" /></el-form-item>
      <el-form-item label="负责人"><el-input v-model="form.owner" /></el-form-item>
      <el-collapse>
        <el-collapse-item title="高级设置">
          <el-form-item label="架构描述"><el-input v-model="form.architecture" type="textarea" /></el-form-item>
        </el-collapse-item>
      </el-collapse>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-drawer>
</template>
