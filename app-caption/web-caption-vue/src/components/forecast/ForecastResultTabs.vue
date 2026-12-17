<script setup lang="ts">
import { ref } from 'vue'
import StatusTag from '@/components/common/StatusTag.vue'
import ScenarioTable from './ScenarioTable.vue'
import KneeCurveChart from './KneeCurveChart.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import type { ForecastResult, HealthStatus } from '@/types/capacity'

defineProps<{ result: ForecastResult | null }>()
const tab = ref<'conclusion' | 'playbook'>('conclusion')

function statusOf(value?: string): HealthStatus | 'missing' {
  return value === 'healthy' || value === 'warn' || value === 'crit' ? value : 'missing'
}
</script>

<template>
  <section class="app-card result">
    <template v-if="result">
      <div class="head">
        <div>
          <strong class="score">{{ result.predictedOverallScore ?? '—' }}</strong>
          <StatusTag :status="statusOf(result.predictedStatus)" />
          <span v-if="result.firstBreachComponent">首击穿点：{{ result.firstBreachComponent }}</span>
        </div>
        <el-tag :type="result.confidence === 'low' ? 'danger' : result.confidence === 'medium' ? 'warning' : 'success'">
          置信度 {{ { high: '高', medium: '中', low: '低' }[result.confidence ?? 'low'] }}
        </el-tag>
      </div>
      <el-alert v-if="result.confidence === 'low'" :title="result.confidenceReason || '基线缺失或陈旧，结论仅供参考'" type="warning" show-icon :closable="false" />
      <el-tabs v-model="tab">
        <el-tab-pane label="容量结论" name="conclusion">
          <h4>三情景对比</h4>
          <ScenarioTable v-if="result.scenarios?.length" :scenarios="result.scenarios" />
          <EmptyState v-else title="暂无情景数据" />
          <h4>拐点曲线</h4>
          <KneeCurveChart :points="result.kneeCurvePoints" />
          <el-collapse v-if="result.assumptions?.length">
            <el-collapse-item title="假设清单">
              <ul><li v-for="(item, index) in result.assumptions" :key="index">{{ item }}</li></ul>
            </el-collapse-item>
          </el-collapse>
        </el-tab-pane>
        <el-tab-pane label="应急预案" name="playbook">
          <template v-if="result.playbook">
            <h4>T-7 扩容</h4><p>{{ result.playbook.t7Scale || '暂无' }}</p>
            <h4>T0 降级</h4><p>{{ result.playbook.t0Degrade || '暂无' }}</p>
            <h4>红线阈值</h4>
            <ul v-if="result.playbook.redline?.length"><li v-for="item in result.playbook.redline" :key="item">{{ item }}</li></ul>
            <p v-else>暂无</p>
            <h4>雪崩止血 SOP</h4><p>{{ result.playbook.avalancheSop || '暂无' }}</p>
          </template>
          <EmptyState v-else title="暂无预案" />
        </el-tab-pane>
      </el-tabs>
    </template>
    <EmptyState v-else title="尚未推演" description="填写参数并开始推演" />
  </section>
</template>

<style scoped>
.result { padding: 16px; }
.head { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 12px; }
.score { font-size: 30px; margin-right: 8px; }
.head > div { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
h4 { margin: 14px 0 8px; font-size: 14px; }
p, li { font-size: 13px; line-height: 1.7; }
</style>
