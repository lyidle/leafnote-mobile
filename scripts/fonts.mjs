// Android, iOS and ArkUI all ship the same two complete Brotli streams.
import assert from 'node:assert/strict'
import { createHash } from 'node:crypto'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { brotliCompressSync, brotliDecompressSync, constants } from 'node:zlib'

const input = new URL('../fonts/', import.meta.url)
const raw = new URL('../harmony/entry/src/main/resources/rawfile/', import.meta.url)
const faces = [
    ['LXGWWenKai-Regular', 'ttf', 23, 25_928_940, '2d73eea94ad808999d90c0000c239a84a33b09d4bc6ab6c5b8bbf1eda8a7fc8b'],
    ['MochiMono-Regular', 'otf', 22, 8_811_632, 'c6d63a03f8b69516ee43544354e96cd364fb19223ff102c73c37225152351826'],
]
const [, , mode, dir] = process.argv
assert(!mode || mode === '--harmony' || (mode === '--pack' && dir),
    'Usage: node scripts/fonts.mjs [--harmony | --pack folder]')
const sha = buf => createHash('sha256').update(buf).digest('hex')
if (mode === '--harmony') mkdirSync(raw, { recursive: true })
for (const [name, ext, lgwin, size, digest] of faces) {
    const target = new URL(name + '.br', input)
    const filename = name + '.' + ext
    if (mode === '--pack') {
        const source = readFileSync(join(dir, filename))
        assert.equal(sha(source), digest, filename)
        const data = brotliCompressSync(source, { params: {
            [constants.BROTLI_PARAM_QUALITY]: 11,
            [constants.BROTLI_PARAM_LGWIN]: lgwin,
            [constants.BROTLI_PARAM_SIZE_HINT]: size,
        } })
        assert.equal(sha(brotliDecompressSync(data)), digest)
        writeFileSync(target, data)
    }
    const bytes = brotliDecompressSync(readFileSync(target), { maxOutputLength: size })
    assert.equal(bytes.length, size)
    assert.equal(sha(bytes), digest, filename)
    if (mode === '--harmony') writeFileSync(new URL(name + '.br', raw), readFileSync(target))
    console.log(filename, 'SHA-256 OK')
}
for (const file of ['OFL-LXGW.txt', 'OFL.txt']) {
    const bytes = readFileSync(new URL(file, input))
    assert(bytes.toString().includes('SIL OPEN FONT LICENSE'), file)
    if (mode === '--harmony') writeFileSync(new URL(file, raw), bytes)
}
