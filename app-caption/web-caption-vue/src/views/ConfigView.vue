<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SkeletonBlock from '@/components/common/SkeletonBlock.vue'
import MetricDictionaryPanel from '@/components/config/MetricDictionaryPanel.vue'
import PeriodCategoryPanel from '@/components/config/PeriodCategoryPanel.vue'
import SkillPanel from '@/components/config/SkillPanel.vue'
import ModelRoutingPanel from '@/components/config/ModelRoutingPanel.vue'
import TokenUsagePanel from '@/components/config/TokenUsagePanel.vue'
import { useConfigStore } from '@/stores/config'

const route = useRoute()
const router = useRouter()
const store = useConfigStore()
const tab = ref((route.query.tab as string) ?? 'metrics')

onMounted(() => store.loadAll())
watch(tab, (value) => router.replace({ query: { ...route.query, tab: value } }))
</script>

<template>
  <section class="page">
    <PageHeader title="配置中心" description="维护指标、时期、类目、Skill 与模型引擎" />
    <div v-if="store.loading" class="loading"><SkeletonBlock height="280px" /></div>
    <el-alert v-else-if="store.error" :title="store.error" type="error" show-icon :closable="false" />
    <el-tabs v-else v-model="tab">
      <el-tab-pane label="指标 / 时期 / 类目" name="metrics">
        <MetricDictionaryPanel />
        <PeriodCategoryPanel />
      </el-tab-pane>
      <el-tab-pane label="Skill" name="skills">
        <SkillPanel />
      </el-tab-pane>
      <el-tab-pane label="模型引擎" name="models">
        <ModelRoutingPanel />
        <TokenUsagePanel />
      </el-tab-pane>
    </el-tabs>
  </section>
</template>

<style scoped>
.page { padding: 20px; }
.loading { padding: 20px 0; }
</style>
