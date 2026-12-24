import { common } from '@kit.AbilityKit'
import { Rows } from '../common/Rows'
import { EmptyState } from '../common/Controls'
import { choose, read } from '../common/Files'
import { interfaceStore, saveOption } from '../common/Preferences'
import { ALL, TRASH, categories, Category, Note } from '../notes/LibraryIndex'
import { Notebook, NOTE_LIMIT } from '../notes/Notebook'
import { SelectionBar } from '../notes/SelectionBar'
import { NoteCard } from '../notes/NoteCard'
import { GroupPanel } from '../notes/GroupPanel'

@Entry
@Component
struct Index {
  @StorageProp('uiFont') uiFont: string = ''
  @StorageProp('reduceMotion') reduce: boolean = false
  private context = this.getUIContext().getHostContext() as common.UIAbilityContext
  private library = new Notebook(this.context.filesDir)
  private rows = new Rows<Note>()
  @State count: number = 0
  @State query: string = ''
  @State scope: string = ALL
  @State heading: string = '全部笔记'
  @State items: Category[] = []
  @State panel: boolean = false
  @State moving: boolean = false
  private moveTargets: string[] = []
  @State selecting: boolean = false
  @State selected: Set<string> = new Set<string>()
  @State current: string = ALL
  @State cards: boolean = true
  @State narrow: boolean = false
  @State byTitle: boolean = false
  @State searching: boolean = false
  private pending: number = -1
  private revision: number = 0

  aboutToAppear(): void {
    const prefs = interfaceStore(this.context)
    this.cards = prefs.getSync('cards', true) as boolean
    this.byTitle = prefs.getSync('byTitle', false) as boolean
  }

  onPageShow(): void {
    const template = AppStorage.get<string>('pluginResult')
    if (template) {
      AppStorage.delete('pluginResult')
      this.create(template)
    }
    this.refresh()
  }

  onPageHide(): void {
    this.cancelSearch()
  }

  onBackPress(): boolean {
    if (this.panel) {
      this.panel = false
      return true
    }
    if (this.selecting) {
      this.endSelection()
      return true
    }
    return false
  }

  private cancelSearch(): void {
    clearTimeout(this.pending)
    this.revision++
  }

  private toast(message: string): void {
    this.getUIContext().getPromptAction().showToast({ message: message })
  }

  private async refresh(): Promise<void> {
    this.cancelSearch()
    this.endSelection()
    const revision = this.revision
    try {
      const catalog = this.library.catalog()
      this.items = categories(catalog)
      this.heading = this.items.find((item: Category) => item.id === this.scope)?.name ?? '全部笔记'
      this.searching = this.query.trim().length > 0
      const results = await this.library.list(catalog, this.query, this.scope, this.byTitle,
        () => revision !== this.revision)
      if (revision === this.revision) {
        this.rows.replace(results)
        this.count = results.length
      }
    } catch (e) {
      if (revision === this.revision) {
        this.rows.replace([])
        this.count = 0
        this.toast('笔记读取失败')
      }
    } finally {
      if (revision === this.revision) {
        this.searching = false
      }
    }
  }

  private create(text: string): void {
    try {
      const groupId = this.scope === ALL || this.scope === TRASH ? '' : this.scope
      const id = this.library.save('', text, groupId)
      if (this.scope === TRASH) {
        this.scope = ALL
      }
      this.query = ''
      this.open(id)
    } catch (e) {
      this.toast('无法保存，请检查空间和文件大小')
    }
  }

  private async importNote(): Promise<void> {
    try {
      const path = await choose(this.context, 'Markdown|.md,.markdown,.txt')
      if (path) {
        this.create(read(path, NOTE_LIMIT))
      }
    } catch (e) {
      this.toast('请选择 2 MiB 以内的 UTF-8 笔记')
    }
  }

  private open(id: string): void {
    this.getUIContext().getRouter().pushUrl({ url: 'pages/Editor', params: { id: id } })
  }

  private beginSelection(id: string = ''): void {
    if (this.searching || !this.count) {
      return
    }
    this.selected = new Set<string>(id ? [id] : [])
    this.getUIContext().animateTo({ duration: this.reduce ? 0 : 150 }, () => this.selecting = true)
  }

  private endSelection(): void {
    if (this.selecting) {
      this.selected.clear()
      this.getUIContext().animateTo({ duration: this.reduce ? 0 : 150 }, () => this.selecting = false)
    }
  }

