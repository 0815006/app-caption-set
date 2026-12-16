/** caption_db.sqlite 单写者仓储：偏好 / 授权目录 / 会话索引 / 密文。 */
import type { CaptionDatabase } from './connection'

export interface WorkspaceRow {
  id: number
  dir_path: string
  alias: string
  enabled: number
  created_at: number
}

export interface SessionIndexRow {
  session_id: string
  connection_mode: string
  title: string
  last_run_id: string
  created_at: number
  updated_at: number
}

export class LocalRepository {
  constructor(private readonly db: CaptionDatabase) {}

  getPreference(key: string): string | null {
    const row = this.db
      .prepare('SELECT pref_value_json FROM client_preference WHERE pref_key = ?')
      .get(key) as { pref_value_json: string } | undefined
    return row ? row.pref_value_json : null
  }

  setPreference(key: string, valueJson: string): void {
    this.db
      .prepare(
        'INSERT INTO client_preference (pref_key, pref_value_json, updated_at) VALUES (?, ?, ?) ' +
          'ON CONFLICT(pref_key) DO UPDATE SET pref_value_json = excluded.pref_value_json, ' +
          'updated_at = excluded.updated_at',
      )
      .run(key, valueJson, Date.now())
  }

  listWorkspaces(): WorkspaceRow[] {
    return this.db
      .prepare('SELECT * FROM authorized_workspace ORDER BY created_at ASC')
      .all() as WorkspaceRow[]
  }

  enabledWorkspacePaths(): string[] {
    return (
      this.db
        .prepare('SELECT dir_path FROM authorized_workspace WHERE enabled = 1')
        .all() as { dir_path: string }[]
    ).map((r) => r.dir_path)
  }

  addWorkspace(dirPath: string, alias: string): void {
    this.db
      .prepare(
        'INSERT INTO authorized_workspace (dir_path, alias, enabled, created_at) VALUES (?, ?, 1, ?) ' +
          'ON CONFLICT(dir_path) DO UPDATE SET alias = excluded.alias, enabled = 1',
      )
      .run(dirPath, alias, Date.now())
  }

  setWorkspaceEnabled(id: number, enabled: boolean): void {
    this.db
      .prepare('UPDATE authorized_workspace SET enabled = ? WHERE id = ?')
      .run(enabled ? 1 : 0, id)
  }

  listSessions(): SessionIndexRow[] {
    return this.db
      .prepare('SELECT * FROM local_session_index ORDER BY updated_at DESC')
      .all() as SessionIndexRow[]
  }

  upsertSession(row: {
    sessionId: string
    connectionMode: string
    title: string
    lastRunId: string
  }): void {
    const now = Date.now()
    this.db
      .prepare(
        'INSERT INTO local_session_index (session_id, connection_mode, title, last_run_id, created_at, updated_at) ' +
          'VALUES (?, ?, ?, ?, ?, ?) ' +
          'ON CONFLICT(session_id) DO UPDATE SET title = excluded.title, ' +
          'last_run_id = excluded.last_run_id, updated_at = excluded.updated_at',
      )
      .run(row.sessionId, row.connectionMode, row.title, row.lastRunId, now, now)
  }

  putSecret(key: string, cipherBase64: string): void {
    this.db
      .prepare(
        'INSERT INTO encrypted_secret (secret_key, cipher_base64, updated_at) VALUES (?, ?, ?) ' +
          'ON CONFLICT(secret_key) DO UPDATE SET cipher_base64 = excluded.cipher_base64, ' +
          'updated_at = excluded.updated_at',
      )
      .run(key, cipherBase64, Date.now())
  }

  getSecretCipher(key: string): string | null {
    const row = this.db
      .prepare('SELECT cipher_base64 FROM encrypted_secret WHERE secret_key = ?')
      .get(key) as { cipher_base64: string } | undefined
    return row ? row.cipher_base64 : null
  }

  hasSecret(key: string): boolean {
    return this.getSecretCipher(key) !== null
  }
}
