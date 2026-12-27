<img src="https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/src/main/resources/logo.png" width="128" height="128" alt="Async Chat Fix logo">

# Async Chat Fix

**Keep playing while Minecraft checks the online block list.** A slow refresh can stall the render thread when someone sends a message after a quiet spell. This client mod moves the wait to a background thread, then hands messages back to Minecraft in order.

## Quick setup

- Minecraft 1.21.1 · NeoForge 21.1.236+ within 21.1.x · Java 21
- Install in the client `mods` folder. No server installation, extra dependencies or configuration.
- Remove the JAR to uninstall. No world data is stored.

## A two-second lookup in practice

| NeoForge 21.1.268 client | Longest frame gap without fix | With fix |
| --- | ---: | ---: |
| Clean | 2,034 ms | 55 ms |
| BeLoong 1.4.1 | 2,080 ms | 73 ms |

Each row compares two local runs with a simulated delay. The message still arrived late, while the camera and menus remained usable. [Test details in Chinese](https://github.com/PorkChop-ZLG/Async-Chat-Fix/blob/main/docs/验收记录.md)

## Multiplayer playtest

A player joined a BeLoong 1.4.1 test server with a Microsoft account. The server had online authentication enabled. **The player reported that the chat freeze did not return.** In 41 minutes of client logs, player chat resumed seven times after gaps of more than two minutes. The longest gap was just over five minutes.

## Scope

Minecraft's local hiding, chat delay and filtering still apply. Pending messages may be hidden after 15 seconds or when the extra 256-message queue fills. Some network failures produce an unblocked result in Authlib. The mod uses the returned value for that check.

This fix targets block list waits. Other chat mods may handle packets on their own or conflict if they redirect the same calls. The multiplayer playtest did not measure frame times or check individual chat signatures.

[Source](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [Issues](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues) · [MIT](https://github.com/PorkChop-ZLG/Async-Chat-Fix/blob/main/LICENSE)
