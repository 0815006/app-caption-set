// 以 Electron 的 Node 模式运行 Vitest：保证 better-sqlite3 Electron ABI 一致
import { spawnSync } from 'node:child_process'
import { createRequire } from 'node:module'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const require = createRequire(import.meta.url)
const electronPath = require('electron')
const vitestEntry = resolve(root, 'node_modules/vitest/vitest.mjs')

const result = spawnSync(electronPath, [vitestEntry, 'run', ...process.argv.slice(2)], {
  cwd: root,
  stdio: 'inherit',
  env: { ...process.env, ELECTRON_RUN_AS_NODE: '1' },
})
process.exit(result.status ?? 1)
