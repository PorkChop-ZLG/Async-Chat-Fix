<p align="center">
  <a href="docs/assets/async-chat-fix.png"><img src="docs/assets/async-chat-fix-128.png" alt="Async Chat Fix logo"></a>
</p>

<h1 align="center">Async Chat Fix</h1>

English · [简体中文](README_zh-CN.md) · [Releases](https://github.com/PorkChop-ZLG/Async-Chat-Fix/releases) · [Report a problem](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-416c35) ![NeoForge 21.1.236+](https://img.shields.io/badge/NeoForge-21.1.236%2B-c45822) ![Java 21](https://img.shields.io/badge/Java-21-286487) [![MIT](https://img.shields.io/badge/License-MIT-57528c)](LICENSE)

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

- Minecraft still handles local hiding, message filtering and chat delay. The Social Interactions screen can show a pending or unavailable status.
- Some network failures look like an unblocked result to Authlib. The mod uses that result for the current check. A visible message alone cannot confirm that the service was reachable.
- Server lag, slow packet delivery, account profile lookups and independent chat displays in other mods can still cause delays. Mods that redirect the same chat or social screen methods may conflict.

## Build and contribute

Use JDK 21. From the repository root run `.\gradlew.bat build` on Windows or `./gradlew build` on Linux/macOS. Allow network access for the first build. Find the mod under `build/libs/` and the test report under `build/reports/tests/test/`. Keep the test helpers in `tools/` out of regular game instances.

[Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Testing guide](docs/测试指南.md) · [Design](docs/设计文档.md) · [Implementation plan](docs/执行文档.md)

By **PorkChop-ZLG** · [MIT license](LICENSE)
