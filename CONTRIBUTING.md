# Contributing to Async Chat Fix

## Report a freeze

Search [existing issues](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues) first. English and Chinese reports are welcome. Include Minecraft, NeoForge, Java and mod versions, the operating system, and any chat or social UI mods. Describe what happened after joining or after a quiet period. Did the picture stop moving, or did only chat arrive late? If possible, compare the same server with and without the fix.

Share a short, relevant log excerpt. Remove account identifiers, tokens, server addresses and private messages. Avoid uploading entire instances, recordings of private chat or raw profiling files.

## Build and test

Use JDK 21 and the checked-in Gradle wrapper. From the repository root, run `./gradlew build` on Linux/macOS or `.\gradlew.bat build` on Windows. The first build needs network access. The normal build runs JUnit without a separate Minecraft installation. See `build/reports/tests/test/index.html` and `build/libs/`.

For an optional in-game regression run on Windows, use [the test guide](docs/测试指南.md). Use your own installed game and a local test server. The test mod creates synthetic chat and belongs only in the isolated test instance.

## Submit a change

Keep changes focused. Include the affected path, reproduction steps and test results in your pull request. For changes to chat handling, check message order, blocking, deletion, acknowledgements and reconnects. Add a regression test when possible. Mention any scenarios you could not verify. Keep game files, account data, logs and generated test instances out of Git.

Contributions are covered by the project's [MIT license](LICENSE).
