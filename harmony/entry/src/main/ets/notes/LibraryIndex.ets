import { util } from '@kit.ArkTS'
import { fileIo as fs } from '@kit.CoreFileKit'
import { atomicWrite, read } from '../common/Files'
import { commitLibrary } from '../common/LibraryVersion'

const LIMIT: number = 16 * 1024 * 1024

export function uuid(): string {
  return util.generateRandomUUID(true).toLowerCase()
}

export class Note {
  id: string = ''
  title: string = ''
  excerpt: string = ''
  pinned: boolean = false
  modifiedAt: number = 0
  groupId: string = ''
  alternate: boolean = false
}

export class NoteGroup {
  id: string = uuid()
  name: string = ''
  modifiedAt: number = Date.now()
}

export class Deletion {
  id: string = uuid()
  kind: string
  targetId: string
  modifiedAt: number

  constructor(kind: string, targetId: string, previous: number) {
    this.kind = kind
    this.targetId = targetId
    this.modifiedAt = Math.max(Date.now(), previous + 1)
  }
}

export class LibraryIndex {
  notes: Note[] = []
  groups: NoteGroup[] = []
  deletions: Deletion[] = []
  pendingPurges: string[] = []
}

export function commit(path: string, catalog: LibraryIndex, changed: boolean = true): void {
  const data = JSON.stringify(catalog)
  if (new util.TextEncoder().encodeInto(data).byteLength > LIMIT) {
    throw new Error('笔记索引已满')
  }
  if (changed) {
    commitLibrary(path, data)
  } else {
    atomicWrite(path, data)
  }
}

export function loadIndex(path: string): LibraryIndex {
  if (!fs.accessSync(path)) {
    return new LibraryIndex()
  }
  const catalog = JSON.parse(read(path, LIMIT)) as LibraryIndex
  if (!Array.isArray(catalog.notes) || !Array.isArray(catalog.groups) ||
    !Array.isArray(catalog.deletions) || !Array.isArray(catalog.pendingPurges)) {
    throw new Error('笔记索引无效')
  }
  if (catalog.notes.some((row: Note) => (row as PreviousNote).trash !== undefined)) {
    upgrade(path, catalog)
  }
  return catalog
}

class PreviousNote extends Note {
  trash: boolean = false
  deletionId: string = ''
}

// Rewrite the previous index once, without touching either body slot until commit succeeds.
function upgrade(path: string, catalog: LibraryIndex): void {
  const active: Note[] = []
  const seen = new Set<string>()
  for (const row of catalog.notes) {
    const old = row as PreviousNote
    if (typeof old.trash !== 'boolean' || !validId(old.id) || seen.has(old.id.toLowerCase()) ||
      !Number.isFinite(old.modifiedAt) || typeof old.alternate !== 'boolean') {
      throw new Error('笔记索引无效')
    }
    seen.add(old.id.toLowerCase())
    if (old.trash) {
      if (!validId(old.deletionId)) {
        throw new Error('删除记录无效')
      }
      const event = new Deletion('note', old.id, old.modifiedAt)
      event.id = old.deletionId
      catalog.deletions.push(event)
      catalog.pendingPurges.push(old.id)
      continue
    }
    const note = new Note()
    note.id = old.id
    note.title = old.title
    note.excerpt = old.excerpt
    note.pinned = old.pinned
    note.modifiedAt = old.modifiedAt
    note.groupId = old.groupId
    note.alternate = old.alternate
    active.push(note)
  }
  catalog.notes = active
  commit(path, catalog)
}

export function validId(id: string): boolean {
  return typeof id === 'string' && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)
}

export const NOTE_LIMIT: number = 2 * 1024 * 1024

export function notePath(root: string, id: string, alternate: boolean): string {
  if (!validId(id) || typeof alternate !== 'boolean') {
    throw new Error('无效笔记')
  }
  return root + '/' + id + (alternate ? '.alt.md' : '.md')
}

export enum NoteOrder {
  Latest,
  Title,
  Oldest
}

export const ALL = 'all'

export class Category {
  id: string
  name: string
  count: number = 0

  constructor(id: string, name: string) {
    this.id = id
    this.name = name
  }
}

export function categories(catalog: LibraryIndex): Category[] {
  const all = new Category(ALL, '全部笔记')
  const unfiled = new Category('', '未分类')
  const rows: Category[] = [all, unfiled]
  const byId = new Map<string, Category>()
  for (const group of catalog.groups) {
    const row = new Category(group.id, group.name)
    rows.push(row)
    byId.set(group.id, row)
  }
  for (const note of catalog.notes) {
    all.count++
    const row = byId.get(note.groupId) ?? unfiled
    row.count++
  }
  return rows
}
