<template>
  <router-view v-if="$route.name === 'login'" />
  <MainLayout v-else />
</template>

<script setup lang="ts">
import MainLayout from '@/layouts/MainLayout.vue'
</script>
