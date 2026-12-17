// 演示商品图以 base64 文本形式随仓库分发，构建/启动前解码为 jpg 静态资源。
import { readdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const dir = join(dirname(fileURLToPath(import.meta.url)), '..', 'public', 'demo-images')
if (existsSync(dir)) {
  for (const name of readdirSync(dir)) {
    if (!name.endsWith('.jpg.b64')) continue
    const jpg = join(dir, name.slice(0, -4))
    writeFileSync(jpg, Buffer.from(readFileSync(join(dir, name), 'utf8').trim(), 'base64'))
  }
}
