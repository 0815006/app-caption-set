import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as api from '@/api/config'
import type { BusinessPeriod, FileCategory, MetricDefinition } from '@/types/capacity'

export const useConfigStore = defineStore('config', () => {
  const metrics = ref<MetricDefinition[]>([])
  const periods = ref<BusinessPeriod[]>([])
  const categories = ref<FileCategory[]>([])
  const skills = ref<api.SkillDefinition[]>([])
  const models = ref<api.ModelRoutingView[]>([])
  const loading = ref(false)
  const error = ref('')

  function fail(ex: unknown) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  }

  async function loadAll(): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const [m, p, c] = await Promise.all([api.listMetrics(), api.listPeriods(), api.listCategories()])
      metrics.value = m
      periods.value = p
      categories.value = c
      try { skills.value = await api.listSkills() } catch { /* 沙箱或权限受限时降级 */ }
      try { models.value = await api.listModels() } catch { /* 非 ADMIN 自动降级 */ }
    } catch (ex) {
      fail(ex)
    } finally {
      loading.value = false
    }
  }

  async function saveMetric(payload: Partial<MetricDefinition>, id?: number) {
    try { if (id) await api.updateMetric(id, payload); else await api.createMetric(payload); await loadAll() } catch (ex) { fail(ex) }
  }
  async function removeMetric(id: number) { try { await api.deleteMetric(id); await loadAll() } catch (ex) { fail(ex) } }
  async function savePeriod(payload: Partial<BusinessPeriod>, id?: number) {
    try { if (id) await api.updatePeriod(id, payload); else await api.createPeriod(payload); await loadAll() } catch (ex) { fail(ex) }
  }
  async function removePeriod(id: number) { try { await api.deletePeriod(id); await loadAll() } catch (ex) { fail(ex) } }
  async function saveCategory(payload: Partial<FileCategory>, id?: number) {
    try { if (id) await api.updateCategory(id, payload); else await api.createCategory(payload); await loadAll() } catch (ex) { fail(ex) }
  }
  async function removeCategory(id: number) { try { await api.deleteCategory(id); await loadAll() } catch (ex) { fail(ex) } }

  async function loadRevisions(id: number) { return api.listSkillRevisions(id) }
  async function publishSkill(id: number, payload: { role: string; template: string; note: string }) {
    try { await api.publishSkill(id, payload); await loadAll() } catch (ex) { fail(ex) }
  }
  async function rollbackSkill(id: number, version: number, note: string) {
    try { await api.rollbackSkill(id, version, note); await loadAll() } catch (ex) { fail(ex) }
  }

  async function saveModel(payload: api.ModelPayload, id?: number) {
    try { if (id) await api.updateModel(id, payload); else await api.createModel(payload); await loadAll() } catch (ex) { fail(ex) }
  }
  async function removeModel(id: number) { try { await api.deleteModel(id); await loadAll() } catch (ex) { fail(ex) } }
  async function pingModel(id: number) { return api.pingModel(id) }
  async function loadSettings() { return api.getSettings() }
  async function saveSettings(payload: Record<string, string>) { try { await api.saveSettings(payload); await loadAll() } catch (ex) { fail(ex) } }

  return {
    metrics, periods, categories, skills, models, loading, error,
    loadAll, saveMetric, removeMetric, savePeriod, removePeriod, saveCategory, removeCategory,
    loadRevisions, publishSkill, rollbackSkill, saveModel, removeModel, pingModel, loadSettings, saveSettings,
  }
})
