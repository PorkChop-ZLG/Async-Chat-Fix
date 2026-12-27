<img src="https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/src/main/resources/logo.png" width="128" height="128" alt="Async Chat Fix 图标">

# Async Chat Fix

安静几分钟后，自己或别人一发消息，整个游戏就卡住了？如果卡顿源于 Minecraft 等待在线屏蔽列表查询，Async Chat Fix 可以让你在查询期间继续游戏。

## 装上以后

- 查询较慢时仍能转动视角、移动、打开社交面板。
- 查询完成后按顺序阅读允许显示的消息。
- 在社交面板查看玩家的屏蔽状态是否仍在查询或暂时不可用。

## 安装

将 JAR 放入**客户端**的 `mods` 文件夹。适用于 **Minecraft 1.21.1**、**NeoForge 21.1.236 及以上的 21.1.x**、**Java 21**。无需额外前置、配置或服务端改动。同服的其他玩家无需安装。

## 改善有多大？

在一次本地测试中，我们模拟了约 2 秒的慢查询。纯净 NeoForge 21.1.268 客户端最长帧间隔从 **2034 毫秒降至 55 毫秒**。首条消息仍需约 2 秒出现，等待期间游戏画面可以持续刷新。实际表现因环境而异。

另一次实机测试中，玩家使用微软正版账号在开启正版验证的化龙 1.4.1 测试服游玩。**玩家确认此前的卡顿没有再出现**，包括安静几分钟后再次有人发言的场景。客户端日志覆盖约 41 分钟。

## 使用前须知

新增队列可容纳 256 条消息。队列满或查询达到 15 秒时，部分未决消息可能被隐藏。原版聊天延迟仍然生效。部分网络错误下 Authlib 会返回未屏蔽，模组沿用当次判断。

本模组无法处理服务器卡顿或独立读取消息包的聊天界面。此次实机验收关注聊天时的操作响应，未逐包核对聊天签名。

[源码和 MIT 许可](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [问题反馈](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)
