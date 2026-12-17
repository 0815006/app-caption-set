<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SkeletonBlock from '@/components/common/SkeletonBlock.vue'
import ComparePanel from '@/components/forecast/ComparePanel.vue'
import ForecastForm from '@/components/forecast/ForecastForm.vue'
import ForecastResultTabs from '@/components/forecast/ForecastResultTabs.vue'
import CountdownDrawer from '@/components/forecast/CountdownDrawer.vue'
import AlertRulePanel from '@/components/forecast/AlertRulePanel.vue'
import { listSystems } from '@/api/system'
import { listPeriods } from '@/api/config'
import type { BusinessPeriod, ManagedSystem } from '@/types/capacity'
import type { ForecastResult } from '@/types/capacity'

const route = useRoute()
const router = useRouter()
const tab = ref((route.query.tab as string) === 'forecast' ? 'forecast' : 'compare')
const systems = ref<ManagedSystem[]>([])
const periods = ref<BusinessPeriod[]>([])
const loading = ref(true)
const error = ref('')
const forecastResult = ref<ForecastResult | null>(null)
const countdownDrawerVisible = ref(false)
const alertPanelVisible = ref(false)
const initialCountdownId = ref<number | null>(null)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [s, p] = await Promise.all([listSystems(), listPeriods()])
    systems.value = s
    periods.value = p
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(tab, (value) => router.replace({ query: { ...route.query, tab: value } }))
watch(() => route.query.countdownId, (value) => {
  if (value) {
    tab.value = 'forecast'
    initialCountdownId.value = Number(value)
  }
}, { immediate: true })
</script>

<template>
  <section class="page">
    <PageHeader title="对比与推演" description="跨时期缩放对比与容量推演">
      <el-button @click="countdownDrawerVisible = true">倒计时</el-button>
      <el-button @click="alertPanelVisible = true">预警规则</el-button>
    </PageHeader>
    <div v-if="loading" class="loading"><SkeletonBlock height="260px" /></div>
    <EmptyState v-else-if="error" title="加载失败" :description="error" retryable @retry="load" />
    <el-tabs v-else v-model="tab">
      <el-tab-pane label="跨时期对比" name="compare">
        <ComparePanel :systems="systems" :periods="periods" />
      </el-tab-pane>
      <el-tab-pane label="容量推演" name="forecast">
        <div class="forecast-layout">
          <ForecastForm :systems="systems" :periods="periods" :initial-countdown-id="initialCountdownId" @complete="forecastResult = $event" />
          <ForecastResultTabs :result="forecastResult" />
        </div>
      </el-tab-pane>
    </el-tabs>
    <CountdownDrawer v-model:visible="countdownDrawerVisible" :systems="systems" />
    <AlertRulePanel v-if="alertPanelVisible" :visible="alertPanelVisible" @changed="alertPanelVisible = false" />
  </section>
</template>

<style scoped>
.page { padding: 20px; }
.loading { padding: 20px 0; }
.forecast-layout { display: grid; gap: 16px; }
</style>
