<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { search, type CockpitSearchResult } from '@/api/cockpit'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const keyword = ref('')
const searching = ref(false)
const result = ref<CockpitSearchResult | null>(null)

const theme = ref(localStorage.getItem('caption_theme') ?? 'light')
const menus = [
  { path: '/cockpit', label: '指挥舱', roles: ['OPS_ENGINEER', 'ARCHITECT', 'ADMIN'] },
  { path: '/systems', label: '系统中心', roles: ['OPS_ENGINEER', 'ARCHITECT', 'ADMIN'] },
  { path: '/forecast', label: '推演预警', roles: ['ARCHITECT', 'ADMIN'] },
  { path: '/config', label: '配置中心', roles: ['ADMIN'] },
]
const visibleMenus = computed(() => menus.filter((item) => !auth.user?.role || item.roles.includes(auth.user.role)))
const routeRoles = computed(() => (route.meta.roles as string[] | undefined) ?? [])

onMounted(async () => {
  document.documentElement.dataset.theme = theme.value
  if (!auth.user) await auth.loadUser()
  guardRole()
})

function guardRole() {
  if (routeRoles.value.length === 0) return
  if (!auth.user?.role || !routeRoles.value.includes(auth.user.role)) void router.replace('/cockpit')
}

watch(() => [route.path, auth.user?.role], guardRole)

function toggleTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  document.documentElement.dataset.theme = theme.value
  localStorage.setItem('caption_theme', theme.value)
}

async function doSearch() {
  if (!keyword.value.trim()) {
    result.value = null
    return
  }
  searching.value = true
  try {
    result.value = await search(keyword.value.trim())
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '检索失败')
  } finally {
    searching.value = false
  }
}

</script>

<template>
  <div class="layout">
    <aside>
      <div class="brand">容量指挥官</div>
      <nav>
        <router-link v-for="item in visibleMenus" :key="item.path" :to="item.path">{{ item.label }}</router-link>
      </nav>
    </aside>
    <main>
      <header>
        <span>{{ route.meta.title ?? '智能容量指挥官' }}</span>
        <div class="actions">
          <div class="search">
            <el-input
              v-model="keyword"
              clearable
              placeholder="全局检索"
              :loading="searching"
              @change="doSearch"
            />
            <div v-if="result" class="search-result">
              <button v-for="item in result.systems" :key="`s-${item.id}`" type="button" @click="router.push(`/systems/${item.id}`)">{{ item.name }}</button>
              <button v-for="item in result.reports" :key="`r-${item.id}`" type="button" @click="router.push(`/systems/${item.systemId}`)">{{ item.title }}</button>
              <span v-if="!result.systems.length && !result.reports.length">未找到匹配内容</span>
            </div>
          </div>
          <el-button size="small" @click="toggleTheme">主题</el-button>
          <el-button size="small" @click="auth.logout(); router.push('/login')">退出</el-button>
        </div>
      </header>
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.layout { display: grid; grid-template-columns: 200px 1fr; min-height: 100vh; }
aside { background: var(--app-surface); border-right: 1px solid var(--app-border); }
.brand { padding: 20px 16px; font-size: 16px; font-weight: 800; }
nav { display: grid; gap: 4px; padding: 0 8px; }
a { padding: 10px 12px; border-radius: 8px; color: var(--app-text-muted); text-decoration: none; font-size: 13px; }
a.router-link-active { background: var(--app-surface-muted); color: var(--app-primary); font-weight: 700; }
main { display: flex; flex-direction: column; }
header { display: flex; align-items: center; justify-content: space-between; height: 56px; padding: 0 20px; border-bottom: 1px solid var(--app-border); background: var(--app-surface); }
header > span { font-size: 14px; font-weight: 700; }
.actions { display: flex; align-items: center; gap: 8px; }
.search { position: relative; }
.search :deep(.el-input) { width: 240px; }
.search-result { position: absolute; top: 40px; right: 0; width: 320px; z-index: 10; background: var(--app-surface); border: 1px solid var(--app-border); border-radius: 10px; box-shadow: var(--app-shadow); padding: 6px; display: grid; }
.search-result button { text-align: left; padding: 8px; background: none; border: 0; color: var(--app-text); cursor: pointer; }
.search-result button:hover { background: var(--app-surface-muted); }
.search-result span { padding: 8px; color: var(--app-text-muted); font-size: 12px; }
router-view { flex: 1; }
@media (max-width: 768px) { .layout { grid-template-columns: 1fr; } aside { display: none; } }
</style>
