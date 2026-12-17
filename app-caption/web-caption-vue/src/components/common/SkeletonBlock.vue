<script setup lang="ts">
withDefaults(defineProps<{ width?: string; height?: string }>(), { width: '100%', height: '22px' })
</script>

<template>
  <div class="skeleton" :style="{ width, height }" aria-hidden="true" />
</template>

<style scoped>
.skeleton {
  border-radius: 8px;
  background: linear-gradient(90deg, var(--app-surface-muted), var(--app-border), var(--app-surface-muted));
  animation: shimmer 1.2s infinite;
}
@keyframes shimmer { to { background-position-x: -200%; } }
</style>
