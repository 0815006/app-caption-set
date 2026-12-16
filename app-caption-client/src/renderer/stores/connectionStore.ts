import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { ConnectionInfo, WorkspaceRow } from '../types/bridge.d'

export const useConnectionStore = defineStore('connection', () => {
  const connection = ref<ConnectionInfo>({
    mode: 'local',
    baseUrl: '',
    token: '',
    ready: false,
  })
  const workspaces = ref<WorkspaceRow[]>([])
  const remoteBaseUrl = ref('')
  const remoteLoginToken = ref('')
  const switching = ref(false)
  const statusError = ref('')

  const ready = computed(() => connection.value.ready)

  async function refresh(): Promise<void> {
    connection.value = await window.captionBridge.getConnectionInfo()
    workspaces.value = await window.captionBridge.listWorkspaces()
    const stored = await window.captionBridge.getPreference('remote_base_url')
    if (stored) remoteBaseUrl.value = JSON.parse(stored) as string
  }

  async function useLocal(): Promise<void> {
    switching.value = true
    statusError.value = ''
    try {
      await window.captionBridge.setPreference('connection_mode', JSON.stringify('local'))
      connection.value = await window.captionBridge.restartLocal()
    } catch (error) {
      statusError.value = error instanceof Error ? error.message : '本机 Agent 启动失败'
    } finally {
      switching.value = false
    }
  }

  async function useRemote(baseUrl: string, loginToken: string): Promise<void> {
    switching.value = true
    statusError.value = ''
    try {
      remoteBaseUrl.value = baseUrl
      remoteLoginToken.value = loginToken
      await window.captionBridge.setPreference('connection_mode', JSON.stringify('remote'))
      await window.captionBridge.setPreference('remote_base_url', JSON.stringify(baseUrl))
      connection.value = { mode: 'remote', baseUrl, token: '', ready: baseUrl !== '' }
    } finally {
      switching.value = false
    }
  }

  async function addWorkspace(): Promise<void> {
    workspaces.value = await window.captionBridge.pickDirectory()
  }

  async function toggleWorkspace(id: number, enabled: boolean): Promise<void> {
    workspaces.value = await window.captionBridge.setWorkspaceEnabled(id, enabled)
  }

  return {
    connection,
    workspaces,
    remoteBaseUrl,
    remoteLoginToken,
    switching,
    statusError,
    ready,
    refresh,
    useLocal,
    useRemote,
    addWorkspace,
    toggleWorkspace,
  }
})
