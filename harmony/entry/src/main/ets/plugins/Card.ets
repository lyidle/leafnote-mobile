import { LengthMetrics } from '@kit.ArkUI'
import { Plugin } from './Catalog'
import { Action } from '../common/Controls'

@Component
export struct PluginCard {
  @StorageProp('uiFont') uiFont: string = ''
  @StorageProp('reduceMotion') reduce: boolean = false
  item: Plugin = new Plugin('')
  manage: boolean = false
  change: (op: string) => void = () => {}
  @State preview: boolean = false

  build() {
    Column({ space: 10 }) {
      Row() {
        Text(this.item.name).fontFamily(this.uiFont).fontWeight(FontWeight.Bold).fontSize(18).fontColor($r('app.color.ink')).layoutWeight(1)
        if (this.manage) {
          Toggle({ type: ToggleType.Switch, isOn: this.item.enabled })
            .selectedColor($r('app.color.primary')).accessibilityText('启用' + this.item.name)
            .onChange((value: boolean) => {
              if (value !== this.item.enabled) {
                this.change('toggle')
              }
            })
        }
      }
      Text(this.item.author + ' · v' + this.item.version + (this.item.local ? ' · 本地' : ' · 社区')).fontFamily(this.uiFont)
        .fontColor($r('app.color.sub')).fontSize(13)
      Text(this.item.summary).fontFamily(this.uiFont).fontSize(15).fontColor($r('app.color.ink')).lineHeight(23)
      if (this.item.conflict) {
        Text('来源或作者不同，请先到「已安装」移除旧版。').fontFamily(this.uiFont).fontSize(14).fontColor($r('app.color.sub'))
      }
      if (this.preview) {
        Text(this.item.content.replace(/\\n/g, '\n')).fontFamily(this.uiFont).fontSize(14).fontColor($r('app.color.sub'))
          .width('100%').padding(12).borderRadius(12).backgroundColor($r('app.color.paper'))
          .transition(TransitionEffect.OPACITY)
      }
      Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(8), cross: LengthMetrics.vp(6) } }) {
        Action({ text: this.preview ? '收起' : '预览', tap: () => {
          this.getUIContext().animateTo({ duration: this.reduce ? 0 : 160 }, () => this.preview = !this.preview)
        } })
        if (this.item.conflict) {
          Action({ text: '查看旧版', tap: () => this.change('manage') })
        } else if (!this.item.installed || this.item.update) {
          Action({ text: this.item.installed ? '更新' : '订阅', primary: true, tap: () => this.change('subscribe') })
        } else if (!this.manage) {
          Text('已订阅').fontFamily(this.uiFont).fontSize(14).height(40).fontColor($r('app.color.sub'))
        }
        if (this.manage && this.item.enabled) {
          Action({ text: '用模板新建', primary: true, tap: () => this.change('apply') })
        }
        if (this.manage) {
          Action({ text: '移除', danger: true, tap: () => this.change('remove') })
        }
      }
    }.alignItems(HorizontalAlign.Start).padding(16).borderRadius(16).backgroundColor($r('app.color.surface'))
  }
}
