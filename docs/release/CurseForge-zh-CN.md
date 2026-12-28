![Async Chat Fix](https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/docs/assets/async-chat-fix-128.png)

# Async Chat Fix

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

_仅需客户端安装 · Minecraft 1.21.1 · NeoForge 21.1.236 及以上的 21.1.x · Java 21_

[源码和 MIT 许可](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [问题反馈](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)
