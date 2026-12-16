/** safeStorage 密钥托管：加密入库，明文只在主进程内存短暂存在，严禁回传渲染层。 */
import type { LocalRepository } from '../db/repository'

export interface SafeStorageLike {
  isEncryptionAvailable(): boolean
  encryptString(plainText: string): Buffer
  decryptString(encrypted: Buffer): string
}

export class SecretStore {
  constructor(
    private readonly repo: LocalRepository,
    private readonly safeStorage: SafeStorageLike,
  ) {}

  setModelKey(provider: string, plainKey: string): void {
    if (!this.safeStorage.isEncryptionAvailable()) {
      throw new Error('系统安全存储不可用，拒绝以明文保存密钥')
    }
    const cipher = this.safeStorage.encryptString(plainKey)
    this.repo.putSecret('model_key:' + provider, cipher.toString('base64'))
  }

  hasModelKey(provider: string): boolean {
    return this.repo.hasSecret('model_key:' + provider)
  }

  /** 仅供主进程注入子进程环境变量使用，绝不经 IPC 下发渲染层。 */
  readModelKeyForInjection(provider: string): string | null {
    const cipher = this.repo.getSecretCipher('model_key:' + provider)
    if (!cipher) return null
    return this.safeStorage.decryptString(Buffer.from(cipher, 'base64'))
  }
}
