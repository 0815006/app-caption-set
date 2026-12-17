import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as opsApi from '@/api/ops'
import * as systemApi from '@/api/system'
import type { BatchFilesView, ManagedSystem, OpsBatch, OpsFileView, SystemView } from '@/types/capacity'

export interface UploadPayload {
  file?: File
  fileName?: string
  content?: string
  categoryId?: number | null
  periodId?: number | null
  captureWindow?: string
  remark?: string
}

export const useSystemStore = defineStore('system', () => {
  const systems = ref<ManagedSystem[]>([])
  const current = ref<SystemView | null>(null)
  const batches = ref<OpsBatch[]>([])
  const selectedBatchId = ref<number | null>(null)
  const files = ref<OpsFileView[]>([])
  const loading = ref(false)
  const error = ref('')

  async function loadSystems(keyword = ''): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      systems.value = await systemApi.listSystems(keyword)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
      systems.value = []
    } finally {
      loading.value = false
    }
  }

  async function selectSystem(id: number): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      current.value = await systemApi.getSystem(id)
      batches.value = await opsApi.listBatches(id)
      selectedBatchId.value = null
      files.value = []
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    } finally {
      loading.value = false
    }
  }

  async function saveSystem(payload: systemApi.SystemPayload, id?: number): Promise<void> {
    error.value = ''
    try {
      if (id) await systemApi.updateSystem(id, payload)
      else await systemApi.createSystem(payload)
      await loadSystems()
      if (id && current.value?.system.id === id) await selectSystem(id)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  async function removeSystem(id: number): Promise<void> {
    error.value = ''
    try {
      await systemApi.deleteSystem(id)
      if (current.value?.system.id === id) current.value = null
      await loadSystems()
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  async function createBatch(payload: {
    systemId: number
    title: string
    periodId?: number | null
    captureWindow?: string
    operatorName?: string
    remark?: string
  }): Promise<void> {
    error.value = ''
    try {
      await opsApi.createBatch(payload)
      if (current.value) batches.value = await opsApi.listBatches(current.value.system.id)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  async function loadFiles(batchId: number): Promise<void> {
    error.value = ''
    selectedBatchId.value = batchId
    try {
      const view: BatchFilesView = await opsApi.listFiles(batchId)
      files.value = view.files
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
      files.value = []
    }
  }

  async function uploadFile(batchId: number, payload: UploadPayload): Promise<void> {
    error.value = ''
    try {
      if (payload.content !== undefined) {
        await opsApi.pasteFile(batchId, {
          fileName: payload.fileName || 'paste.txt',
          content: payload.content,
          categoryId: payload.categoryId ?? null,
          periodId: payload.periodId ?? null,
          captureWindow: payload.captureWindow,
          remark: payload.remark,
        })
      } else if (payload.file) {
        await opsApi.uploadFile(batchId, payload.file, {
          categoryId: payload.categoryId ?? null,
          periodId: payload.periodId ?? null,
          captureWindow: payload.captureWindow,
          remark: payload.remark,
        })
      } else {
        throw new Error('请选择文件或粘贴正文')
      }
      await loadFiles(batchId)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  async function updateFile(id: number, payload: { content?: string; remark?: string }): Promise<void> {
    error.value = ''
    try {
      await opsApi.updateFile(id, payload)
      if (selectedBatchId.value) await loadFiles(selectedBatchId.value)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  async function deleteFile(id: number): Promise<void> {
    error.value = ''
    try {
      await opsApi.deleteFile(id)
      if (selectedBatchId.value) await loadFiles(selectedBatchId.value)
    } catch (ex) {
      error.value = ex instanceof Error ? ex.message : String(ex)
    }
  }

  return {
    systems,
    current,
    batches,
    selectedBatchId,
    files,
    loading,
    error,
    loadSystems,
    selectSystem,
    saveSystem,
    removeSystem,
    createBatch,
    loadFiles,
    uploadFile,
    updateFile,
    deleteFile,
  }
})
