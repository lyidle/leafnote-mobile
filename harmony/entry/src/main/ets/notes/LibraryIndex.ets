import { util } from '@kit.ArkTS'
import { atomicWrite, readOptional } from '../common/Files'

const LIMIT: number = 16 * 1024 * 1024

export function uuid(): string {
  return util.generateRandomUUID(true).toLowerCase()
}

export class Note {
  id: string = ''
  title: string = ''
  excerpt: string = ''
  pinned: boolean = false
  trash: boolean = false
  modifiedAt: number = 0
  groupId: string = ''
  deletionId: string = ''
  alternate: boolean = false
}

class PreviousNote extends Note {
  modified: number = 0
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

export function commit(path: string, catalog: LibraryIndex): void {
  const data = JSON.stringify(catalog)
  if (new util.TextEncoder().encodeInto(data).byteLength > LIMIT) {
    throw new Error('笔记索引已满')
  }
  atomicWrite(path, data)
}

export function loadIndex(path: string): LibraryIndex {
  const data = readOptional(path, LIMIT)
  if (!data) {
    return new LibraryIndex()
  }
  if (!data.trimStart().startsWith('[')) {
    return JSON.parse(data) as LibraryIndex
  }
  // Upgrade only the metadata. The original UUID still resolves to the same file.
  const catalog = new LibraryIndex()
  const previous = JSON.parse(data) as PreviousNote[]
  for (const old of previous) {
    const note = new Note()
    note.id = old.id
    note.title = old.title
    note.excerpt = old.excerpt
    note.pinned = old.pinned
    note.trash = old.trash
    note.modifiedAt = old.modified
    note.deletionId = old.trash ? uuid() : ''
    catalog.notes.push(note)
  }
  commit(path, catalog)
  return catalog
}

export const ALL = 'all'
export const TRASH = 'trash'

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
  const trash = new Category(TRASH, '回收站')
  const rows: Category[] = [all, unfiled]
  const byId = new Map<string, Category>()
  for (const group of catalog.groups) {
    const row = new Category(group.id, group.name)
    rows.push(row)
    byId.set(group.id, row)
  }
  for (const note of catalog.notes) {
    if (note.trash) {
      trash.count++
    } else {
      all.count++
      const row = byId.get(note.groupId) ?? unfiled
      row.count++
    }
  }
  rows.push(trash)
  return rows
}
