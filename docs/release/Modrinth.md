![Async Chat Fix](https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/docs/assets/async-chat-fix-128.png)

# Async Chat Fix

**Before the fix**, the first chat message after a quiet spell can freeze Minecraft for several seconds.

**Why it happens** — When you join a server, Minecraft starts fetching your online block list. If a message arrives while the list is still loading, the render thread waits for it. If the request fails and no list is cached, the next player message after Authlib's two-minute retry cooldown can trigger another request on that same thread. Until it returns, the game stops drawing frames.

**With Async Chat Fix**, the check runs in the background. You can keep playing while messages wait in a queue and appear in order.

We simulated a two-second block list check on a clean NeoForge 21.1.268 client.

| Metric | Without Async Chat Fix | With Async Chat Fix |
| --- | ---: | ---: |
| Longest gap between frames | 2,034 ms | <strong>55 ms</strong> |
| Time for the first message to appear | 2,041 ms | 2,090 ms |
| Frames rendered during the check | 0 frames (0 FPS) | <strong>118 frames (≈59 FPS)</strong> |

**The trade-off** is that messages, including your own, may still appear late. If a check takes 15 seconds or the 256-message queue fills up, some pending messages may be hidden.

_Client only · Minecraft 1.21.1 · NeoForge 21.1.236+ (21.1.x) · Java 21_

[Source and MIT license](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [Report a problem](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)
