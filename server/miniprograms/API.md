# 小程序 Web → Native API

小程序是托管在 `/api/miniprograms/<id>/` 下的静态 Web 前端。每个目录包含 `manifest.json` 与 `index.html`，由 Android 端「小程序」页读取并加载。

## 接入方式

```html
<script src="/api/miniprograms/_sdk/bridge.js"></script>
<script>
  GiftMiniProgram.setNavigationBarTitle('我的小程序');
  GiftMiniProgram.showToast({ title: '你好', icon: 'success' });
</script>
```

所有方法返回 `Promise`，成功时 resolve 结果对象，失败时 reject `Error`。底层仅通过 `window.GiftNative.call(method, argsJson, callbackId)` 与原生通信。

## 生命周期与事件

`GiftMiniProgram.on(event, handler)` / `off(event, handler)`

| 事件 | 载荷 | 说明 |
| --- | --- | --- |
| `ready` | `{ id, entry, theme }` | WebView 页面加载完成，`theme` 为当前宿主主题 |
| `show` / `hide` | `{}` | 页面进入前台 / 离开前台 |
| `back` | `{}` | 系统返回键；配合 `setBackIntercept` 阻止默认返回 |
| `tabBarTap` | `{ index, text }` | 原生底栏点击 |
| `pullToRefresh` | `{}` | 下拉刷新触发，需调用 `stopPullToRefresh()` |
| `themeChange` | `{ theme: 'light'\|'dark' }` | 主题切换 |
| `layoutChange` | `insets` | 安全区域 / 布局变化 |
| `menuTap` | `{ text }` | 标题栏右侧文字按钮点击 |
| `glassComponentTap` | `{ id, type, action? }` | 原生玻璃组件点击（`fab`/`toolbar` 可带 `action`） |
| `glassComponentChange` | `{ id, type, index?, text?, checked?, value? }` | 原生玻璃组件选中值变化 |
| `glassComponentInput` | `{ id, type, text }` | 原生玻璃搜索框输入 |

## 原生组件

| API | 说明 |
| --- | --- |
| `setNavigationBar({ title, visible, showBackButton, rightText, backgroundColor, titleColor })` | 配置原生玻璃标题栏：紧凑居中标题、渐进模糊玻璃带，右侧为关闭 × 按钮（`showBackButton` 控制其显隐） |
| `setNavigationBarTitle(title)` / `showNavigationBar()` / `hideNavigationBar()` | 标题栏快捷操作 |
| `showToast({ title, icon, duration })` / `hideToast()` | 原生 Toast，`icon` 支持 `success`/`error`/`loading`/`none` |
| `showLoading({ title })` / `hideLoading()` | 原生加载遮罩 |
| `showDialog({ title, content, confirmText, cancelText, showCancel })` | 玻璃对话框，resolve `{ confirm: boolean }` |
| `showActionSheet({ title, items, cancelText })` | 动作面板，resolve `{ index: number }`（取消为 -1） |
| `setTabBar({ visible, list: [{ text }], backgroundColor, color, selectedColor })` / `selectTabBar({ index })` | 原生底部标签栏，使用宿主同款液体玻璃胶囊与透镜指示条 |
| `setPullToRefresh({ enabled })` / `stopPullToRefresh()` | 下拉刷新 |
| `setGlassComponents({ components })` | 声明式设置覆盖在 WebView 之上的 Miuix 液态玻璃组件层，resolve `{ count }` |
| `updateGlassComponent({ id, props, dock? })` | 增量更新指定组件，resolve `boolean` |
| `removeGlassComponent({ id })` / `clearGlassComponents()` | 移除单个 / 全部玻璃组件 |
| `showGlassBottomSheet({ title, items })` | Miuix 渐进模糊玻璃 BottomSheet，resolve `{ index }`（取消为 -1） |

### Miuix 液态玻璃组件层

每个组件包含 `id`、`type`、`dock`（`top` / `center` / `bottom`，默认 `bottom`）与 `props`；未覆盖区域仍可正常滚动 Web 页面。全部组件实时采样 WebView 与页面环境光背景。

| `type` | Miuix 组件 | 常用 `props` | 触发事件 |
| --- | --- | --- | --- |
| `card` | `GlassSurfaceCard` / `glassPanel` | `title`, `content`, `cornerRadius` | — |
| `text` | `GlassSurfaceCard` + `Text` | `text`, `align`, `cornerRadius` | — |
| `button` | `GlassActionButton` | `text`, `enabled`, `cornerRadius` | `glassComponentTap` |
| `fab` | `GlassFloatingActionButton` | `icon`, `text`, `align` | `glassComponentTap` |
| `toolbar` | `GlassFloatingToolbar` + `GlassIconButton` | `text` 或 `actions: [{ icon, text, action }]` | `glassComponentTap`（带 `action`） |
| `segmented` | `GlassSegmentedTabRow` | `items: string[]`, `selectedIndex` | `glassComponentChange` |
| `tabs` | `GlassTabRow` | `items: string[]`, `selectedIndex` | `glassComponentChange` |
| `chips` | `glassSurface` 胶囊组 | `items: string[]`, `selectedIndex` | `glassComponentChange` |
| `switch` | `Switch` + `GlassSurfaceCard` | `text`, `checked` | `glassComponentChange`（`checked`） |
| `slider` | `Slider` + `GlassSurfaceCard` | `text`, `min`, `max`, `value`, `steps` | `glassComponentChange`（`value`） |
| `search` | `GlassTextField` + `GlassSurfaceCard` | `label`, `value` | `glassComponentInput`（`text`） |
| `progress` | `CircularProgressIndicator` + `GlassSurfaceCard` | — | — |

