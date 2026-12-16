/** 绑定 127.0.0.1:0 由系统分配空闲端口。 */
import { createServer } from 'node:net'

export function findFreePort(): Promise<number> {
  return new Promise((resolvePort, reject) => {
    const server = createServer()
    server.unref()
    server.on('error', reject)
    server.listen(0, '127.0.0.1', () => {
      const address = server.address()
      if (address === null || typeof address === 'string') {
        server.close(() => reject(new Error('无法获取端口')))
        return
      }
      const port = address.port
      server.close(() => resolvePort(port))
    })
  })
}
