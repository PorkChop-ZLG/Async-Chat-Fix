<p align="center">
  <a href="docs/assets/async-chat-fix.png"><img src="src/main/resources/logo.png" width="144" height="144" alt="Async Chat Fix 图标"></a>
</p>

<h1 align="center">Async Chat Fix</h1>

[English](README.md) · 简体中文 · [版本下载](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases) · [问题反馈](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-416c35) ![NeoForge 21.1.236+](https://img.shields.io/badge/NeoForge-21.1.236%2B-c45822) ![Java 21](https://img.shields.io/badge/Java-21-286487) [![MIT](https://img.shields.io/badge/License-MIT-57528c)](LICENSE)

联机时，安静一阵后自己或别人一发消息，游戏画面就可能卡住几秒。原因之一是 Minecraft 在负责绘制画面的线程上等待在线屏蔽列表刷新。**Async Chat Fix 把这段等待移到后台**，消息稍晚出现时，你仍能移动、转动视角和操作界面。

## 客户端安装

适用于 Minecraft **1.21.1**、NeoForge **21.1.236 及以上的 21.1.x**、Java **21**。已测试 21.1.236 和 21.1.268。

1. 退出游戏。发布后可从[版本下载](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases)获取模组 JAR，也可按下方说明自行构建。
2. 将 `async_chat_fix-0.1.0.jar` 放入客户端实例的 `mods` 文件夹。
3. 启动游戏，在模组列表中确认 **Async Chat Fix** 已加载。

无需配置、额外前置或服务端安装。每位玩家可独立选择是否安装。卸载时退出游戏并移除这一个 JAR。模组没有存档数据。

## 实际效果

在本地独立服对照中，客户端模拟了一次约 2 秒的屏蔽查询。服务器收到四条聊天，客户端按顺序展示三条允许显示的消息。下表比较各次测试的**最长渲染帧间隔**。

| 客户端环境（NeoForge 21.1.268） | 未安装 | 已安装 |
| --- | ---: | ---: |
| 纯净客户端 | 2034 毫秒 | 55 毫秒 |
| 化龙 1.4.1 | 2080 毫秒 | 73 毫秒 |

首条消息仍需约 2 秒才会出现。以上数据来自模拟慢查询的单次对照，不能据此推算日常帧率。

## 正版联机实测

玩家使用微软正版账号在开启正版验证的化龙 1.4.1 测试服游玩，**确认原先的聊天卡顿没有再出现**。约 41 分钟的客户端日志中，符合玩家聊天格式的消息有 7 次相隔超过 2 分钟，之后均有新消息显示。

[验收记录](docs/验收记录.md)分别列出了受控测试和实机体验。本次正版联机未采集逐帧耗时，也未逐包核对聊天签名。

## 使用边界与兼容性

- 保留原版的本地隐藏、消息过滤和聊天延迟。社交面板可显示正在查询或暂时无法获取的屏蔽状态。
- 查询达到 15 秒或新增等待队列满 256 条时，部分未决消息会被隐藏。原版设置的聊天延迟另计。
- 部分网络故障下，Authlib 也可能返回未屏蔽，模组沿用当次判断。看到消息不能证明在线服务可用。
- 服务器卡顿、聊天包晚到、账号属性获取、其他模组直接读取消息包或自行联网的耗时不在修复范围内。改写相同聊天或社交界面调用的模组可能冲突。

## 构建与参与

在工程根目录使用 JDK 21。Windows 执行 `.\gradlew.bat build`，Linux/macOS 执行 `./gradlew build`。首次构建需要联网。成品位于 `build/libs/`，测试报告位于 `build/reports/tests/test/`。`tools/` 中的测试模组和模拟服务只用于隔离验证，切勿放进日常游戏实例。

[更新日志](CHANGELOG.md) · [贡献说明](CONTRIBUTING.md) · [测试指南](docs/测试指南.md) · [设计文档](docs/设计文档.md) · [执行文档](docs/执行文档.md) · [验收记录](docs/验收记录.md)

作者 **PorkChop-ZLG** · [MIT 许可证](LICENSE)
