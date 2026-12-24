// Read-only interop check. Accept an already extracted export, never a live app database.
import assert from 'node:assert/strict'
import { lstatSync, readFileSync, realpathSync } from 'node:fs'
import { join } from 'node:path'
import { randomUUID } from 'node:crypto'

const utf8 = new TextDecoder('utf-8', { fatal: true })
const validId = value => typeof value === 'string' &&
    /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(value)
const number = value => Number.isSafeInteger(value) && value >= 0
const label = text => typeof text === 'string' && text.trim().length > 0
const key = name => name.normalize('NFC').toLowerCase()

function verify(condition, issue) {
    if (!condition) throw new Error(issue)
}

function fields(row, allowed) {
    verify(row && typeof row === 'object' && !Array.isArray(row) &&
        Object.keys(row).every(name => allowed.includes(name)), '结构不符合版本 1 约定')
}

function read(root, file, limit) {
    let current = root
    const parts = file.split('/')
    for (const [index, part] of parts.entries()) {
        verify(label(part) && !/[\\:*?"<>|\x00-\x1f]|[. ]$/.test(part), '目录名或文件名不可用')
        current = join(current, part)
        const entry = lstatSync(current)
        verify(index + 1 === parts.length ? entry.isFile() && entry.size <= limit : entry.isDirectory(),
            '资料缺失、超出读取上限或含链接')
    }
    return utf8.decode(readFileSync(current))
}

function check(data, content) {
    fields(data, ['format', 'version', 'libraryId', 'revision', 'folders', 'notes'])
    verify(data.format === 'leafnote.library' && data.version === 1, '产品或格式版本不匹配')
    verify(validId(data.libraryId) && number(data.revision), '缺少库标识或本地修订号')
    const ids = new Set()
    const paths = new Set()
    const unique = id => {
        verify(validId(id) && !ids.has(id), '记录标识不合法或重复')
        ids.add(id)
    }
    const verifyFile = (name, prefix, extension, limit) => {
        verify(typeof name === 'string' && name.startsWith(prefix) && name.endsWith(extension) &&
            !name.slice(prefix.length).includes('/') && !paths.has(key(name)), '文件引用重复或不在约定目录中')
        paths.add(key(name))
        content(name, limit)
    }
    verify(Array.isArray(data.folders) && Array.isArray(data.notes), '缺少笔记或分组')
    const folders = new Map()
    for (const group of data.folders) {
        fields(group, ['id', 'name'])
        unique(group.id)
        verify(label(group.name) && !group.name.includes('/'), '分组名称不可用')
        const dir = '笔记/' + group.name
        verify(!paths.has(key(dir)), '分组名称重复')
        paths.add(key(dir))
        folders.set(group.id, dir + '/')
    }
    for (const note of data.notes) {
        fields(note, ['id', 'title', 'folderId', 'modifiedAt', 'pinned', 'file'])
        unique(note.id)
        verify(label(note.title) && number(note.modifiedAt) && typeof note.pinned === 'boolean', '笔记属性不完整')
        const prefix = note.folderId === null ? '笔记/' : folders.get(note.folderId)
        verify(prefix, '笔记指向不存在的分组')
        verifyFile(note.file, prefix, '.md', 2 * 1024 * 1024)
    }
    return [data.folders.length, data.notes.length]
}
function sample(common) {
    const folder = { id: randomUUID(), name: '计划' }
    const item = { id: randomUUID(), folderId: folder.id, modifiedAt: 1, pinned: true,
        title: '安排', file: '笔记/计划/安排.md' }
    const data = { ...common, folders: [folder], notes: [item] }
    const bad = [
        { ...data, folders: [] },
        { ...data, notes: [item, item] },
        { ...data, notes: [item, { ...item, id: randomUUID() }] },
        { ...data, notes: [{ ...item, file: '笔记/计划/../安排.md' }] },
        { ...data, notes: [{ ...item, body: '应从 Markdown 读取' }] },
    ]
    return [data, bad]
}

const target = process.argv[2]
if (target === '--self-test') {
    const [data, bad] = sample({ format: 'leafnote.library', version: 1, libraryId: randomUUID(), revision: 1 })
    assert.deepEqual(check(data, () => {}), [1, 1])
    for (const invalid of [...bad, { ...data, version: 2 }, { ...data, libraryId: 1 }])
        assert.throws(() => check(invalid, () => {}))
    console.log('leafnote.library v1 checks passed')
} else if (!target || process.argv.length !== 3) {
    console.error('用法  node scripts/check/library.mjs <解压后的目录>')
    process.exitCode = 1
} else {
    try {
        const root = realpathSync(target)
        const data = JSON.parse(read(root, 'library.json', 32 * 1024 * 1024))
        const [a, b] = check(data, (file, limit) => read(root, file, limit))
        console.log('leafnote.library v1 · 结构与引用检查通过', a, '个分组', b, '篇笔记')
    } catch (error) {
        // Don't print the user's filenames, note text, lyrics, or library identifiers.
        console.error(error.code || error instanceof SyntaxError ? '无法读取资料，请检查路径和 UTF-8 编码' : error.message)
        process.exitCode = 1
    }
}
