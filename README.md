# Capsule Arena

Room and match add-on for Minecraft Java 1.21.1 and NeoForge 21.1. Install this JAR and Capsule Arena Combat Port on the server and on every participating client. Use matching versions. The mod ID is `capsulearena_matches`. The original registry ID `capsulearena` belongs to the framework.

In Creative mode, dismount and stand on open, level ground. Press **B** (rebindable in Controls) to create a room. Nearby players in the same dimension can use **B → Join a room**. Select your mech and team. Wait for the other players to ready up, then launch. **B** during battle opens the match panel. Closing the window keeps your seat. Use **Leave** to exit. The host can start another round after results.

创造模式下先离机，在开阔平地按 **B** 建房，按键可在设置里改。相同维度的朋友在房主附近按 **B → 加入房间**，选择机体、分队并准备。房主点击出击。战斗中按 **B** 可查看对局并离开。关闭窗口会保留席位，退房请用「离开房间」。结算后房主可再来一局。

| Mode | 玩法 |
| --- | --- |
| Team battle | 团队计时赛，按击坠星数结算 |
| Deathmatch | 死亡竞赛，使用现有出击消耗与复活规则 |
| Free for all | 个人战，无需分队 |
| Leader battle | 队长战，沿用队长分配与计分规则 |
| Grid battle | 战舰对战，选择母舰和出击位，被击坠后用数字键选择 |
| Tag battle | 接力战，选择母舰并配置多台机体，战斗中用 Tab 切换 |
| AI practice | 加装 Capsule Arena AI 后显示，默认每位玩家对应一台敌方机器人 |

The built-in mechs work without importing content. Grid and Tag use an explicit local carrier preset if the collection supplies no ship table. If an external ship table exists, its rows and validation take precedence. A collection can also bring match music. See [Match presentation](docs/MATCH_PRESENTATION.md).

内容包可以附带对战音乐，格式见[对战音乐说明](docs/MATCH_PRESENTATION.md)。团队模式的结算会记录每位玩家的星数、击坠、辅助和坠机。房间最多 12 人。

## Windows / 界面

The room windows are drawn with Minecraft's own container, slot, button and tab art, and show the units in 3D. A resource pack that restyles inventories and buttons restyles them too. The [translations](src/main/resources/assets/capsulearena_matches/lang) can be replaced by a resource pack.

界面使用 Minecraft 自带的容器、格子、按钮和标签页，机体以 3D 模型显示。修改物品栏和按钮的资源包会同时作用于这些窗口。选机页可以搜索名称或编号。

Another mod can add a page to the first window with `RoomMenuTab.register` during client setup.

## Build

Use Java 21. This repository builds on its own against the framework archive named by `framework_version` in `gradle.properties`. Put `capsulearena-<version>.jar` in `libs/`, or pass `-Pcapsulearena_jar=<path>`, then run `./gradlew build`. A framework checkout beside this one is also searched.

With the framework and Capsule Arena AI checked out side by side, `./gradlew verifySplit` from the framework root checks all three artifacts together.

Code is distributed under Apache-2.0. See [NOTICE](NOTICE).
