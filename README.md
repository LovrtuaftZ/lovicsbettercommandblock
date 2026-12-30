# Lovic's Better Command Block

[![English](https://img.shields.io/badge/lang-English-blue)](./README.md)
[![简体中文](https://img.shields.io/badge/lang-简体中文-red)](./README_zh.md)

[Download 1.2.0](https://github.com/LovrtuaftZ/lovicsbettercommandblock/releases/tag/v1.2.0) · [Report an issue](https://github.com/LovrtuaftZ/lovicsbettercommandblock/issues) · [MIT License](LICENSE)

Write and test commands in Minecraft. Edit a block in your hand, check its activation settings and save the command as a template for another build.

![Command editor showing syntax highlighting, execution settings and output](docs/images/command-editor.png)

## Choose one file

| Minecraft Java Edition | Loader | BCB 1.2.0 |
| --- | --- | --- |
| 26.1.2 | Fabric + Fabric API | `lovicsbettercommandblock-26.1.2-fabric-1.2.0.jar` |
| 1.20.1 | Fabric + Fabric API | `lovicsbettercommandblock-1.2.0.jar` |
| 1.20.1 | Forge 47.x | `bettercommandblock-1.2.0.jar` |

Close the game and move older copies out of `mods`. Use Java 25 for 26.1.2 and Java 17 or later for 1.20.1. Install the matching build on the server for full support, including custom names. To run command blocks on a dedicated server, set `enable-command-block=true`.

## Try a preset

1. In Creative mode with command block permissions, press `\`. Press **Ctrl + F** and search for `gametime`.
2. Click **Game time query**. Middle-click with the item in hand, or place the block and right-click it.
3. Change `time query gametime` to `time query daytime`. Try typing `ti` and pressing Tab. Save the edit.
4. Power the impulse block with a button. Open it again to check the output. Use the export action to keep a copy of your command.

## Presets and optional VicColor integration

![Command Presets with Particle Studio available in the top bar](docs/images/presets.png)

| Installed mods | Press `\` in the world |
| --- | --- |
| BCB | Open Command Presets with folder and export actions |
| BCB and a compatible VicColor 2.0.0 build | Open Command Presets and select **Particle Studio**. Press Esc to return to the same search |
| VicColor | Open Particle Studio directly |

The two mods share one binding. When both are installed, change the BCB binding in **Options → Controls**. With VicColor, `/vicpreview` opens the studio and `/vicpreview menu` opens particle presets. The import screen stays focused on editing commands.

## Editing shortcuts

| Action | Control |
| --- | --- |
| Find a template by name or command | Ctrl + F in Command Presets. Right-click the search field to clear it |
| Complete a command or undo a change | Tab or Ctrl + Z in the editor |
| Leave focused editing | Esc |
| Edit a held command block or command block minecart | Middle-click. Hold Ctrl to use Pick Block instead |
| Inspect item details | Hold Ctrl over the item |
| Copy integer coordinates | Aim at a block and press Alt + C |

Long commands wrap in the editor. The command itself must fit on one line, within 32,500 UTF-16 units and the NBT string size limit. Custom names persist when saved. Aim at a named command block to view its label.

Use the import action to load a `.pvic` template into the editor. Check the name, command, mode, condition and redstone setting before saving. Exported files go to `config/viccolor/custom/`, including when BCB is installed alone. Filter by source or tag to find them again.

## Troubleshooting

**Editing is unavailable.** Check Creative mode and operator permissions, then wait for the server to return block data. If your held item, selected slot or permissions change during editing, copy your draft before reopening the intended item.

**Particle Studio is missing.** Open the main preset menu from the world. The button appears only when a compatible VicColor build is installed. Earlier builds may share the same version number.

**Upgrading from an older release.** Fabric uses the mod ID `lovicsbettercommandblock`. Forge uses `bettercommandblock`. Back up your templates and remove the previous JAR for that loader. Verify command syntax when moving presets between Minecraft versions.

## Release history

- **1.2.0** brings a shared editor design to Fabric 26.1.2, Fabric 1.20.1 and Forge 1.20.1, adds preset search and the optional Particle Studio shortcut, and protects drafts when the target changes.
- **1.1.1** added Alt + C for block coordinates.
- **1.1.0** added import and export, held-item editing and persistent custom names.

[Source and build instructions in Chinese](编译与导出.md) · [Chinese changelog](更新日志（面向用户）.md)

## License and support

- Lovic · [GitHub Issues](https://github.com/LovrtuaftZ/lovicsbettercommandblock/issues)
- [MIT License](LICENSE)

For bug reports, share only a redacted stack trace. Keep launcher reports, commands, player data and saves private.
