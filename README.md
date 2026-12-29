# Lovic's Better Command Block

**更好的命令方块 · 1.2.0**　给 Minecraft 地图作者的指令编辑器。把常用命令保存成模板，放置之前就能检查方块的指令、执行条件和输出设置。

![命令方块编辑界面，含高亮指令、执行设置和输出](docs/images/command-editor.png)

## 用第一条预设试一遍

1. 在有命令方块权限的创造模式世界按 `\`，用 **Ctrl + F** 搜索「查询时间」。
2. 点击结果领取命令方块。手持它按鼠标中键，或先放下再右键编辑。
3. 把 `time query gametime` 改成 `time query daytime`。输入 `ti` 后可用 **Tab** 补全。选择「导出预设」或「导出模板」可另存一份。
4. 保存后用按钮给脉冲命令方块通电，再打开查看上次输出。服务器需要允许命令方块执行。

## 一套界面，三个构建

| Minecraft Java 版 | 加载器 | BCB 文件 |
| --- | --- | --- |
| 26.1.2 | Fabric + Fabric API | `lovicsbettercommandblock-26.1.2-fabric-1.2.0.jar` |
| 1.20.1 | Fabric + Fabric API | `lovicsbettercommandblock-1.2.0.jar` |
| 1.20.1 | Forge 47.x | `bettercommandblock-1.2.0.jar` |

同一实例只放表中对应的一个文件。升级前移出旧 BCB。联机时建议客户端与服务端使用匹配的构建，以支持自定义名称等功能。模板保存在实例的 `config/viccolor/custom/`，单装 BCB 也可使用。

## 与 VicColor-星芒联动

![联装后的指令预设，左上方为粒子编辑器入口](docs/images/presets.png)

| 安装组合 | 在世界中按 `\` |
| --- | --- |
| BCB | 打开指令预设，顶栏提供预设目录和导出模板 |
| BCB + 支持联动的 VicColor 2.0.0 | 打开指令预设，点击「粒子编辑器」进入工作台，Esc 返回原搜索结果 |
| VicColor | 直接打开粒子编辑器 |

选装 [VicColor-星芒](https://github.com/LovrtuaftZ/VicColor) 后，可用 `/vicpreview` 直接打开工作台，`/vicpreview menu` 打开粒子预设。导入指令时只显示与当前编辑相关的操作。

[使用说明](模组使用说明（面向用户）.md) · [更新日志](更新日志（面向用户）.md) · [编译与验证](编译与导出.md)

作者 ZhuHongMing（洛维 Lovic） · MIT
