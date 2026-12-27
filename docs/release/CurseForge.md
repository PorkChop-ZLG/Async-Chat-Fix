<img src="https://raw.githubusercontent.com/PorkChop-ZLG/Async-Chat-Fix/main/src/main/resources/logo.png" width="128" height="128" alt="Async Chat Fix logo">

# Async Chat Fix

The first message after a few quiet minutes can freeze your entire game. If the freeze comes from Minecraft waiting for an online block list check, Async Chat Fix lets you keep playing while the check finishes.

## What you'll notice

- Keep looking around, moving and opening the Social Interactions screen during slow checks.
- Read allowed messages in order once their checks finish.
- See when a player's block status is pending or unavailable.

## Install

Place the JAR in your **client's** `mods` folder. Use **Minecraft 1.21.1**, **NeoForge 21.1.236 or newer in the 21.1.x series** and **Java 21**. No extra mods, settings or server changes are required. You can install it on your own even if nobody else on the server uses it.

## How much can it help?

In one local test with a simulated two-second lookup, the longest gap between frames fell from **2,034 ms to 55 ms** on a clean NeoForge 21.1.268 client. Chat still took about two seconds to appear. The difference was that the game kept drawing frames. Results depend on your setup.

In a separate multiplayer session, a player signed in with a Microsoft account on a BeLoong 1.4.1 test server with online authentication enabled. **The player reported that the freeze did not return**, even when chat picked up after several quiet minutes. The client log covered 41 minutes.

## Before you install

The extra queue holds 256 messages. Some pending messages can be hidden if the queue fills or a query takes 15 seconds. Minecraft's chat delay still applies. Authlib can return an unblocked result on some network failures, which the mod follows for that check.

Server lag and chat overlays that process packets independently are outside the scope of this fix. The playtest focused on responsiveness. It did not check individual chat signatures.

[Source and MIT license](https://github.com/PorkChop-ZLG/Async-Chat-Fix) · [Report a problem](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues)
