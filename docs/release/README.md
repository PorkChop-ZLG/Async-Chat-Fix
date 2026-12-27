# 0.1.0 Beta 发布资料

| 平台 | 英文发布正文 | 中文对照 |
| --- | --- | --- |
| CurseForge | [英文](CurseForge.md) | [中文](CurseForge-zh-CN.md) |
| Modrinth | [英文](Modrinth.md) | [中文](Modrinth-zh-CN.md) |

## 项目图标

<img src="../../src/main/resources/logo.png" width="144" height="144" alt="Async Chat Fix 图标">

CurseForge 和 Modrinth 的项目图标均使用 [512 × 512 PNG](../../src/main/resources/logo.png)，与 NeoForge 模组列表共用同一文件。[1254 × 1254 原图](../assets/async-chat-fix.png)用于后续导出，未打入 JAR。

平台正文引用 GitHub 主分支的公开图片。发布前预览正文，如果图片无法加载，可将同一 PNG 上传至平台并替换正文首行的图片地址。

## 项目信息

| 字段 | 建议填写 |
| --- | --- |
| 名称 | Async Chat Fix |
| 英文短介绍 | Keep playing while Minecraft checks the online block list after a quiet spell in multiplayer chat. |
| 中文短介绍 | 在后台查询在线屏蔽列表，缓解联机时一发消息游戏画面就卡住的问题。 |
| 作者 | PorkChop-ZLG |
| 版本标题 | Async Chat Fix 0.1.0 Beta · NeoForge 1.21.1 |
| 文件 | `async_chat_fix-0.1.0.jar`，236,267 字节 |
| 含图标候选包 SHA-256 | `f21b59e3917ccdad1e27882abb0308f4519438725fd92a2aacfe72c9ef685792` |
| 游戏与加载器 | Minecraft 1.21.1，NeoForge 21.1.236 及以上的 21.1.x，Java 21 |
| 环境 | 仅客户端安装，服务端无需安装 |
| 依赖 | 无额外模组 |
| 许可 | [MIT](../../LICENSE) |
| 项目主页 | [GitHub](https://github.com/PorkChop-ZLG/Async-Chat-Fix) |
| 问题反馈 | [Issues](https://github.com/PorkChop-ZLG/Async-Chat-Fix/issues) |
| 版本说明 | [CHANGELOG](../../CHANGELOG.md) |

## 正版联机验收

2026-12-27，0.1.0 通过化龙 1.4.1 正版联机验收。玩家使用微软正版账号在开启正版验证的测试服游玩，确认此前的聊天卡顿没有再出现。客户端日志覆盖约 41 分钟。首轮安装包与 MIT 候选包的 20 个运行类完全一致，详见[验收记录](../验收记录.md)第五节。

平台正文中的帧间隔来自本地模拟慢查询。正版联机结果以玩家反馈和客户端日志描述，未逐包验证签名。

## 发布前核对

- 上传项目图标，检查正文预览、仓库可见性和反馈入口。未公开前，外部读者可能无法访问源码、测试记录或反馈链接。
- 从要发布的提交构建，核对 `META-INF/LICENSE` 和 `META-INF/neoforge.mods.toml`。确认 JAR 根目录含有 `logo.png`，并核对同名 `.jar.sha256` 校验文件。含图标构建的验证结果见[验收记录](../验收记录.md)第六节。
- 使用 `v0.1.0` 作为首次发布的建议标签。GitHub Release 可附带 JAR 和对应的 `.sha256` 文件。只向模组平台上传正式模组 JAR。
- 版本状态选择 Beta，公开说明保留测试条件和未验证事项。核对各平台下载文件的 SHA-256 一致。
