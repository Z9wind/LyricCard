# LyricCard

ColorOS 桌面歌词小组件（AppWidget），通过播放器 MediaSession、歌词 Provider 或在线歌词源显示实时歌词。

> 本项目由 AI 辅助制作

## 演示

![演示](docs/demo.gif)
![演示 2](docs/demo2.gif)
![桌面效果](docs/screenshot.jpg)
![桌面效果 2](docs/screenshot2.jpg)
> 预览桌面壁纸来源于抖音 @芋泥啵啵香奶茶 https://v.douyin.com/wSb4yklGk0w/

## 功能

- 桌面实时滚动歌词，支持原文及翻译显示。
- 自适应组件尺寸、歌词行数及排版。
- 支持字体大小、颜色、背景、描边、边距等自定义设置。
- 支持动态音频线及紧凑模式。
- 目前适配网易云音乐、QPlayer、Salt Player 等播放器。

## 歌词来源与 Provider（重要）

本应用支持以下歌词来源：

1. **MediaSession**：读取播放器的 `lyricInfo` 字段。多数国内播放器需要歌词 Provider（LSPosed 模块）提供歌词。
   - 推荐：[LyricProvider](https://github.com/tomakino/LyricProvider)，按播放器下载并启用对应插件。
   - 其他选择：[ColorOS-Live-Lyrics-Bridge](https://github.com/Andrea-lyz/ColorOS-Live-Lyrics-Bridge) 的 Provider。
2. **词幕（Lyricon）订阅桥**：通过公共订阅协议获取完整时间轴歌词，无需联网，兼容在 SystemUI 注册中心服务并实现相同协议的分支。
3. **媒体标题歌词**：识别部分 Provider 写入媒体标题的当前歌词行，并自动还原歌曲信息。
4. **在线匹配**：未 Root 用户可开启「未root无provider兼容模式」，通过网易云音乐、QQ 音乐及 LRCLIB 匹配歌词，可能存在轻微延迟。

## 性能与后台

- 实时歌词刷新，兼顾响应速度与资源占用。
- 支持离开桌面时暂停刷新，返回桌面后恢复。
- 支持在线歌词缓存，减少重复网络请求。
- 支持前台服务及保活功能，适配 Android 14+ 前台服务要求。
- 若重装应用后歌词停止更新，可删除桌面小组件并重新添加。

## 构建

```bash
./build.sh
```

需要 aapt2、d8、apksigner（Android build-tools）及可用的 keystore（`build/debug.keystore`）。

## 来源与致谢

- [ColorOS-Live-Lyrics-Bridge](https://github.com/Andrea-lyz/ColorOS-Live-Lyrics-Bridge)（Apache-2.0）：桌面歌词卡片样式、`lyricInfo` 解析及双行对照思路。
- [QPlayer](https://github.com/TIMER-err/qplayer)（Apache-2.0）：surface / outline 取色配色及描边样式。
- [lyricon](https://github.com/Kifranei/lyricon)：歌词订阅协议、状态栏歌词及斜体实现思路。
- [GKD](https://github.com/gkd-kit/gkd)：磁贴保活及最近任务隐藏思路。
- [LyricProvider](https://github.com/tomakino/LyricProvider)：歌词桥接支持。
- [Material Design 3](https://m3.material.io/)：色调（tone）分层、表面色及描边色映射思路。

感谢以上项目及其开发者。本项目为独立实现，参考相关项目的设计与实现思路，未复制其源代码或资源文件。

相关版权及许可说明见 [NOTICE](NOTICE)，请遵守各参考项目的许可证。

## License

Apache License 2.0，见 [LICENSE](LICENSE)。

Copyright 2026 LyricCard contributors.
