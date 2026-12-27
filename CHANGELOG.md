# Changelog

## 0.1.0 · Beta candidate

Minecraft 1.21.1 · NeoForge 21.1.236 or newer in the 21.1.x series · Java 21 · Client only

- Move online block list checks off the render thread. A slow refresh can delay chat without freezing movement or the Social Interactions screen.
- Keep pending player messages in order and pass them back to Minecraft for filtering, display and acknowledgements. Discard stale work when the connection changes.
- Show pending and unavailable block status in English and Simplified Chinese.
- Limit the extra queue to 256 messages. Unresolved messages can be hidden after 15 seconds or when the queue fills.

Tested on NeoForge 21.1.236 and 21.1.268 with local servers and simulated service delays. Live Microsoft account checks and signed chat on public servers remain unverified. See the [test report](docs/验收记录.md).
