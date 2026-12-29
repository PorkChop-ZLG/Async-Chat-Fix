![Async Chat Fix](https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/docs/assets/async-chat-fix-128.png)

# Async Chat Fix

**Before the fix**, after a quiet spell in multiplayer chat, receiving a new player message can freeze Minecraft for several seconds or briefly leave the window unresponsive.

**Why it happens** — In multiplayer, whenever a player chat message is broadcast to the client (including your own), the render thread checks whether the sender is on your online block list. The same check also runs for name-matched system messages, chat error notices, and the Social Interactions screen. In vanilla Minecraft, this path can block the render thread in two places:

- **Waiting on the join prefetch:** When joining a multiplayer server or opening to LAN in online social mode, Minecraft starts fetching your block list in the background. If chat arrives before that prefetch finishes, the render thread blocks until it completes.
- **Synchronous retries on the render thread:** If network issues, timeouts, or service errors prevent a valid list from being fetched, nothing is cached locally. Authlib returns unblocked during a cooldown of roughly 120 seconds (measured from the start of the previous attempt). Once that cooldown expires, the next player message with a non-zero UUID triggers Authlib to make a synchronous network request directly on the render thread (with separate 5-second connect and read timeouts), stopping frame rendering until it returns.

After each retry attempt, Authlib enters another ~120-second cooldown, so the next few messages right after usually behave normally. As long as no valid list has been obtained, however, the next message after a quiet stretch is likely to hit the retry window and freeze the game again. Once a valid list is fetched—even an empty one—subsequent lookups stay in memory.

**With Async Chat Fix**, block list prefetches and lookups are serialized on a single background worker thread so the render thread stays responsive:

- Incoming player messages, name-matched system messages, and chat error notices are queued in arrival order and handed back to vanilla handling for filtering, display, narration, and chat acknowledgements once the lookup finishes.
- The Social Interactions screen queries block status asynchronously on demand, showing a pending or unavailable state while loading and avoiding concurrent refreshes with chat lookups.
- While waiting on the network, the game keeps rendering so you can still move, look around, and use menus, while preserving vanilla local hiding, online blocking, chat delay, message deletion, and chat clearing.

We simulated a two-second block list check on a clean NeoForge 21.1.268 client.

| Metric | Without Async Chat Fix | With Async Chat Fix |
| --- | ---: | ---: |
| Longest gap between frames | 2,034 ms | <strong>55 ms</strong> |
| Time for the first message to appear | 2,041 ms | 2,090 ms |
| Frames rendered during the check | 0 frames (0 FPS) | <strong>118 frames (≈59 FPS)</strong> |

**Trade-offs and scope**

- Chat messages—including your own—may still appear late while a lookup is in flight.
- If a single lookup waits 15 seconds or the 256-message queue fills up, some pending messages may be hidden.
- Server lag, delayed chat packets, account property lookups, and time spent by other mods reading packets directly or making their own network requests are outside the scope of this fix.

_Client only · Minecraft 1.21.1 · NeoForge 21.1.236+ (21.1.x) · Java 21_

[Source and MIT license](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [Report a problem](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)
