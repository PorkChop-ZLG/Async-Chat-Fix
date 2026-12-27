# Changelog

## 0.1.0 · Beta candidate

Minecraft 1.21.1 · NeoForge 21.1.236 or newer in the 21.1.x series · Java 21 · Client only

- Move online block list checks off the render thread. A slow refresh can delay chat without freezing movement or the Social Interactions screen.
- Keep pending player messages in order and pass them back to Minecraft for filtering, display and acknowledgements. Discard stale work when the connection changes.
- Show pending and unavailable block status in English and Simplified Chinese.
- Limit the extra queue to 256 messages. Unresolved messages can be hidden after 15 seconds or when the queue fills.
- Show the Async Chat Fix icon in the NeoForge Mods list.

### Verification

- Tested simulated service delays on local servers with NeoForge 21.1.236 and 21.1.268.
- Passed a multiplayer playtest on BeLoong 1.4.1 with NeoForge 21.1.268. The player used a Microsoft account on a server with online authentication enabled and reported no recurrence of the chat freeze. The client log covered 41 minutes.

See the [test report](docs/验收记录.md) for the controlled measurements and playtest scope. Individual chat signatures were outside the scope of this playtest.
