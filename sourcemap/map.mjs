import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { resolve, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import assert from 'node:assert/strict'

const root = fileURLToPath(new URL('../', import.meta.url))
const get = file => readFileSync(join(root, file), 'utf8').replace(/\r\n/g, '\n')
const project = JSON.parse(get('sourcemap/project.json'))
const selection = process.argv[2] || 'check'
assert(['check', 'update', 'list'].includes(selection), 'Usage: node sourcemap/map.mjs check|update|list')
const sources = []

function walk(path) {
    const entries = readdirSync(join(root, path), { withFileTypes: true })
    for (const e of entries) {
        assert(!e.isSymbolicLink(), 'Do not map symbolic links · ' + path + '/' + e.name)
        const rel = path + '/' + e.name
        if (e.isDirectory()) walk(rel)
        else if (/\.(kt|swift|ets|cpp|h|mjs|ps1)$/.test(e.name)) sources.push(rel)
    }
}
for (const path of project.trees) walk(path)
for (const group of project.groups) group.paths = []
for (const file of [...sources, ...project.entries].sort()) {
    assert(!file.includes('..') && existsSync(resolve(root, file)), 'Missing ' + file)
    const owner = project.groups.filter(g => g.prefixes.some(p => file.startsWith(p)))
    assert(owner.length === 1, 'Review ownership of ' + file)
    owner[0].paths.push(file)
}
const gradle = get('androidApp/build.gradle.kts')
assert(gradle.includes('applicationId = "' + project.id + '"'))
assert(gradle.includes('applicationIdSuffix = ".dev"'))
assert(get('ios/project.yml').includes(project.id))
assert(get('harmony/AppScope/app.json5').includes(project.id))
assert.match(get('scripts/signing/android.sha256').trim(), /^[a-f0-9]{64}$/)
assert(project.groups.every(group => group.paths.length > 0))

const lines = [
    '# ' + project.title + '手机端源码地图', '',
    '[仓库首页](../README.md) · [构建与验收](../docs/build.md) · [插件开发](../docs/plugins.md)', '',
    '在仓库根目录执行 \x60node sourcemap/map.mjs check\x60 检查文件归属和应用标识。新增模块时先在 [project.json](project.json) 指定目录，再用 \x60node sourcemap/map.mjs update\x60 更新本页。', '',
    '| 模块 | 职责 | 文件数 |', '| --- | --- | ---: |',
    ...project.groups.map(g => '| [' + g.name + '](#' + g.name + ') | ' + g.summary + ' | ' + g.paths.length + ' |'), ''
]
for (const g of project.groups) {
    lines.push('## ' + g.name, '', g.summary, '')
    for (const file of g.paths) lines.push('- [' + file + '](../' + file + ')')
    lines.push('')
}
const body = lines.join('\n')
if (selection === 'list') console.log(body)
else {
    if (selection === 'update') writeFileSync(join(root, 'sourcemap/INDEX.md'), body)
    assert.equal(get('sourcemap/INDEX.md') === body, true, 'Run node sourcemap/map.mjs update')
    console.log(project.name, '·', sources.length + project.entries.length, 'files ·', project.groups.length, 'groups')
}
