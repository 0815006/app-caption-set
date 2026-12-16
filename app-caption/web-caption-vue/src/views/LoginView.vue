<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const form = reactive({ username: '', password: '' })
const errorText = ref('')

async function handleLogin(): Promise<void> {
  errorText.value = ''
  if (!form.username || !form.password) {
    errorText.value = '请输入用户名与密码'
    return
  }
  try {
    await authStore.login(form.username, form.password)
    ElMessage.success('登录成功')
    await router.push({ name: 'workspace' })
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '登录失败'
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-title">
      <h1 id="login-title" class="login-title">AI 容量指挥官</h1>
      <p class="login-subtitle">登录以进入会话工作台</p>
      <el-form label-position="top" @submit.prevent="handleLogin">
        <el-form-item label="用户名" required>
          <el-input
            v-model="form.username"
            autocomplete="username"
            placeholder="请输入用户名"
            @keyup.enter="handleLogin"
          />
        </el-form-item>
        <el-form-item label="密码" required>
          <el-input
            v-model="form.password"
            type="password"
            autocomplete="current-password"
            show-password
            placeholder="请输入密码"
            @keyup.enter="handleLogin"
          />
        </el-form-item>
        <p v-if="errorText" class="login-error" role="alert">{{ errorText }}</p>
        <el-button
          type="primary"
          class="login-button"
          :loading="authStore.loading"
          native-type="submit"
          @click="handleLogin"
        >
          登录
        </el-button>
      </el-form>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
}

.login-card {
  width: 100%;
  max-width: 380px;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  padding: var(--space-6);
}

.login-title {
  margin: 0 0 var(--space-1);
  font-size: 22px;
}

.login-subtitle {
  margin: 0 0 var(--space-6);
  color: var(--color-muted-foreground);
}

.login-error {
  color: var(--color-destructive);
  margin: 0 0 var(--space-3);
}

.login-button {
  width: 100%;
}
</style>
