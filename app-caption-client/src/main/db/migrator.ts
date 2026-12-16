/**
 * caption_db.sqlite 轻量迁移器：
 * schema_migrations + SHA-256 checksum 校验 + 升级前 backup（保留最近 3 份）+ 失败阻断。
 */
import { createHash } from 'node:crypto'
import { readFileSync, readdirSync, unlinkSync } from 'node:fs'
import { join } from 'node:path'
import type { CaptionDatabase } from './connection'

const SCRIPT_RE = /^V(\d+)__([a-z0-9_]+)\.sql$/
const MAX_BACKUPS = 3

export class MigrationError extends Error {}

interface Script {
  version: number
  name: string
  path: string
}

interface MigrationRow {
  version: number
  script_name: string
  checksum: string
}

function discoverScripts(migrationsDir: string): Script[] {
  const files = readdirSync(migrationsDir).filter((f) => f.endsWith('.sql'))
  const scripts: Script[] = []
  for (const name of files) {
    const matched = SCRIPT_RE.exec(name)
    if (!matched) {
      throw new MigrationError(`脚本命名不符合 V<N>__<desc>.sql 规范: ${name}`)
    }
    scripts.push({ version: Number(matched[1]), name, path: join(migrationsDir, name) })
  }
  scripts.sort((a, b) => a.version - b.version)
  const versions = scripts.map((s) => s.version)
  if (new Set(versions).size !== versions.length) {
    throw new MigrationError(`迁移版本号重复: ${versions.join(',')}`)
  }
  versions.forEach((v, i) => {
    if (v !== i + 1) {
      throw new MigrationError(`迁移版本号必须从 1 连续不跳号: ${versions.join(',')}`)
    }
  })
  return scripts
}

function pruneBackups(backupsDir: string): void {
  const backups = readdirSync(backupsDir)
    .filter((f) => f.startsWith('caption_db_') && f.endsWith('.sqlite.bak'))
    .sort()
  while (backups.length > MAX_BACKUPS) {
    const oldest = backups.shift()
    if (oldest) unlinkSync(join(backupsDir, oldest))
  }
}

export async function runMigrations(
  db: CaptionDatabase,
  migrationsDir: string,
  backupsDir: string,
): Promise<number[]> {
  const scripts = discoverScripts(migrationsDir)
  db.exec(
    'CREATE TABLE IF NOT EXISTS schema_migrations (' +
      'version INTEGER PRIMARY KEY, ' +
      'script_name TEXT NOT NULL, ' +
      'checksum TEXT NOT NULL, ' +
      'executed_at INTEGER NOT NULL)',
  )
  const executed = new Map<number, MigrationRow>(
    (
      db
        .prepare('SELECT version, script_name, checksum FROM schema_migrations')
        .all() as MigrationRow[]
    ).map((row) => [row.version, row]),
  )

  const pending = scripts.filter((s) => !executed.has(s.version))
  // checksum 篡改校验（含已执行脚本）
  for (const script of scripts) {
    const content = readFileSync(script.path, 'utf-8')
    const checksum = createHash('sha256').update(content, 'utf-8').digest('hex')
    const record = executed.get(script.version)
    if (record && (record.checksum !== checksum || record.script_name !== script.name)) {
      throw new MigrationError(`已执行脚本被篡改（checksum 不一致），阻断启动: ${script.name}`)
    }
  }
  if (pending.length === 0) return []

  // 存在历史库且有待执行迁移 → 先备份
  const fromVersion = executed.size > 0 ? Math.max(...executed.keys()) : 0
  if (fromVersion > 0) {
    const toVersion = pending[pending.length - 1].version
    const backupPath = join(
      backupsDir,
      `caption_db_v${fromVersion}_to_v${toVersion}_${Date.now()}.sqlite.bak`,
    )
    await db.backup(backupPath)
  }

  const applied: number[] = []
  const insert = db.prepare(
    'INSERT INTO schema_migrations (version, script_name, checksum, executed_at) VALUES (?, ?, ?, ?)',
  )
  const transaction = db.transaction(() => {
    for (const script of pending) {
      const content = readFileSync(script.path, 'utf-8')
      const checksum = createHash('sha256').update(content, 'utf-8').digest('hex')
      db.exec(content)
      insert.run(script.version, script.name, checksum, Date.now())
      applied.push(script.version)
    }
  })
  try {
    transaction()
  } catch (error) {
    throw new MigrationError(
      `迁移执行失败，已回滚并阻断启动（备份保留供恢复）: ${String(error)}`,
    )
  }
  if (fromVersion > 0) pruneBackups(backupsDir)
  return applied
}
