<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/common/AppIcon.vue'
import { search, type CockpitSearchResult } from '@/api/cockpit'
import { listSystems } from '@/api/system'
import { useAuthStore } from '@/stores/auth'
import type { ManagedSystem } from '@/types/capacity'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const keyword = ref('')
const searching = ref(false)
const result = ref<CockpitSearchResult | null>(null)
const systems = ref<ManagedSystem[]>([])
const systemsExpanded = ref(true)
const mobileOpen = ref(false)
const searchOpen = ref(false)
const theme = ref(localStorage.getItem('caption_theme') ?? 'dark')
let searchTimer: ReturnType<typeof setTimeout> | undefined

const role = computed(() => auth.user?.role ?? '')
const canSystems = computed(() => !role.value || ['OPS_ENGINEER', 'ARCHITECT', 'ADMIN'].includes(role.value))
const canForecast = computed(() => !role.value || ['ARCHITECT', 'ADMIN'].includes(role.value))
const canConfig = computed(() => !role.value || role.value === 'ADMIN')
const userInitial = computed(() => (auth.user?.displayName || auth.user?.username || 'U').slice(0, 1).toUpperCase())
const pageTitle = computed(() => {
  const id = Number(route.params.systemId)
  if (id) return systems.value.find((item) => item.id === id)?.name ?? '纳管系统中心'
  if (route.path.startsWith('/systems')) return '纳管系统中心'
  if (route.path.startsWith('/forecast')) return '智能预测与预案推演'
  if (route.path.startsWith('/config')) return '配置中心'
  return '指挥舱总览'
})

onMounted(async () => {
  applyTheme(theme.value)
  if (!auth.user) {
    try { await auth.loadUser() } catch { /* 由路由守卫处理失效登录态 */ }
  }
  await loadSidebarSystems()
})

onBeforeUnmount(() => {
  if (searchTimer) clearTimeout(searchTimer)
})

watch(() => route.fullPath, () => {
  mobileOpen.value = false
  if (canSystems.value) void loadSidebarSystems()
})

watch(keyword, (value) => {
  if (searchTimer) clearTimeout(searchTimer)
  const query = value.trim()
  if (!query) {
    result.value = null
    searchOpen.value = false
    return
  }
  searchTimer = setTimeout(() => void doSearch(), 260)
})

async function loadSidebarSystems(): Promise<void> {
  if (!canSystems.value) return
  try {
    systems.value = await listSystems()
  } catch {
    systems.value = []
  }
}

function applyTheme(value: string): void {
  document.documentElement.dataset.theme = value
  document.documentElement.classList.toggle('dark', value === 'dark')
}

function toggleTheme(): void {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  applyTheme(theme.value)
  localStorage.setItem('caption_theme', theme.value)
}

function go(path: string): void {
  mobileOpen.value = false
  searchOpen.value = false
  void router.push(path)
}

function addSystem(): void {
  go('/systems?create=1')
}

async function doSearch(): Promise<void> {
  const query = keyword.value.trim()
  if (!query) return
  searching.value = true
  try {
    result.value = await search(query)
    searchOpen.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '检索失败')
  } finally {
    searching.value = false
  }
}

function openSearchSystem(item: ManagedSystem): void {
  keyword.value = ''
  go(`/systems/${item.id}`)
}

function openSearchReport(item: { id: number; systemId: number }): void {
  keyword.value = ''
  go(`/systems/${item.systemId}?reportId=${item.id}`)
}

function logout(): void {
  auth.logout()
  void router.push('/login')
}
</script>

