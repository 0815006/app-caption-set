<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { closeTodo } from '@/api/forecast'
import type { AlertTodo } from '@/types/capacity'

defineProps<{ todos: AlertTodo[] }>()
const emit = defineEmits<{ closed: [] }>()

async function close(item: AlertTodo) {
  await closeTodo(item.id)
  ElMessage.success('已处置')
  emit('closed')
}
</script>

<template>
  <section class="app-card panel">
    <h3>风险待办</h3>
    <ul>
      <li v-for="item in todos" :key="item.id">
        <div>
          <strong>{{ item.ruleName }}</strong>
          <span>{{ item.reason }}</span>
        </div>
        <el-button link size="small" type="primary" @click="close(item)">处置</el-button>
      </li>
    </ul>
    <p v-if="todos.length === 0">暂无待办</p>
  </section>
</template>

<style scoped>
.panel { padding: 14px; }
h3 { margin: 0 0 10px; font-size: 14px; }
ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
li { display: flex; justify-content: space-between; gap: 8px; align-items: flex-start; border-bottom: 1px solid var(--app-border); padding-bottom: 8px; }
li div { display: grid; gap: 4px; }
li span { color: var(--app-text-muted); font-size: 12px; }
p { color: var(--app-text-muted); font-size: 13px; }
</style>
