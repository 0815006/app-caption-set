<script setup lang="ts">
const props = defineProps({
  title: { type: String, required: true },
  evidence: { type: String, default: '' },
  threshold: { type: String, default: '' },
})
const visible = defineModel<boolean>({ default: false })
</script>

<template>
  <el-drawer v-model="visible" :title="props.title" size="420px">
    <p class="evidence">{{ props.evidence || '暂无证据说明' }}</p>
    <p v-if="props.threshold">阈值：{{ props.threshold }}</p>
  </el-drawer>
</template>

<style scoped>
p { margin: 0 0 12px; font-size: 13px; line-height: 1.7; }
.threshold { color: var(--app-text-muted); }
</style>