<template>
  <div class="shell">
    <button v-if="mobileOpen" class="sidebar-scrim" type="button" aria-label="关闭导航" @click="mobileOpen = false" />

    <aside class="sidebar" :class="{ open: mobileOpen }">
      <div class="brand-row">
        <button class="brand" type="button" @click="go('/cockpit')">智能容量指挥官</button>
        <button class="icon-button mobile-close" type="button" aria-label="关闭导航" @click="mobileOpen = false">
          <AppIcon name="close" :size="18" />
        </button>
      </div>

      <nav class="nav" aria-label="主导航">
        <button class="nav-item" :class="{ active: route.path === '/cockpit' }" type="button" @click="go('/cockpit')">
          <AppIcon name="dashboard" />
          <span>指挥舱总览</span>
        </button>

        <template v-if="canSystems">
          <div class="nav-group">
            <button class="nav-item nav-parent" :class="{ active: route.path.startsWith('/systems') }" type="button" @click="systemsExpanded = !systemsExpanded">
              <AppIcon name="server" />
              <span>纳管系统中心</span>
              <AppIcon class="chevron" :name="systemsExpanded ? 'chevronDown' : 'chevronRight'" :size="14" />
            </button>
            <div v-if="systemsExpanded" class="system-tree">
              <button
                v-for="item in systems"
                :key="item.id"
                class="system-link"
                :class="{ active: route.params.systemId === String(item.id) }"
                type="button"
                @click="go(`/systems/${item.id}`)"
              >
                <span class="system-name">{{ item.name }}</span>
                <span class="system-score" :class="`tone-${item.status}`">{{ item.healthScore }}</span>
              </button>
              <button v-if="systems.length === 0" class="tree-empty" type="button" @click="addSystem">
                暂无系统，点击接入
              </button>
            </div>
          </div>
        </template>

        <button v-if="canForecast" class="nav-item" :class="{ active: route.path.startsWith('/forecast') }" type="button" @click="go('/forecast')">
          <AppIcon name="trend" />
          <span>智能预测与预案推演</span>
        </button>

        <template v-if="canConfig">
          <div class="nav-divider">配置中心</div>
          <button class="nav-item nav-sub" :class="{ active: route.path === '/config' && route.query.tab !== 'skills' && route.query.tab !== 'models' }" type="button" @click="go('/config?tab=metrics')">
            <AppIcon name="sliders" />
            <span>指标库与字典配置</span>
          </button>
          <button class="nav-item nav-sub" :class="{ active: route.path === '/config' && route.query.tab === 'skills' }" type="button" @click="go('/config?tab=skills')">
            <AppIcon name="cpu" />
            <span>Skills 技能管理</span>
          </button>
          <button class="nav-item nav-sub" :class="{ active: route.path === '/config' && route.query.tab === 'models' }" type="button" @click="go('/config?tab=models')">
            <AppIcon name="database" />
            <span>大模型引擎配置</span>
          </button>
        </template>
      </nav>

      <div class="sidebar-foot">
        <div class="user-card">
          <span class="avatar">{{ userInitial }}</span>
          <div class="user-meta">
            <strong>{{ auth.user?.displayName || auth.user?.username || '当前用户' }}</strong>
            <span>{{ auth.user?.role || 'DEV' }} · {{ auth.user?.tenantId || 'default' }}</span>
          </div>
          <button class="icon-button" type="button" aria-label="退出登录" @click="logout">
            <AppIcon name="logout" />
          </button>
        </div>
      </div>
    </aside>

    <section class="workspace">
      <header class="topbar">
        <button class="icon-button mobile-menu" type="button" aria-label="打开导航" @click="mobileOpen = true">
          <AppIcon name="menu" :size="18" />
        </button>
        <div class="breadcrumb">{{ pageTitle }}</div>

        <div class="search-wrap">
          <AppIcon class="search-icon" name="search" :size="15" />
          <input
            v-model="keyword"
            class="search-input"
            type="search"
            placeholder="检索纳管系统编码、名称或诊断报告..."
            aria-label="全局检索"
            @focus="searchOpen = Boolean(keyword.trim())"
            @keyup.enter="doSearch"
          />
          <div v-if="searchOpen && keyword.trim()" class="search-popover">
            <div v-if="searching" class="search-empty">正在检索…</div>
            <template v-else-if="result && (result.systems.length || result.reports.length)">
              <div v-if="result.systems.length" class="search-group">
                <span class="search-label">纳管系统</span>
                <button v-for="item in result.systems" :key="`s-${item.id}`" type="button" @click="openSearchSystem(item)">
                  <span>{{ item.name }}</span><small>{{ item.code }}</small>
                </button>
              </div>
              <div v-if="result.reports.length" class="search-group">
                <span class="search-label">诊断报告</span>
                <button v-for="item in result.reports" :key="`r-${item.id}`" type="button" @click="openSearchReport(item)">
                  <span>{{ item.title }}</span><small>{{ item.healthScore }} 分</small>
                </button>
              </div>
            </template>
            <div v-else class="search-empty">未匹配到相关系统或归档报告</div>
          </div>
        </div>

        <div class="top-actions">
          <button class="theme-button" type="button" @click="toggleTheme">
            <AppIcon :name="theme === 'dark' ? 'sun' : 'moon'" :size="15" />
            <span>{{ theme === 'dark' ? '指挥舱模式' : '日间模式' }}</span>
          </button>
          <button v-if="canSystems" class="primary-button" type="button" @click="addSystem">
            <AppIcon name="plus" :size="15" />接入系统
          </button>
        </div>
      </header>

      <main class="content"><router-view /></main>
    </section>
  </div>
