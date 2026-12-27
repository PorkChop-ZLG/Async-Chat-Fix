<img src="https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/src/main/resources/logo.png" width="128" height="128" alt="Async Chat Fix 图标">

# Async Chat Fix

**在 Minecraft 查询在线屏蔽列表时继续游戏。** 安静一阵后的第一条聊天消息可能触发列表刷新，让渲染线程陷入等待。本模组把等待移到后台，再将消息按顺序交还给 Minecraft 处理。

## 快速安装

- Minecraft 1.21.1 · NeoForge 21.1.236 及以上的 21.1.x · Java 21
- 放入客户端 `mods` 文件夹即可。无需服务端安装、额外前置或配置。
- 移除 JAR 即可卸载，不写入存档数据。

## 一次两秒慢查询的对比

| NeoForge 21.1.268 客户端 | 未安装时最长帧间隔 | 安装后 |
| --- | ---: | ---: |
| 纯净 | 2034 毫秒 | 55 毫秒 |
| 化龙 1.4.1 | 2080 毫秒 | 73 毫秒 |

每行对比两次本地模拟慢查询。消息仍会晚到，期间视角和菜单保持可操作。[测试详情](https://github.com/PorkChop-ZLG/Async-Chat-Fix/blob/main/docs/验收记录.md)

## 正版联机实测

玩家使用微软正版账号在开启正版验证的化龙 1.4.1 测试服游玩，**确认原先的聊天卡顿没有再出现**。约 41 分钟的客户端日志中，符合玩家聊天格式的消息有 7 次相隔超过 2 分钟，最长一次超过 5 分钟。

## 修复范围

原版本地隐藏、聊天延迟及过滤仍然生效。达到 15 秒或新增的 256 条队列满时，部分未决消息可能被隐藏。部分网络故障下 Authlib 会返回未屏蔽，模组沿用当次判断。

本模组只针对屏蔽列表等待。其他聊天模组可能独立处理消息包，也可能因改写同一调用而冲突。正版联机实测未采集逐帧耗时，也未逐包核对聊天签名。

[源码](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [反馈](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues) · [MIT](https://github.com/PorkChop-ZLG/Async-Chat-Fix/blob/main/LICENSE)
