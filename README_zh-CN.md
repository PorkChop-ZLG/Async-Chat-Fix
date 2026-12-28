<p align="center">
  <a href="docs/assets/async-chat-fix.png"><img src="docs/assets/async-chat-fix-128.png" alt="Async Chat Fix 图标"></a>
</p>

<h1 align="center">Async Chat Fix</h1>

[English](README.md) · 简体中文 · [版本下载](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases) · [问题反馈](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-416c35) ![NeoForge 21.1.236+](https://img.shields.io/badge/NeoForge-21.1.236%2B-c45822) ![Java 21](https://img.shields.io/badge/Java-21-286487) [![MIT](https://img.shields.io/badge/License-MIT-57528c)](LICENSE)

**安装前**，联机时，聊天频道安静一阵后，第一条新消息可能让整个游戏卡住几秒。

**卡顿原因**　进服时，Minecraft 会在后台获取你的在线屏蔽列表。如果这时收到聊天消息，渲染线程就会等待列表加载完毕。如果请求失败且本地没有可用缓存，等 Authlib 的两分钟重试冷却结束后，下一条玩家消息就可能触发渲染线程再次联网查询。等待响应期间，游戏画面会停止刷新。

**安装后**，Async Chat Fix 在后台查询屏蔽列表，将收到的消息暂存起来，等结果返回后按顺序显示。等待期间，你仍然可以移动和转动视角。

我们在纯净 NeoForge 21.1.268 客户端上模拟了一次耗时 2 秒的在线屏蔽列表查询。

| 测试指标 | 安装前 | 安装后 |
| --- | ---: | ---: |
| 最长帧间隔 | 2,034 毫秒 | <strong>55 毫秒</strong> |
| 首条消息从发出到显示的耗时 | 2,041 毫秒 | 2,090 毫秒 |
| 查询期间渲染帧数 | 0 帧（0 FPS） | <strong>118 帧（约 59 FPS）</strong> |

**已知取舍**　消息仍可能延迟显示，包括你自己发出的消息。查询达到 15 秒或等待队列满 256 条时，部分待处理消息可能被隐藏。

## 客户端安装

适用于 Minecraft **1.21.1**、NeoForge **21.1.236 及以上的 21.1.x**、Java **21**。已测试 21.1.236 和 21.1.268。

1. 退出游戏。发布后可从[版本下载](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases)获取模组 JAR，也可按下方说明自行构建。
2. 将 `async_chat_fix-0.1.0.jar` 放入客户端实例的 `mods` 文件夹。
3. 启动游戏，在模组列表中确认 **Async Chat Fix** 已加载。

无需配置、额外前置或服务端安装。每位玩家可独立选择是否安装。卸载时退出游戏并移除这一个 JAR。模组没有存档数据。

## 模拟测试补充说明

在化龙 1.4.1 上重复同一测试时，最长帧间隔从 2,080 毫秒降至 73 毫秒。两组测试中，服务器均收到四条消息，客户端按顺序显示了其中三条允许显示的消息。表中帧率仅反映这次模拟查询期间的表现。

## 正版联机实测

玩家使用微软正版账号在开启正版验证的化龙 1.4.1 测试服游玩，**确认原先的聊天卡顿没有再出现**。约 41 分钟的客户端日志中，符合玩家聊天格式的消息有 7 次相隔超过 2 分钟，之后均有新消息显示。

[验收记录](docs/验收记录.md)分别列出了受控测试和实机体验。本次正版联机未采集逐帧耗时，也未逐包核对聊天签名。

## 使用边界与兼容性

- 保留原版的本地隐藏、消息过滤和聊天延迟。社交面板可显示正在查询或暂时无法获取的屏蔽状态。
- 部分网络故障下，Authlib 也可能返回未屏蔽，模组沿用当次判断。看到消息不能证明在线服务可用。
- 服务器卡顿、聊天包晚到、账号属性获取、其他模组直接读取消息包或自行联网的耗时不在修复范围内。改写相同聊天或社交界面调用的模组可能冲突。

## 构建与参与

在工程根目录使用 JDK 21。Windows 执行 `.\gradlew.bat build`，Linux/macOS 执行 `./gradlew build`。首次构建需要联网。成品位于 `build/libs/`，测试报告位于 `build/reports/tests/test/`。`tools/` 中的测试模组和模拟服务只用于隔离验证，切勿放进日常游戏实例。

[更新日志](CHANGELOG.md) · [贡献说明](CONTRIBUTING.md) · [测试指南](docs/测试指南.md) · [设计文档](docs/设计文档.md) · [执行文档](docs/执行文档.md) · [验收记录](docs/验收记录.md)

作者 **PorkChop-ZLG** · [MIT 许可证](LICENSE)
