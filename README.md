<p align="center">
  <a href="docs/assets/async-chat-fix.png"><img src="docs/assets/async-chat-fix-128.png" alt="Async Chat Fix logo"></a>
</p>

<h1 align="center">Async Chat Fix</h1>

English · [简体中文](README_zh-CN.md) · [Releases](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases) · [Report a problem](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-416c35) ![NeoForge 21.1.236+](https://img.shields.io/badge/NeoForge-21.1.236%2B-c45822) ![Java 21](https://img.shields.io/badge/Java-21-286487) [![MIT](https://img.shields.io/badge/License-MIT-57528c)](LICENSE)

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

**The trade-off** is that chat messages—including your own—may still appear late while a lookup is in flight. If a single lookup waits 15 seconds or the 256-message queue fills up, some pending messages may be hidden.

## Install on the client

Use Minecraft **1.21.1**, NeoForge **21.1.236 or later in the 21.1.x series** and Java **21**. Tested with 21.1.236 and 21.1.268.

1. Close the game. Get the mod JAR from [Releases](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases) when available or build it below.
2. Place `async_chat_fix-0.1.0.jar` in your instance's `mods` folder.
3. Launch the game and check for **Async Chat Fix** in the Mods list.

No configuration or extra mods are needed. The server and other players can stay as they are. To uninstall, close the game and remove the JAR. The mod stores no world data.

## More test results

In the same test with BeLoong 1.4.1, the longest gap between frames fell from 2,080 ms to 73 ms after installing Async Chat Fix. In both setups, the server received four messages and the client displayed the three allowed messages in order. The FPS figures cover only the simulated check.

## Multiplayer playtest

A player signed in with a Microsoft account and played BeLoong 1.4.1 on a test server with online authentication enabled. **The player reported that the chat freeze did not return.** During the 41 minutes covered by the client log, player chat resumed seven times after gaps of more than two minutes.

The [test report](docs/验收记录.md) separates this playtest from the timing measurements above. The session did not include frame timing or a packet-level check of chat signatures.

## Limits and compatibility

- Minecraft still handles local hiding, online blocking, message filtering, chat delay, deletion, and clearing. The Social Interactions screen queries status asynchronously and can show a pending or unavailable state.
- Some network failures look like an unblocked result to Authlib. The mod uses that result for the current check. A visible message alone cannot confirm that the service was reachable.
- Server lag, delayed chat packets, account property lookups, and time spent by other mods reading packets directly or making their own network requests are outside the scope of this fix. Mods that redirect the same chat or social screen methods may conflict.

## Build and contribute

Use JDK 21. From the repository root run `.\gradlew.bat build` on Windows or `./gradlew build` on Linux/macOS. Allow network access for the first build. Find the mod under `build/libs/` and the test report under `build/reports/tests/test/`. Keep the test helpers in `tools/` out of regular game instances.

[Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Testing guide](docs/测试指南.md) · [Design](docs/设计文档.md) · [Implementation plan](docs/执行文档.md)

By **PorkChop-ZLG** · [MIT license](LICENSE)
