<script setup lang="ts">
defineProps<{ title: string; description?: string; retryable?: boolean }>()
const emit = defineEmits<{ retry: [] }>()
</script>

<template>
  <div class="empty">
    <strong>{{ title }}</strong>
    <p v-if="description">{{ description }}</p>
    <el-button v-if="retryable" size="small" @click="emit('retry')">重试</el-button>
  </div>
</template>

<style scoped>
.empty { padding: 32px 0; text-align: center; color: var(--app-text-muted); }
strong { color: var(--app-text); }
p { margin: 6px 0 16px; font-size: 13px; }
</style>