  private tap(row: Note): void {
    if (this.selecting) {
      if (this.selected.has(row.id)) {
        this.selected.delete(row.id)
      } else {
        this.selected.add(row.id)
      }
    } else if (row.trash) {
      this.beginSelection(row.id)
    } else {
      this.open(row.id)
    }
  }

  private toggleAll(): void {
    const next = new Set<string>()
    if (this.selected.size !== this.count) {
      for (let i = 0; i < this.rows.totalCount(); i++) {
        next.add(this.rows.getData(i).id)
      }
    }
    this.selected = next
  }

  private update(ids: string[], op: string, groupId: string = ''): void {
    if (!ids.length || this.searching) {
      return
    }
    try {
      if (op === 'duplicate') {
        this.library.duplicate(ids[0])
        this.toast('已创建副本')
      } else {
        this.library.update(ids, op, groupId)
      }
      this.refresh()
    } catch (e) {
      this.toast('操作未完成，请检查笔记状态和剩余空间')
    }
  }

  private confirmRemoval(ids: string[], title: string = ''): void {
    if (!ids.length || this.searching) {
      return
    }
    const revision = this.revision
    const purge = this.scope === TRASH
    const subject = title ? '「' + title + '」' : ids.length + ' 篇笔记'
    this.getUIContext().showAlertDialog({
      title: purge ? '永久删除' + subject + '？' : '将' + subject + '移到回收站？',
      message: purge ? '删除后无法恢复。' : '可在回收站中恢复。',
      primaryButton: { value: '取消', action: () => {} },
      secondaryButton: { value: purge ? '永久删除' : '移到回收站', action: () => {
        if (this.revision === revision) {
          this.update(ids, purge ? 'delete' : 'trash')
        }
      } }
    })
  }

  private actions(row: Note): MenuElement[] {
    const ids: string[] = [row.id]
    const select: MenuElement = { value: '多选', action: () => this.beginSelection(row.id) }
    if (!row.trash) {
      return [
        select,
        { value: row.pinned ? '取消置顶' : '置顶', action: () => this.update(ids, 'pin') },
        { value: '创建副本', action: () => this.update(ids, 'duplicate') },
        { value: '移到分组', action: () => this.showGroups(ids, row.groupId) },
        { value: '移到回收站', action: () => this.confirmRemoval(ids, row.title) }
      ]
    }
    return [
      select,
      { value: '恢复', action: () => this.update(ids, 'restore') },
      { value: '永久删除', action: () => this.confirmRemoval(ids, row.title) }
    ]
  }

  private showGroups(ids: string[], current: string): void {
    this.moveTargets = ids
    this.moving = ids.length > 0
    this.current = current
    this.panel = true
  }

  private select(id: string): void {
    this.panel = false
    if (this.moving) {
      if (this.current !== id) {
        this.update(this.moveTargets, 'move', id)
      }
    } else {
      this.scope = id
      this.query = ''
      this.refresh()
    }
  }

  private saveGroup(id: string, name: string): boolean {
    try {
      const key = this.library.saveGroup(id, name)
      if (id) {
        this.refresh()
      } else {
        this.select(key)
      }
      return true
    } catch (e) {
      this.toast((e as Error).message || '分组保存失败')
      return false
    }
  }

  private removeGroup(id: string): void {
    try {
      this.library.removeGroup(id)
      if (this.scope === id) {
        this.select('')
      } else {
        this.refresh()
      }
    } catch (e) {
      this.toast('分组删除失败')
    }
  }

  private sort(byTitle: boolean): void {
    this.byTitle = byTitle
    saveOption(this.context, 'byTitle', byTitle).catch(() => this.toast('排序偏好保存失败'))
    this.refresh()
  }

  private more(byTitle: boolean, selectable: boolean): MenuElement[] {
    const menu: MenuElement[] = [
      { value: (byTitle ? '' : '✓ ') + '按修改日期排序', action: () => this.sort(false) },
      { value: (byTitle ? '✓ ' : '') + '按标题排序', action: () => this.sort(true) },
      { value: '导入文件', action: () => this.importNote() },
      { value: '插件模板', action: () => this.getUIContext().getRouter().pushUrl({ url: 'pages/Plugins' }) },
      { value: '设置', action: () => this.getUIContext().getRouter().pushUrl({ url: 'pages/Settings' }) }
    ]
    if (selectable) {
      menu.unshift({ value: '多选', action: () => this.beginSelection() })
    }
    return menu
  }

