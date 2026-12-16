/** 迁移器：首建、幂等、checksum 阻断、跳号、升级备份与保留 3 份。 */
import {
  mkdtempSync,
  mkdirSync,
  readFileSync,
  readdirSync,
  writeFileSync,
  copyFileSync,
} from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { describe, expect, it, beforeEach } from 'vitest'
import { openDatabase, type CaptionDatabase } from '../../src/main/db/connection'
import { MigrationError, runMigrations } from '../../src/main/db/migrator'

const RESOURCES_V1 = join(
  __dirname,
  '../../resources/migrations/caption_db/sqlite/V1__init_caption_client.sql',
)

let workDir: string
let migrationsDir: string
let backupsDir: string
let db: CaptionDatabase

beforeEach(() => {
  workDir = mkdtempSync(join(tmpdir(), 'caption-mig-'))
  migrationsDir = join(workDir, 'migrations')
  backupsDir = join(workDir, 'backups')
  mkdirSync(migrationsDir, { recursive: true })
  mkdirSync(backupsDir, { recursive: true })
  copyFileSync(RESOURCES_V1, join(migrationsDir, 'V1__init_caption_client.sql'))
  db = openDatabase(join(workDir, 'caption_db.sqlite'))
})

describe('migrator', () => {
  it('首次建库创建全部表并强制 PRAGMA', async () => {
    const applied = await runMigrations(db, migrationsDir, backupsDir)
    expect(applied).toEqual([1])
    const tables = (
      db.prepare("SELECT name FROM sqlite_master WHERE type='table'").all() as { name: string }[]
    ).map((r) => r.name)
    expect(tables).toEqual(
      expect.arrayContaining([
        'schema_migrations',
        'client_preference',
        'authorized_workspace',
        'local_session_index',
        'encrypted_secret',
      ]),
    )
    expect(db.pragma('journal_mode', { simple: true })).toBe('wal')
    expect(db.pragma('foreign_keys', { simple: true })).toBe(1)
    expect(db.pragma('busy_timeout', { simple: true })).toBe(5000)
  })

  it('重复启动幂等且不产生备份', async () => {
    await runMigrations(db, migrationsDir, backupsDir)
    const applied = await runMigrations(db, migrationsDir, backupsDir)
    expect(applied).toEqual([])
    expect(readdirSync(backupsDir)).toHaveLength(0)
  })

  it('checksum 篡改立即阻断', async () => {
    await runMigrations(db, migrationsDir, backupsDir)
    const script = join(migrationsDir, 'V1__init_caption_client.sql')
    writeFileSync(script, readFileSync(script, 'utf-8') + '\n-- tampered\n')
    await expect(runMigrations(db, migrationsDir, backupsDir)).rejects.toThrow(MigrationError)
  })

  it('版本跳号检测', async () => {
    copyFileSync(RESOURCES_V1, join(migrationsDir, 'V3__gap.sql'))
    await expect(runMigrations(db, migrationsDir, backupsDir)).rejects.toThrow(/跳号|连续/)
  })

  it('V1→V2 升级先备份，且仅保留最近 3 份', async () => {
    await runMigrations(db, migrationsDir, backupsDir)
    // 预置 3 份历史备份（时间戳排序在前）
    for (let i = 1; i <= 3; i++) {
      writeFileSync(join(backupsDir, `caption_db_v0_to_v1_100000000000${i}.sqlite.bak`), 'old')
    }
    writeFileSync(
      join(migrationsDir, 'V2__add_dummy.sql'),
      'CREATE TABLE dummy_upgrade (id INTEGER PRIMARY KEY);',
    )
    const applied = await runMigrations(db, migrationsDir, backupsDir)
    expect(applied).toEqual([2])
    const backups = readdirSync(backupsDir).filter((f) => f.endsWith('.sqlite.bak'))
    expect(backups).toHaveLength(3)
    expect(backups.some((f) => f.includes('_v1_to_v2_'))).toBe(true)
    // 最旧的被清理
    expect(backups).not.toContain('caption_db_v0_to_v1_1000000000001.sqlite.bak')
  })

  it('迁移失败回滚并阻断（备份保留）', async () => {
    await runMigrations(db, migrationsDir, backupsDir)
    writeFileSync(join(migrationsDir, 'V2__broken.sql'), 'CREATE TABLE broken_syntax (;')
    await expect(runMigrations(db, migrationsDir, backupsDir)).rejects.toThrow(MigrationError)
    const tables = (
      db.prepare("SELECT name FROM sqlite_master WHERE type='table'").all() as { name: string }[]
    ).map((r) => r.name)
    expect(tables).not.toContain('broken_syntax')
    const backups = readdirSync(backupsDir).filter((f) => f.endsWith('.sqlite.bak'))
    expect(backups.length).toBeGreaterThanOrEqual(1)
  })
})
