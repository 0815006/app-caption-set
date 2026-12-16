/** better-sqlite3 连接：强制 WAL / busy_timeout=5000 / foreign_keys=ON。 */
import Database from 'better-sqlite3'

export type CaptionDatabase = Database.Database

export function openDatabase(dbPath: string): CaptionDatabase {
  const db = new Database(dbPath)
  db.pragma('journal_mode = WAL')
  db.pragma('busy_timeout = 5000')
  db.pragma('foreign_keys = ON')
  return db
}
