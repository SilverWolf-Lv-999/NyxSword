# NyxClient

面向 Minecraft 1.20.1、Forge 47.4.0 和 Java 17 的客户端视觉模组。

保留视觉模块、四套 Click GUI、自定义主菜单、HUD 编辑、字体、图片与视频背景、配置和多语言。已移除 Baritone、网易云音乐、账号切换、跨版本协议，以及战斗、移动自动化等非视觉模块。

## 构建与运行

```powershell
.\gradlew.bat build
.\gradlew.bat runClient
```

将 `build/libs/nyxclient-0.0.1-all.jar` 放入 Forge 1.20.1 的 `mods` 目录。此模组仅需安装在客户端。

默认右 Shift 打开 Click GUI。聊天界面中可以拖动 HUD。背景文件目录为 `<游戏目录>/nyxclient/gui/background/`，配置保存在 `<游戏目录>/nyxclient/config/`。

客户端配置与公共路径定义位于 `common/config/ClientConfig.java` 和 `common/config/CommonConfig.java`。渲染注入位于 `client/mixins/`，Minecraft 字段与方法访问由 `META-INF/accesstransformer.cfg` 定义。

许可证见 [LICENSE](LICENSE)。
