import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useSystemStore } from './system'

const mockListSystems = vi.fn()
const mockGetSystem = vi.fn()
const mockListBatches = vi.fn()
const mockListFiles = vi.fn()
const mockPasteFile = vi.fn()

vi.mock('@/api/system', () => ({
  listSystems: (...args: unknown[]) => mockListSystems(...args),
  getSystem: (...args: unknown[]) => mockGetSystem(...args),
  createSystem: vi.fn(),
  updateSystem: vi.fn(),
  deleteSystem: vi.fn(),
}))
vi.mock('@/api/ops', () => ({
  listBatches: (...args: unknown[]) => mockListBatches(...args),
  listFiles: (...args: unknown[]) => mockListFiles(...args),
  createBatch: vi.fn(),
  uploadFile: vi.fn(),
  pasteFile: (...args: unknown[]) => mockPasteFile(...args),
  updateFile: vi.fn(),
  deleteFile: vi.fn(),
}))

const system = {
  id: 1,
  tenantId: 't-1',
  name: '订单系统',
  code: 'ORDER',
  businessLine: '',
  tier: '',
  owner: '',
  architecture: '',
  healthScore: 80,
  status: 'healthy',
  bottleneckSummary: '',
  lastAnalyzedAt: null,
  createTime: 1,
  updateTime: 1,
}

describe('system store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('loads systems into list', async () => {
    mockListSystems.mockResolvedValue([system])
    const store = useSystemStore()
    await store.loadSystems()
    expect(store.systems).toHaveLength(1)
    expect(store.loading).toBe(false)
  })

  it('sets error and clears list on failure', async () => {
    mockListSystems.mockRejectedValue(new Error('网络失败'))
    const store = useSystemStore()
    await store.loadSystems()
    expect(store.error).toContain('网络失败')
    expect(store.loading).toBe(false)
    expect(store.systems).toHaveLength(0)
  })

  it('selects system and loads batches without files', async () => {
    mockGetSystem.mockResolvedValue({ system, metrics: [] })
    mockListBatches.mockResolvedValue([])
    const store = useSystemStore()
    await store.selectSystem(1)
    expect(store.current?.system.id).toBe(1)
    expect(store.batches).toHaveLength(0)
    expect(store.selectedBatchId).toBeNull()
  })

  it('refreshes files after upload', async () => {
    mockPasteFile.mockResolvedValue({ id: 9 })
    mockListFiles.mockResolvedValue({ files: [{ id: 9 }], archivedCount: 0, totalCount: 1 })
    const store = useSystemStore()
    await store.uploadFile(5, { content: 'cpu=80%' })
    expect(mockPasteFile).toHaveBeenCalledWith(5, expect.anything())
    expect(mockListFiles).toHaveBeenCalledWith(5)
    expect(store.files).toHaveLength(1)
  })

  it('returns empty files on list failure', async () => {
    mockListFiles.mockRejectedValue(new Error('加载失败'))
    const store = useSystemStore()
    await store.loadFiles(5)
    expect(store.files).toHaveLength(0)
    expect(store.error).toContain('加载失败')
  })
})
