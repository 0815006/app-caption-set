/** userData 路径解析：双库与备份目录，绝不写安装包目录。 */
import { mkdirSync } from 'node:fs'
import { join } from 'node:path'

export interface AppPaths {
  dbDir: string
  backupsDir: string
  captionDbPath: string
  agentCoreDbPath: string
}

export function resolveAppPaths(userDataDir: string): AppPaths {
  const dbDir = join(userDataDir, 'db')
  const backupsDir = join(userDataDir, 'backups')
  mkdirSync(dbDir, { recursive: true })
  mkdirSync(backupsDir, { recursive: true })
  return {
    dbDir,
    backupsDir,
    captionDbPath: join(dbDir, 'caption_db.sqlite'),
    agentCoreDbPath: join(dbDir, 'agent_core_db.sqlite'),
  }
}
