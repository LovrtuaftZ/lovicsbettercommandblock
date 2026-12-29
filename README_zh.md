# Lovic's Better Command Block · 更好的命令方块

[![English](https://img.shields.io/badge/lang-English-blue)](./README.md)
[![简体中文](https://img.shields.io/badge/lang-简体中文-red)](./README_zh.md)

[下载 1.2.0](https://github.com/LovrtuaftZ/lovicsbettercommandblock/releases/tag/v1.2.0) · [详细使用说明](模组使用说明（面向用户）.md) · [更新日志](更新日志（面向用户）.md)

在 Minecraft 里编写、调试和复用命令。把常用命令保存成模板，放置之前就能检查方块的指令、执行条件和输出设置。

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

选装 VicColor-星芒后，可用 `/vicpreview` 直接打开工作台，`/vicpreview menu` 打开粒子预设。导入指令时只显示与当前编辑相关的操作。

## 编辑、复用与分享

- **长指令**会在输入框内自动折行。点「聚焦」或进入指令输入区后，可用 Tab 补全，Ctrl + Z 撤销。按 Esc 退出聚焦。
- **手持编辑**支持命令方块和命令方块矿车。按住 Ctrl 再用中键可继续选取方块。悬停物品时按 Ctrl 查看指令和执行条件。
- **复制坐标**时将准星对准方块，按 Alt + C，可得到方便粘贴的整数坐标 `x y z`。
- **查找模板**时可按来源、标签、标题或命令筛选。右键清空搜索框。在编辑器中导入 `.pvic`，先检查执行条件，再保存。导出后可在「预设目录」查看文件。
- **自定义名称**会跟随方块保存。准星对准已命名的命令方块即可查看名称。联机时需要服务端支持及对应权限。

## 常见问题

**为什么没有粒子入口？** 从世界中按 `\` 进入主菜单，确认客户端同时装有支持联动的 VicColor。导入指令时隐藏粒子入口。仅安装 BCB 也可使用全部命令编辑和预设功能。

**为什么保存不可用？** 请检查创造模式与命令方块权限，并等待服务器返回编辑数据。若中途切换了槽位、物品或权限，先复制草稿，再重新打开目标物品。

**如何升级旧版？** 先备份旧文件。Fabric 的模组 ID 为 `lovicsbettercommandblock`，Forge 为 `bettercommandblock`。Minecraft 版本与加载器都要匹配。旧 `.pvic` 可以保留，跨版本使用前先检查命令语法。

[编译与验证](编译与导出.md) · [反馈问题](https://github.com/LovrtuaftZ/lovicsbettercommandblock/issues)

- 作者 Lovic · [GitHub Issues](https://github.com/LovrtuaftZ/lovicsbettercommandblock/issues)
- [MIT License](LICENSE)