</template>

<style scoped>
.shell { min-height: 100vh; display: flex; background: var(--app-background); }
.sidebar { position: fixed; inset: 0 auto 0 0; z-index: 40; width: 248px; display: flex; flex-direction: column; background: var(--app-surface); border-right: 1px solid var(--app-border); }
.brand-row { height: 56px; padding: 0 16px; display: flex; align-items: center; justify-content: space-between; border-bottom: 1px solid var(--app-border); }
.brand { border: 0; background: none; color: var(--app-text); font-size: 14px; font-weight: 800; letter-spacing: -0.02em; padding: 0; }
.nav { flex: 1; overflow-y: auto; padding: 12px 10px; display: grid; align-content: start; gap: 3px; }
.nav-item { width: 100%; min-height: 36px; display: flex; align-items: center; gap: 10px; border: 0; border-radius: 6px; padding: 8px 10px; background: transparent; color: var(--app-text-secondary); text-align: left; transition: background 160ms ease, color 160ms ease; }
.nav-item:hover { background: var(--app-surface-hover); color: var(--app-text); }
.nav-item.active { background: var(--app-primary-soft); color: var(--app-primary); font-weight: 700; }
.nav-item span { flex: 1; min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.nav-parent .chevron { margin-left: auto; opacity: .65; }
.nav-group { display: grid; gap: 2px; }
.system-tree { margin: 2px 0 6px 18px; padding-left: 10px; border-left: 1px solid var(--app-border); display: grid; gap: 2px; }
.system-link { width: 100%; min-height: 32px; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 6px 8px; border: 0; border-radius: 5px; background: transparent; color: var(--app-text-muted); text-align: left; }
.system-link:hover, .system-link.active { background: var(--app-surface-hover); color: var(--app-text); }
.system-name { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.system-score { flex: 0 0 auto; font-family: 'JetBrains Mono', Consolas, monospace; font-size: 11px; font-weight: 700; }
.tone-healthy { color: var(--app-success); }
.tone-warn { color: var(--app-warning); }
.tone-crit, .tone-missing { color: var(--app-critical); }
.tree-empty { border: 0; background: none; color: var(--app-text-muted); font-size: 11px; text-align: left; padding: 6px 8px; }
.nav-divider { margin: 12px 10px 4px; padding-top: 12px; border-top: 1px solid var(--app-border); color: var(--app-text-muted); font-size: 11px; font-weight: 700; letter-spacing: .02em; }
.nav-sub { min-height: 34px; padding: 7px 10px; font-size: 12px; }
.sidebar-foot { padding: 12px 10px; border-top: 1px solid var(--app-border); }
.user-card { display: flex; align-items: center; gap: 8px; padding: 8px; border-radius: 7px; background: var(--app-surface-muted); }
.avatar { width: 28px; height: 28px; display: grid; place-items: center; flex: 0 0 auto; border-radius: 7px; background: var(--app-primary); color: #fff; font-size: 12px; font-weight: 800; }
.user-meta { flex: 1; min-width: 0; display: grid; gap: 2px; }
.user-meta strong { font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.user-meta span { font-size: 10px; color: var(--app-text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.icon-button { width: 30px; height: 30px; display: grid; place-items: center; flex: 0 0 auto; border: 0; border-radius: 6px; background: transparent; color: var(--app-text-muted); }
.icon-button:hover { background: var(--app-surface-hover); color: var(--app-text); }
.workspace { flex: 1; min-width: 0; margin-left: 248px; display: flex; flex-direction: column; }
.topbar { position: sticky; top: 0; z-index: 30; height: 56px; display: flex; align-items: center; gap: 20px; padding: 0 24px; background: color-mix(in srgb, var(--app-surface) 96%, transparent); border-bottom: 1px solid var(--app-border); backdrop-filter: blur(12px); }
.breadcrumb { min-width: 150px; color: var(--app-text-secondary); font-size: 12px; font-weight: 700; white-space: nowrap; }
.search-wrap { position: relative; flex: 1; max-width: 430px; }
.search-icon { position: absolute; left: 11px; top: 50%; transform: translateY(-50%); color: var(--app-text-muted); pointer-events: none; }
.search-input { width: 100%; height: 32px; padding: 0 12px 0 34px; border: 1px solid var(--app-border); border-radius: 6px; background: var(--app-surface-muted); color: var(--app-text); outline: none; }
.search-input::placeholder { color: var(--app-text-muted); }
.search-input:focus { border-color: var(--app-primary); box-shadow: 0 0 0 2px var(--app-primary-soft); }
.search-popover { position: absolute; left: 0; right: 0; top: 40px; z-index: 50; padding: 8px; border: 1px solid var(--app-border); border-radius: 8px; background: var(--app-surface-elevated); box-shadow: var(--app-shadow); }
.search-group + .search-group { margin-top: 8px; padding-top: 8px; border-top: 1px solid var(--app-border); }
.search-label { display: block; padding: 4px 8px; color: var(--app-text-muted); font-size: 10px; font-weight: 700; }
.search-group button { width: 100%; display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 8px; border: 0; border-radius: 5px; background: transparent; color: var(--app-text); text-align: left; }
.search-group button:hover { background: var(--app-surface-hover); }
.search-group small { color: var(--app-text-muted); }
.search-empty { padding: 14px 8px; color: var(--app-text-muted); font-size: 12px; }
.top-actions { display: flex; align-items: center; gap: 8px; margin-left: auto; }
.theme-button, .primary-button { height: 32px; display: inline-flex; align-items: center; gap: 6px; border-radius: 6px; padding: 0 10px; font-size: 12px; white-space: nowrap; }
.theme-button { border: 1px solid var(--app-border); background: transparent; color: var(--app-text-secondary); }
.theme-button:hover { background: var(--app-surface-hover); color: var(--app-text); }
.primary-button { border: 0; background: var(--app-primary); color: #fff; font-weight: 700; }
.primary-button:hover { background: var(--app-primary-hover); }
.content { flex: 1; width: 100%; max-width: 1440px; margin: 0 auto; padding: 20px 24px 32px; }
.mobile-menu, .mobile-close { display: none; }
.sidebar-scrim { display: none; }

@media (max-width: 960px) {
  .sidebar { transform: translateX(-100%); transition: transform 180ms ease; box-shadow: var(--app-shadow); }
  .sidebar.open { transform: translateX(0); }
  .sidebar-scrim { position: fixed; inset: 0; z-index: 35; display: block; border: 0; background: rgba(2, 6, 23, .62); }
  .workspace { margin-left: 0; }
  .mobile-menu, .mobile-close { display: grid; }
  .topbar { gap: 10px; padding: 0 14px; }
  .breadcrumb { min-width: 0; flex: 1; overflow: hidden; text-overflow: ellipsis; }
  .search-wrap { display: none; }
  .content { padding: 16px 14px 28px; }
}

@media (max-width: 600px) {
  .theme-button span { display: none; }
  .theme-button { padding: 0 8px; }
  .primary-button { padding: 0 9px; }
}
</style>
