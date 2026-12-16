-- V1: 客户端 caption_db.sqlite 初始表（时间统一 UTC 毫秒时间戳 INTEGER）
CREATE TABLE client_preference (
    pref_key        TEXT PRIMARY KEY,
    pref_value_json TEXT NOT NULL DEFAULT '{}',
    updated_at      INTEGER NOT NULL
);

CREATE TABLE authorized_workspace (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    dir_path   TEXT NOT NULL UNIQUE,
    alias      TEXT NOT NULL DEFAULT '',
    enabled    INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL
);

CREATE TABLE local_session_index (
    session_id      TEXT PRIMARY KEY,
    connection_mode TEXT NOT NULL DEFAULT 'local',
    title           TEXT NOT NULL DEFAULT '',
    last_run_id     TEXT NOT NULL DEFAULT '',
    created_at      INTEGER NOT NULL,
    updated_at      INTEGER NOT NULL
);
CREATE INDEX idx_local_session_index_updated_at ON local_session_index (updated_at);

CREATE TABLE encrypted_secret (
    secret_key    TEXT PRIMARY KEY,
    cipher_base64 TEXT NOT NULL,
    updated_at    INTEGER NOT NULL
);
