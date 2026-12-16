import { defineConfig } from 'vitest/config'

// 主进程测试依赖 Electron ABI 的 better-sqlite3：
// 统一以 ELECTRON_RUN_AS_NODE=1 electron.exe node_modules/vitest/vitest.mjs run 执行
export default defineConfig({
  test: {
    include: ['tests/**/*.test.ts'],
    environment: 'node',
    testTimeout: 30000,
  },
})