  @Builder
  groups() {
    GroupPanel({ items: this.items, current: this.current, moving: this.moving,
      choose: (id: string) => this.select(id), remove: (id: string) => this.removeGroup(id),
      save: (id: string, name: string) => this.saveGroup(id, name), close: () => this.panel = false })
  }

  @Builder
  header() {
    Row({ space: 6 }) {
      Row({ space: 6 }) {
        Text(this.heading).fontFamily(this.uiFont).fontWeight(FontWeight.Bold).fontColor($r('app.color.ink'))
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).fontSize(30).flexShrink(1)
        Text('⌄').fontSize(22).fontColor($r('app.color.sub'))
      }.layoutWeight(1).height(54).focusable(true).accessibilityGroup(true).accessibilityDescription('打开笔记分组')
        .onClick(() => this.showGroups([], this.scope))
      Button(this.cards ? '列表' : '卡片').fontFamily(this.uiFont).fontSize(14).fontColor($r('app.color.primary'))
        .backgroundColor(Color.Transparent).height(44).padding({ left: 6, right: 6 })
        .onClick(() => {
          this.getUIContext().animateTo({ duration: this.reduce ? 0 : 180 }, () => this.cards = !this.cards)
          saveOption(this.context, 'cards', this.cards).catch(() => this.toast('视图偏好保存失败'))
        })
      Button('···').width(44).height(44).fontColor($r('app.color.ink')).backgroundColor($r('app.color.surface'))
        .accessibilityText('更多').bindMenu(this.more(this.byTitle, !this.searching && this.count > 0))
    }.width('100%')
  }

  build() {
    Stack({ alignContent: Alignment.BottomEnd }) {
      Column({ space: 12 }) {
        if (this.selecting) {
          SelectionBar({
            total: this.count, count: this.selected.size, trash: this.scope === TRASH,
            cancel: () => this.endSelection(), toggleAll: () => this.toggleAll(),
            organize: () => {
              const ids = Array.from(this.selected)
              if (this.scope === TRASH) {
                this.update(ids, 'restore')
              } else if (ids.length) {
                this.showGroups(ids, ALL)
              }
            },
            remove: () => this.confirmRemoval(Array.from(this.selected))
          }).transition(TransitionEffect.OPACITY)
        } else {
          this.header()
          Search({ value: this.query, placeholder: '搜索标题或正文' })
            .textFont({ family: this.uiFont }).placeholderFont({ family: this.uiFont }).width('100%').height(44)
            .backgroundColor($r('app.color.surface'))
            .onChange((query: string) => {
              if (this.selecting || this.query === query) {
                return
              }
              this.query = query
              this.cancelSearch()
              this.searching = true
              this.pending = setTimeout(() => this.refresh(), 160)
            })
        }
        if (this.searching) {
          LoadingProgress().width(32).height(32).color($r('app.color.primary'))
        } else if (this.count === 0) {
          EmptyState({ title: this.query ? '没有搜索结果' : this.scope === TRASH ? '回收站为空' : '写下第一篇笔记',
            hint: this.query ? '试试其他关键词。' : this.scope === TRASH ? '删除的笔记会显示在这里。' : '点右下角加号，或从更多菜单导入文件。' })
        } else {
          List({ space: 10 }) {
            LazyForEach(this.rows, (row: Note) => {
              ListItem() {
                NoteCard({ note: row, cards: this.cards, actions: this.actions(row),
                  selecting: this.selecting, checked: this.selected.has(row.id), open: () => this.tap(row) })
              }
            }, (row: Note) => row.id + ':' + row.modifiedAt)
          }.lanes(this.cards && !this.narrow ? 2 : 1, 10).layoutWeight(1).width('100%')
            .contentEndOffset(this.scope === TRASH ? 16 : 92)
        }
      }.padding({ left: 16, right: 16, top: 12 }).width('100%').height('100%')
      if (this.scope !== TRASH && !this.selecting) {
        Button('+', { type: ButtonType.Circle }).fontSize(32).width(60).height(60).margin(20)
          .fontColor($r('app.color.on_primary')).backgroundColor($r('app.color.primary'))
          .accessibilityText('新建笔记').onClick(() => this.create(''))
      }
    }.width('100%').height('100%').backgroundColor($r('app.color.paper'))
      .bindSheet($$this.panel, this.groups(), { height: SheetSize.LARGE, showClose: false })
      .onAreaChange((_, area) => this.narrow = Number(area.width) < 316)
  }
}
