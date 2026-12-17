<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SkeletonBlock from '@/components/common/SkeletonBlock.vue'
import SystemHealthCard from '@/components/cockpit/SystemHealthCard.vue'
import CountdownPanel from '@/components/cockpit/CountdownPanel.vue'
import RiskTodoPanel from '@/components/cockpit/RiskTodoPanel.vue'
import ActivityFeed from '@/components/cockpit/ActivityFeed.vue'
import { getOverview, listActivities, type ActivityItem, type CockpitOverview } from '@/api/cockpit'

const router = useRouter()
const overview = ref<CockpitOverview | null>(null)
const activities = ref<ActivityItem[]>([])
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [overviewData, activitiesData] = await Promise.all([getOverview(), listActivities()])
    overview.value = overviewData
    activities.value = activitiesData
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  } finally {
    loading.value = false
  }
}

onMounted(load)

function openSystem(id: number) {
  void router.push(`/systems/${id}`)
}

async function onClosed() {
  if (!overview.value) return
  try { overview.value = await getOverview() } catch { /* 局部失败忽略 */ }
}
</script>

<template>
  <section class="page">
    <PageHeader title="智能容量指挥舱" description="纳管系统健康、倒计时与风险一览" />
    <div v-if="loading" class="loading">
      <SkeletonBlock v-for="i in 3" :key="i" height="150px" />
    </div>
    <EmptyState v-else-if="error" title="加载失败" :description="error" retryable @retry="load" />
    <template v-else-if="overview">
      <div class="layout">
        <div class="cards">
          <SystemHealthCard v-for="item in overview.systems" :key="item.id" :system="item" @open="openSystem" />
          <EmptyState v-if="overview.systems.length === 0" title="暂无纳管系统" description="前往系统中心接入" />
        </div>
        <aside class="side">
          <CountdownPanel :countdowns="overview.countdowns" />
          <RiskTodoPanel :todos="overview.riskTodos" @closed="onClosed" />
        </aside>
      </div>
      <el-collapse class="activity">
        <el-collapse-item :title="`活动流（${activities.length}）`">
          <ActivityFeed :activities="activities" />
        </el-collapse-item>
      </el-collapse>
    </template>
  </section>
</template>

<style scoped>
.page { padding: 20px; }
.loading { display: grid; gap: 14px; }
.layout { display: grid; grid-template-columns: 1fr 300px; gap: 16px; align-items: start; }
.cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; }
.side { display: grid; gap: 16px; }
.activity { margin-top: 16px; }
@media (max-width: 960px) { .layout { grid-template-columns: 1fr; } }
</style>
