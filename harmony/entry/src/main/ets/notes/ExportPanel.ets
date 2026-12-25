import { common } from '@kit.AbilityKit'
import { Action } from '../common/Controls'
import { SaveArchive } from '../common/SaveArchive'
import { exportLibrary } from './ExportLibrary'

@Component
export struct ExportPanel {
  @StorageProp('uiFont') uiFont: string = ''
  @Link @Watch('stop') cancelling: boolean
  complete: (message: string) => void = () => {}
  private job = new SaveArchive()
  private visible: boolean = false

  aboutToAppear(): void {
    this.visible = true
    this.save()
  }

  aboutToDisappear(): void {
    this.visible = false
    this.job.cancel()
  }

  private stop(): void {
    if (this.cancelling) {
      this.job.cancel()
    }
  }

  private async save(): Promise<void> {
    const context = this.getUIContext().getHostContext() as common.UIAbilityContext
    let message = ''
    try {
      const count = await this.job.save(context, '墨页笔记.zip', exportLibrary)
      message = count < 0 ? '已取消导出' : '已导出 ' + count + ' 篇 Markdown 笔记'
    } catch (e) {
      message = this.job.failure
    }
    if (this.visible) {
      this.complete(message)
    }
  }

  build() {
    Column() {
      Column({ space: 12 }) {
        LoadingProgress().width(32).height(32).color($r('app.color.primary'))
        Text(this.cancelling ? '正在取消…' : '正在导出笔记库…')
          .fontFamily(this.uiFont).fontSize(16).fontColor($r('app.color.ink'))
        Action({ text: '取消导出', tap: () => this.cancelling = true }).enabled(!this.cancelling).defaultFocus(true)
      }.padding(20).borderRadius(16).backgroundColor($r('app.color.paper'))
    }.width('100%').height('100%').justifyContent(FlexAlign.Center)
      .backgroundColor('#60000000').onClick(() => {})
  }
}
