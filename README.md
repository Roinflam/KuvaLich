<div align="center">

<img src="https://cdn.modrinth.com/data/cached_images/1cd701917b3f414b4d367cfe209cd7d9a4eb42dc.jpg" alt="Kuva Lich" width="800">

# Kuva Lich | 赤毒玄骸

[![CurseForge Downloads](https://cf.way2muchnoise.eu/full_kuvalich_downloads.svg?badge_style=for_the_badge)](https://www.curseforge.com/minecraft/mc-mods/kuvalich)
[![Modrinth Downloads](https://img.shields.io/modrinth/dt/kuvalich?style=for-the-badge&logo=modrinth&label=Modrinth)](https://modrinth.com/mod/kuvalich)
[![MC Version](https://img.shields.io/badge/Minecraft-1.21.1-brightgreen?style=for-the-badge&logo=minecraft)](https://minecraft.net)
[![NeoForge](https://img.shields.io/badge/NeoForge-21.1.265+-orange?style=for-the-badge)](https://neoforged.net)
[![Fabric](https://img.shields.io/badge/Fabric-0.17.0+-dbd0b4?style=for-the-badge)](https://fabricmc.net)
[![License](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-lightgrey?style=for-the-badge)](LICENSE)

[![GitHub](https://img.shields.io/badge/GitHub-Roinflam-181717?style=for-the-badge&logo=github)](https://github.com/Roinflam)
[![Bilibili](https://img.shields.io/badge/Bilibili-@Roinflam-00A1D6?style=for-the-badge&logo=bilibili)](https://space.bilibili.com/285030707/)

</div>

<details open>
<summary><h2>English</h2></summary>

**Kuva Lich** is a combat and progression mod for Minecraft 1.21.1 (NeoForge and Fabric), 1.20.1 (Forge and Fabric) and 1.12.2 (Forge), modeled on the Kuva Lich system of *Warframe*. Every player raises a personal Lich and can only finish it by placing three Requiem cards in the right order. Mods fit any weapon: vanilla swords and bows, TACZ guns and weapons from other mods.

| Minecraft | Loader / Java | Install on | Dependencies |
|---|---|---|---|
| 1.21.1 | NeoForge 21.1.265 or newer, Java 21 | Client and server | None (GeckoLib and Cloth Config API are bundled) |
| 1.21.1 | Fabric Loader 0.17.0 or newer, Java 21 | Client and server | Fabric API 0.116.18 or newer (GeckoLib, Cloth Config API and Forge Config API Port are bundled) |
| 1.20.1 | Forge 47.x, Java 17 | Client and server | None (GeckoLib and Cloth Config API are bundled) |
| 1.20.1 | Fabric Loader 0.16.14 or newer, Java 17 | Client and server | Fabric API 0.92.6 or newer (GeckoLib, Cloth Config API and Forge Config API Port are bundled) |
| 1.12.2 | Forge 14.23.5.2855 or newer, Java 8 | Client and server | MixinBooter 11.18 or newer (12.4 recommended), GeckoLib 3.0.31 |

This branch holds the 1.21.1 version. The 1.20.1 and 1.12.2 versions are on their own branches. All cards and screenshots on this page are from the 1.20.1 version. The 1.21.1 version has the same content, and the Kuva ranged weapons are available on NeoForge only.

On NeoForge 1.21.1 and Forge 1.20.1, TACZ and Curios are optional. Without TACZ, the gun stats and the Kuva ranged weapons are not available. Without Curios, the Curios slot bonuses do not appear. On NeoForge, only TACZ 1.2.0-hotfix2 is supported, and Curios must be 9.5.1 or newer.

### 1.21.1 version

- Gameplay, values, config files, language files, the Field Guide, commands and key bindings are the same as in the 1.20.1 version.
- The Fabric version requires Fabric API. GeckoLib, Cloth Config API and Forge Config API Port, which reads the config files, are bundled and need no separate installation. It does not include the TACZ and Curios integrations or the Kuva ranged weapons, and guide entries about them are hidden.
- The config files have the same names, keys and values on NeoForge and Fabric, so a config folder can be moved between them.
- NeoForge and Fabric cannot connect to each other, and neither can connect to 1.20.1. Clients and servers must use the same Minecraft version and loader.
- Player data of this mod is stored in the same place on both loaders, so a world can be opened with either one.
- 1.20.1 worlds, from Forge or Fabric, can be opened directly. Items, entities and player data of this mod are converted when the world loads. Back up the world first.
- The remaining differences from the 1.20.1 version are listed in the changelog.

### Mod cards

Hovering a mod in an inventory unfolds it into a full card. Frames come in six tiers, and each of the 498 cards has its own cover image staged in game.

![Six card tiers](https://cdn.modrinth.com/data/cached_images/22269b5944527443e2ea7fe3ded873373698d4bd.jpg)
*Bronze, Silver, Gold, Prime, Riven and Executioner*

### Veiled mods

Dropped mods start veiled and are revealed with a right-click in the main hand. Riven stats are fully random and can be rerolled with Kuva at the Requiem Forge.

![Veiled mod cards](https://cdn.modrinth.com/data/cached_images/63f8ed5781641f2ecbdfff92874b0a9815bad754.jpg)

### Warframe mods

Warframe mods go on the player through the Requiem Warframe Arsenal. No armor is needed.

![Warframe mod cards](https://cdn.modrinth.com/data/cached_images/82b47ef6ee41f76cbfc06de20c1b92f5692c6f5c.jpg)

### Weapon panel

Any item that receives a base panel at the Requiem Forge accepts weapon mods. The tooltip panel lists the final stats, kill stacks, element combinations and installed mods.

![Weapon tooltip panels](https://cdn.modrinth.com/data/cached_images/b694207f55c7d5c31e92aeda560bba0973cedaa4.png)
*Left: Kuva Shildeg with eight mods. Right: a diamond sword with three.*

### Kuva weapons

The mod includes 14 melee weapons, each with its own three-hit combo, passive and ground slam. Six of them also have a charged attack.

With TACZ installed, the 1.20.1 Forge and 1.21.1 NeoForge versions add 19 Kuva ranged weapons. Liches can carry them in battle, and vanquishing a Lich grants its weapon. The Fabric and 1.12.2 versions include the melee weapons only.

### A personal Lich

While a player has no Lich, a Kuva Larvling appears from time to time. Executing it gives birth to a Lich with its own name, weapon, element, personality and rank. The Lich Profile (default `K`) shows everything about it.

![Lich Profile](https://cdn.modrinth.com/data/cached_images/f2e61d3bcbe847419ed2ff6eb0001499c1d4f7cb.jpg)

### Mercy

A Lich has three health segments. Each time one empties it goes down, and the Mercy key (default `X`) checks the next Requiem card. Eight finishers are drawn at random, never the same one twice in a row for the same player.

![A Mercy finisher](https://cdn.modrinth.com/data/cached_images/7fb42b8ce6bd5c1170521fe8690c571a31e1eb60.jpg)

### Convert or Vanquish

When all three cards are right, the final execution pauses: vanquish the Lich for its rewards, or convert it into an ally.

### Ephemera

A Lich has a 20% chance to carry an Ephemera, granted when the Lich is finished. There are 18 styles, each with a different form under each of the seven elements. Ephemera are cosmetic only.

![Ephemera](https://cdn.modrinth.com/data/cached_images/c06f51b5156e8f34663cd8c30f26c7d5eb412b74.jpg)

### For server owners and modpack makers

- **Config files:** `config/kuvalich-common.toml` holds the gameplay values (spawning, decryption, Lich stats, Mercy, allies, Ephemera); `config/kuvalich-modules.toml` adjusts the values of every built-in mod card and defines custom ones; `kuvalich-tooltip.toml` holds client display options.
- **Config screen:** select Kuva Lich in the Mods list and click *Config*. On Fabric, the Mods list is provided by Mod Menu.
- **Spawning:** spawn weight, nearby limit, count radius and minimum spacing are set separately for Liches and Thralls.
- **Toggles:** Mercy kills, conversion, allies and Lich personalities can each be turned off; the guide follows those settings.
- **Commands:** operators can use `/kuvalich` to inspect and adjust each player's Lich, roster and pending items.

### FAQ

**Do I need to have played Warframe?**
No. The Field Guide explains every system from the start; players who know Warframe will simply recognize more of it.

**Can weapons from other mods take mods?**
Yes. Any item can be consecrated at the Requiem Forge, including weapons from SlashBlade, gun mods and magic mods.

**Does the server need it?**
Yes, install it on both the client and the server. It also works in single player.

**Can I put it in a modpack?**
Yes, no need to ask. Please credit the author; commercial use is not allowed (see the license below).

**Anything to know before updating?**
Back up your config folder first, and update the client and the server together. The changelog of each version lists what changed.

### Building from source

This branch builds the 1.21.1 version. The project has three Gradle modules: `common` holds the shared code and resources, and `neoforge` and `fabric` hold the code specific to each loader.

<details>
<summary><b>Prerequisite: the TACZ jar</b></summary>

**TACZ** (*Timeless and Classics Zero*) is a compile-time dependency of the `neoforge` module, which references `com.tacz`, so its jar is needed to compile. At runtime TACZ is optional (`type="optional"` in `neoforge.mods.toml`). It is not pulled from Maven; `neoforge/build.gradle` reads it from a local folder:

```groovy
compileOnly files("libs/${rootProject.tacz_jar}")
```

If the file is missing, the build fails with `package com.tacz does not exist`.

1. Get the TACZ NeoForge jar for 1.21.1 from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/tacz) or [Modrinth](https://modrinth.com/mod/tacz).
2. Put it into `neoforge/libs/`. This repository is built against `tacz-neoforge-1.21.1-1.2.0-hotfix2.jar`; the file name is set by `tacz_jar` in `gradle.properties`.
3. Build with a local Gradle **8.12.1** (the version in `gradle/wrapper/gradle-wrapper.properties`; the repository ships no `gradlew` script):
   ```bash
   gradle build
   ```
   The NeoForge jar is written to `neoforge/build/libs/` and the Fabric jar to `fabric/build/libs/`.

Everything else (NeoForge, ModDevGradle, Fabric Loader, Fabric Loom, Fabric API, GeckoLib, Cloth Config API, Forge Config API Port, Curios, MixinExtras and so on) is resolved from Maven. Gradle and the mod both use **JDK 21**.

</details>

[Source code](https://github.com/Roinflam/KuvaLich) · [Issues](https://github.com/Roinflam/KuvaLich/issues) · [MC百科](https://www.mcmod.cn/class/14140.html)

### License and credits

- Licensed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) (full text: [LICENSE](LICENSE)): free to use, modify and include in modpacks; no commercial use; redistributed or modified versions must credit the original author (Roinflam), state what was changed, and use the same license.
- Warframe is a trademark of Digital Extremes Ltd. Kuva Lich and the other names and concepts from Warframe referenced in this mod belong to their respective owners. This is an unofficial fan-made mod and is not affiliated with or endorsed by Digital Extremes.
- [GeckoLib](https://github.com/bernie-g/geckolib) (MIT) and [Cloth Config API](https://github.com/shedaniel/cloth-config) by shedaniel (GNU LGPLv3) are bundled unmodified as separate jar-in-jar files in both the NeoForge jar (under `META-INF/jarjar/`) and the Fabric jar (under `META-INF/jars/`).
- The Fabric jar also bundles [Forge Config API Port](https://github.com/Fuzss/forgeconfigapiport) by Fuzss, unmodified, to read the config files. It is licensed under MPL-2.0. The classes it takes from Forge are licensed under LGPL-2.1-only, and the [Night Config](https://github.com/TheElectronWill/night-config) library by TheElectronWill that it includes is licensed under LGPL-3.0.
- The bundled libraries keep their own licenses and can be replaced with other compatible builds.
- Sound sources are listed in [SOUND-SOURCES.md](SOUND-SOURCES.md); the card font license is in [`ofl.txt`](common/src/main/resources/assets/kuvalich/font/hover_card/ofl.txt).
- Special thanks to 白狐大小姐.

</details>

<details>
<summary><h2>中文</h2></summary>

**赤毒玄骸**是 Minecraft 1.21.1（NeoForge 与 Fabric）、1.20.1（Forge 与 Fabric）和 1.12.2（Forge）的战斗与成长模组，按《星际战甲》的赤毒玄骸系统制作。每名玩家会培养出一只专属玄骸，只有按正确顺序摆好三张安魂卡并依次处决，才能将其终结。模组卡可以装在任何武器上，包括原版武器、TACZ 枪械和其他模组的武器。

| Minecraft | 加载器 / Java | 安装位置 | 前置 |
|---|---|---|---|
| 1.21.1 | NeoForge 21.1.265 及以上，Java 21 | 客户端和服务端 | 无（已内置 GeckoLib 与 Cloth Config API） |
| 1.21.1 | Fabric Loader 0.17.0 及以上，Java 21 | 客户端和服务端 | Fabric API 0.116.18 及以上（已内置 GeckoLib、Cloth Config API 与 Forge Config API Port） |
| 1.20.1 | Forge 47.x，Java 17 | 客户端和服务端 | 无（已内置 GeckoLib 与 Cloth Config API） |
| 1.20.1 | Fabric Loader 0.16.14 及以上，Java 17 | 客户端和服务端 | Fabric API 0.92.6 及以上（已内置 GeckoLib、Cloth Config API 与 Forge Config API Port） |
| 1.12.2 | Forge 14.23.5.2855 及以上，Java 8 | 客户端和服务端 | MixinBooter 11.18 及以上（推荐 12.4）、GeckoLib 3.0.31 |

本分支为 1.21.1 版，1.20.1 版和 1.12.2 版各在其分支中。页面中的卡片和截图均来自 1.20.1 版。1.21.1 版内容相同，其中赤毒远程武器仅限 NeoForge 版。

1.21.1 NeoForge 版和 1.20.1 Forge 版中，TACZ 和 Curios 为可选联动，未安装 TACZ 时没有枪械词条和赤毒远程武器，未安装 Curios 时没有饰品栏加成。NeoForge 版仅支持 TACZ 1.2.0-hotfix2，Curios 需为 9.5.1 或更高版本。

### 1.21.1 版

- 玩法、数值、配置文件、语言文件、冒险指南、指令和按键与 1.20.1 版相同。
- Fabric 版必须安装 Fabric API。GeckoLib、Cloth Config API 以及读取配置文件用的 Forge Config API Port 均已内置，无需另装。Fabric 版不含 TACZ 与 Curios 联动和赤毒远程武器，冒险指南中的相关条目不显示。
- 配置文件的文件名、键和取值在 NeoForge 版与 Fabric 版之间相同，配置文件夹可以互相使用。
- NeoForge 版与 Fabric 版不能互相联机，也不能与 1.20.1 版联机，客户端与服务端须使用同一游戏版本和同一加载器。
- 本模组的玩家数据在两个加载器上保存在同一位置，同一存档可以换用另一加载器打开。
- 1.20.1 的存档（Forge 版或 Fabric 版）可以直接打开，本模组的物品、实体和玩家数据在载入时自动转换。升级前请先备份存档。
- 与 1.20.1 版的其余差异见更新日志。

### 模组卡

鼠标停在模组卡上，图标原地展开成完整的卡。边框分青铜、白银、黄金、Prime、裂罅、执刑官六档，498 张卡各有一张游戏内摆拍的卡面。

![六档模组卡](https://cdn.modrinth.com/data/cached_images/34aa2dcabfcc6e30fd81e66f514f5b53756d9d56.jpg)
*青铜、白银、黄金、Prime、裂罅、执刑官*

### 未揭示的模组

掉落的模组卡起初没有揭示，主手持握时按右键即可揭示。裂罅模组揭示后词条完全随机，可在安魂之融中用赤毒重洗。

![未揭示的模组卡](https://cdn.modrinth.com/data/cached_images/9082aac334f01c59e510363767d4749671519622.jpg)

### 战甲模组

战甲模组装在玩家身上，放进安魂之战甲军械库即可生效，不需要穿盔甲。

![战甲模组卡](https://cdn.modrinth.com/data/cached_images/ff8d4f510acb2399230d14f2dc2f469b8c897f17.jpg)

### 武器面板

任何物品在安魂之融中获得基础面板后，都可以安装武器模组。悬浮面板列出最终数值、击杀叠层、元素组合和已装模组。

![武器悬浮面板](https://cdn.modrinth.com/data/cached_images/4f587ce050a8859f4e6b860e2392f04a811441ae.png)
*左：赤毒希尔德，装满八张模组；右：装了三张模组的钻石剑*

### 赤毒武器

模组包含 14 件近战武器，每件都有三段连击、被动效果和下坠重击，其中六件可以蓄力攻击。

安装 TACZ 后，1.20.1 Forge 版和 1.21.1 NeoForge 版会加入 19 件赤毒远程武器。玄骸可以持有这些武器作战，消灭玄骸后获得其武器。Fabric 版和 1.12.2 版只有近战武器。

### 专属玄骸

玩家没有玄骸时，赤毒幼体会不时出现。处决幼体后诞生一只专属玄骸，带有名字、武器、元素、性格和等级。玄骸档案（默认 `K`）显示它的全部情报。

![玄骸档案](https://cdn.modrinth.com/data/cached_images/7bcecb77d890467a560823328c1510a16159fbde.jpg)

### 怜悯之击

玄骸血条分三段，每段打空时倒地，按怜悯之击（默认 `X`）依次验证安魂卡。处决共有八套动作，同一名玩家不会连续抽到同一套。

![怜悯之击](https://cdn.modrinth.com/data/cached_images/7fb42b8ce6bd5c1170521fe8690c571a31e1eb60.jpg)

### 感化或消灭

三张安魂卡全部正确时，最后一次处决会停下来，由玩家选择消灭玄骸领取奖励，或将其感化为盟友。

![感化或消灭](https://cdn.modrinth.com/data/cached_images/59626026649b29ef2ba15bdfebd1c39fa343c3de.jpg)

### 幻纹

每只玄骸有 20% 的几率带有幻纹，终结它即可获得。幻纹共 18 款，在七种元素下各有不同形态，只改变外观。

![幻纹](https://cdn.modrinth.com/data/cached_images/c06f51b5156e8f34663cd8c30f26c7d5eb412b74.jpg)

### 服主与整合包作者

- **配置文件**：`config/kuvalich-common.toml` 为玩法数值（生成、解密、玄骸面板、处决、盟友、幻纹等）；`config/kuvalich-modules.toml` 可统一调整全部内置模组卡的数值，也可新建自定义模组卡；`kuvalich-tooltip.toml` 为客户端显示设置；
- **配置界面**：在「模组」列表中选中 KuvaLich，点击「配置」打开，Fabric 版的模组列表由 Mod Menu 提供；
- **生成**：赤毒玄骸和赤毒奴仆的生成权重、附近数量上限、统计半径和最小间距分别设置；
- **开关**：怜悯之击、感化、盟友和玄骸性格均可单独关闭，冒险指南的内容随之变化；
- **指令**：`/kuvalich` 系列管理指令可查看和调整每名玩家的玄骸、盟友名册和待领取物品。

### 常见问题

**没有玩过《星际战甲》能否上手？**
可以。冒险指南从头讲解全部玩法，玩过《星际战甲》的玩家会更熟悉其中的设定。

**其他模组的武器能否安装模组？**
可以。任何物品都可以在安魂之融中开光，包括拔刀剑、枪械和魔法类模组的武器。

**服务器能否使用？**
可以，客户端和服务端都需要安装。

**可以加入整合包吗？**
可以，无需另行询问；请注明原作者，不得用于商业用途（见下方许可与声明）。

**更新前需要注意什么？**
建议先备份 config 文件夹，客户端和服务端一同更新。各版本的改动见更新日志。

### 从源码构建

本分支构建 1.21.1 版。项目分三个 Gradle 模块：`common` 存放两个加载器共用的代码和资源，`neoforge`、`fabric` 分别存放各加载器专属的代码。

<details>
<summary><b>前置：TACZ 的 jar</b></summary>

**TACZ**（*Timeless and Classics Zero*）是 `neoforge` 模块的编译期依赖：该模块引用了 `com.tacz`，编译时需要它的 jar；运行时 TACZ 是可选联动（`neoforge.mods.toml` 里 `type="optional"`）。它不从 Maven 拉取，`neoforge/build.gradle` 从本地目录读取：

```groovy
compileOnly files("libs/${rootProject.tacz_jar}")
```

文件缺失时构建会报 `package com.tacz does not exist`。

1. 从 [CurseForge](https://www.curseforge.com/minecraft/mc-mods/tacz) 或 [Modrinth](https://modrinth.com/mod/tacz) 获取 1.21.1 的 TACZ NeoForge 版 jar。
2. 放进 `neoforge/libs/` 目录。本仓库对应的版本是 `tacz-neoforge-1.21.1-1.2.0-hotfix2.jar`，文件名由 `gradle.properties` 的 `tacz_jar` 指定。
3. 用本机 Gradle **8.12.1**（`gradle/wrapper/gradle-wrapper.properties` 里写的版本；仓库内没有 `gradlew` 脚本）构建：
   ```bash
   gradle build
   ```
   NeoForge 版产物位于 `neoforge/build/libs/`，Fabric 版产物位于 `fabric/build/libs/`。

其余依赖（NeoForge、ModDevGradle、Fabric Loader、Fabric Loom、Fabric API、GeckoLib、Cloth Config API、Forge Config API Port、Curios、MixinExtras 等）都由 Gradle 从 Maven 解析。Gradle 和模组都使用 **JDK 21**。

</details>

[源代码](https://github.com/Roinflam/KuvaLich) · [问题反馈](https://github.com/Roinflam/KuvaLich/issues) · [MC百科](https://www.mcmod.cn/class/14140.html)

### 许可与声明

- 本模组采用 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.zh-hans)（知识共享 署名-非商业性使用-相同方式共享 4.0 国际）协议，全文见 [LICENSE](LICENSE)：可以免费使用、修改、加入整合包；不得用于商业用途；转载或发布修改版需署名原作者 Roinflam、注明改动，并沿用同一协议；
- 《Warframe》（星际战甲）是 Digital Extremes Ltd. 的商标。本模组中引用的赤毒玄骸等游戏名称和设定，版权归各自权利人所有。本模组为非官方同人作品，与 Digital Extremes 无关联，也未获其认可；
- [Cloth Config API](https://github.com/shedaniel/cloth-config)（作者 shedaniel，GNU LGPLv3 许可）和 [GeckoLib](https://github.com/bernie-g/geckolib)（MIT 许可）均未作修改，以独立 jar-in-jar 的形式内嵌于 NeoForge 版（位于 `META-INF/jarjar/`）和 Fabric 版（位于 `META-INF/jars/`）的 jar；
- Fabric 版另内嵌 Fuzss 的 [Forge Config API Port](https://github.com/Fuzss/forgeconfigapiport)，未作修改，用于读取配置文件。该库采用 MPL-2.0 许可，其中取自 Forge 的类采用 LGPL-2.1-only 许可，其附带的 TheElectronWill 的 [Night Config](https://github.com/TheElectronWill/night-config) 采用 LGPL-3.0 许可；
- 以上内嵌库沿用各自的许可证，可自行替换为其它兼容版本；
- 音效来源见 [SOUND-SOURCES.md](SOUND-SOURCES.md)，卡面字体许可见 [`ofl.txt`](common/src/main/resources/assets/kuvalich/font/hover_card/ofl.txt)；
- 特别鸣谢白狐大小姐。

</details>