`icon` 支持：`home`、`answers`/`file`、`grid`/`apps`、`settings`、`search`、`star`/`favorite`、`share`、`check`/`ok`/`done`、`back`、`close`、`delete`/`trash`、`edit`、`refresh`、`list`/`menu`、`music`、`pause`、`play`、`link`、`help`、`add`（默认）。

示例：

```js
GiftMiniProgram.setGlassComponents({
  components: [
    { id: 'title', type: 'card', dock: 'top', props: { title: '液态玻璃', content: '由 Miuix 原生渲染' } },
    { id: 'mode', type: 'segmented', dock: 'top', props: { items: ['日间', '夜间'], selectedIndex: 0 } },
    { id: 'ok', type: 'button', dock: 'bottom', props: { text: '确定' } },
    { id: 'tools', type: 'toolbar', dock: 'bottom', props: {
      actions: [{ icon: 'add', action: 'add' }, { icon: 'share', action: 'share' }]
    }}
  ]
});
GiftMiniProgram.on('glassComponentChange', function (e) {
  if (e.id === 'mode') GiftMiniProgram.updateGlassComponent({ id: 'mode', props: { selectedIndex: e.index } });
});
```

## 原生功能

| API | 说明 |
| --- | --- |
| `getSystemInfo()` | 平台、版本、语言、主题、屏幕尺寸、安全区等 |
| `getTheme()` | 同步返回当前主题 `'dark'` / `'light'`（由 SDK 根据宿主事件写入 `<html>`） |
| `getLaunchOptions()` | `{ id, entry, query }` |
| `getServerConfig()` | `{ apiBaseUrl, monitorBaseUrl, miniProgramsBaseUrl }` |
| `navigateTo({ id, query })` | 打开服务器上的另一个小程序 |
| `navigateBack()` / `reload()` | 返回 / 刷新 |
| `setStorage({ key, data })` / `getStorage({ key })` / `removeStorage({ key })` / `clearStorage()` | 小程序隔离的原生持久化存储；`getStorage` 直接 resolve 存储值（无 `data` 包装），不存在时 resolve `undefined` |
| `setClipboard({ text })` / `getClipboard()` | 剪贴板 |
| `share({ title, text, url })` | 系统分享 |
| `openUrl({ url })` | 浏览器打开外部链接（仅 http/https） |
| `vibrate({ duration })` | 触感反馈 |
| `downloadFile({ url, fileName })` | 原生下载管理器 |
| `request({ url, method, headers, data, timeout })` | 原生 HTTP 请求代理，绕过 WebView CORS，resolve `{ statusCode, data, headers }` |
| `setStar({ starred })` / `getStar()` | 与宿主「收藏」列表同步 |
| `setBackIntercept({ enabled })` | 拦截系统返回键，交给 JS 自行处理 |

存储示例（`getStorage` 直接返回存入的值）：

```js
await GiftMiniProgram.setStorage({ key: 'note', data: '待办事项' });
var note = await GiftMiniProgram.getStorage({ key: 'note' }); // '待办事项'
```

## 原生布局

| API | 说明 |
| --- | --- |
| `setLayout({ fullscreen, cornerRadius, backgroundColor, statusBarStyle, contentInset, maxWidth, align })` | 调整原生容器圆角、边距、背景、状态栏风格与最大宽度 |
| `getSafeAreaInsets()` | `{ top, bottom, left, right }`（dp） |
| `setStatusBarVisible({ visible })` | 显示 / 隐藏系统状态栏 |
| `setScreenOrientation({ orientation })` | `portrait` / `landscape` / `auto` |
| `setSoftInputMode({ mode })` | `resize` / `adjustPan` / `adjustNothing` |

## 深色模式

Android WebView 的 `prefers-color-scheme` 不会跟随应用内的主题切换，宿主因此通过 `ready` / `themeChange` 事件把当前主题同步给 SDK，并在 `<html>` 上写入 `data-gift-theme="dark"|"light"` 与 `color-scheme`。SDK 会在页面加载与主题变化时自动维护该属性，前端 CSS 推荐这样适配：

```css
:root { --card: rgba(255, 255, 255, .72); --text: #1d1e24; }
:root[data-gift-theme="dark"] { --card: rgba(44, 46, 58, .56); --text: #f5f6fb; }
```

也可监听 `themeChange` 事件或在 JS 中调用 `GiftMiniProgram.getTheme()` 读取当前主题。

## manifest.json

```json
{
  "id": "bridge-demo",
  "name": "原生能力演示",
  "description": "一句话简介",
  "version": "1.0.0",
  "entry": "index.html",
  "icon": "icon.svg",
  "category": "开发工具",
  "author": "Yorozuya",
  "permissions": ["storage", "clipboard"]
}
```
