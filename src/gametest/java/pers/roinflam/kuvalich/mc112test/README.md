# mc112test：1.12.2 的 GameTest 测试台

1.12.2 没有 GameTest。这里是一个同名的小框架，让 1.20.1 的用例只换导入和参数类型就能搬过来跑。整个包只在 `gametest` 源码集里，不进发布 jar；它本身是一个小模组（`kuvalichgametest`），不带 `-Dkuvalich.gametest=true` 启动时什么都不做。

## 运行

```
gradle runGameTestServer
gradle runGameTestServer -PgametestFilter=kl_mercy_core,kl_wiring
```

- 工作目录是 `run-gametest/`，里面要有 `eula.txt`（`eula=true`）。`server.properties` 建议设 `online-mode=false`、`difficulty=2`、`gamemode=1`，和 1.20.1 测试世界一致。
- 每次开服都会删掉并重建 `run-gametest/kuvalich-gametest/`（超平坦、不生成结构），`server.properties` 里的世界名和地形设置不起作用。
- 跑完写 `run-gametest/gametest-report.xml`（JUnit 格式），然后停服，进程退出码 = 必过用例的失败条数 + 错误条数（没跑完的、登记出错的），超过 250 条时报 250。可选用例（`required = false`）的失败记成 `skipped`，不计入退出码。
- 过滤条件是逗号分隔的前缀，batch 名或测试名以其中任何一个开头就跑。不给过滤条件时跑全部用例，但不跑测试台自检（batch 以 `mc112test_` 开头）；`-PgametestFilter=mc112test_` 只跑自检，预期 7 条里失败 2 条（一条必败、一条必超时），退出码 2。
- 系统属性：`kuvalich.gametest`（开关）、`kuvalich.gametest.filter`（过滤）、`kuvalich.gametest.report`（报告路径，默认工作目录下的 `gametest-report.xml`）。
- ForgeGradle 合并出来的 Forge jar 里 `Side` 枚举多一个 `BUKKIT`，开发服会在 `NetworkRegistry.newChannel` 空指针；把 Forge universal jar 里的 `Side`、`SideOnly` 两个类放到运行类路径最前面即可。

## 从 1.20.1 搬用例

导入换成本包的同名类：`GameTest`、`GameTestHelper`、`GameTestSequence`、`GameTestAssertException`、`BeforeBatch`、`AfterBatch`（以上原在 `net.minecraft.gametest.framework`），`GameTestHolder`、`PrefixGameTestTemplate`（原在 `net.minecraftforge.gametest`）。注解的属性名和默认值不变，测试名、模板名、batch 的分法和 1.20.1 相同（`@PrefixGameTestTemplate(false)` 时测试名就是小写的方法名）。

`GameTestHelper` 的方法同名、参数顺序不变，只换参数类型：

| 1.20.1 | 1.12.2 |
|---|---|
| `ServerLevel getLevel()` | `WorldServer getLevel()` |
| `Vec3` / `BlockState` | `Vec3d` / `IBlockState` |
| `spawn(EntityType<E>, Vec3)` 等 | `spawn(Class<E>, Vec3d)` 等，实体按注册的类造 |
| `Player makeMockPlayer()` | `EntityPlayer makeMockPlayer()`，见下面的假玩家 |
| `@BeforeBatch` / `@AfterBatch` 方法 `(ServerLevel)` | `(WorldServer)` |

1.20.1 用例用到的 21 个方法都有：`assertTrue`、`assertFalse`、`assertBlock`、`fail`、`succeed`、`succeedWhen`、`runAfterDelay`、`onEachTick`、`failIfEver`、`startSequence`、`getTick`、`getLevel`、`setBlock`、`spawn`、`absolutePos`、`absoluteVec`、`relativePos`、`forEveryBlockInStructure`、`makeMockPlayer`；另有 `succeedIf`、`succeedOnTickWhen`、`runAtTickTime`、`failIf`、`relativeVec`、`getBlockState`、`getBlockEntity`、`assertBlockState`、`randomTick`、`makeMockSurvivalPlayer`。序列（`thenWaitUntil`、`thenIdle`、`thenExecute`、`thenExecuteAfter`、`thenExecuteFor`、`thenSucceed`、`thenFail`、`thenTrigger`）的判法逐行照 1.20.1。

## 测试世界和场地

- 超平坦：基岩 y = 0，泥土 y = 1～2，草方块 y = 3。难度普通，世界默认游戏模式创造，关闭生物自然生成，天气固定晴天，和 1.20.1 测试世界相同。
- 只有空模板 `empty`（5×4×5，全是空气）；别的模板名的用例直接记失败。不转向（`rotationSteps` 只能是 0），不支持 `attempts`、`requiredSuccesses`。
- 每条用例一块场地，结构方块放在场地原点（相对坐标 0, 0, 0），场地每排 8 块、间距 64 格。开跑前照 1.20.1 的范围清场：原点往外 x −2～+7、z −3～+7、y −3～+23，原点以下三层恢复成泥土、泥土、基岩（和 1.20.1 一样，相对 y = −1 是泥土），范围内的非玩家实体去掉。`forEveryBlockInStructure` 遍历 x 0～4、y 1～4、z 0～4，和 1.20.1 相同。
- 测试世界不存盘：1.12.2 自动保存时会把没有玩家看着的区块排进卸载队列，跑到一半的场地会被卸掉。要测存盘的用例自己把 `WorldServer.disableLevelSaving` 改回 false，用完改回 true。
- 没有真玩家时 1.12.2 的世界过 300 tick 就不再更新实体；运行器每 tick 把这个计数清零，实体始终在更新（1.20.1 的场地是强制加载的，也一直更新）。
- 场地周围的区块在开跑时加载，之后一直不卸。

## 假玩家

| 写法 | 1.12.2 的情况 | 怎么办 |
|---|---|---|
| `h.makeMockPlayer()` | 测试台的假玩家（`FakePlayer`），不进世界，没有网络连接；`isCreative()` 为 true，能力里的创造标记仍是关的（和 1.20.1 一样）；`makeMockSurvivalPlayer()` 是非创造的同款 | 只拿来摆物品栏、当攻击者算数值 |
| 假玩家受伤 | `FakePlayer.isEntityInvulnerable` 恒为 true，打不疼 | 要挨打、要死的用 `MockPlayers.joinServer` 造的真玩家，或用生物 |
| 假玩家收包、传送 | 连接是 null：发包的地方空指针（`setPositionAndUpdate`、`connection.*`）；上药水不会崩（回调换成了生物那一份），但药水不同步给任何客户端 | 用 `setPosition`；要收包、要传送的用真玩家 |
| 玩家 tick | 两种玩家默认都不跑玩家 tick，和 1.20.1 一样（1.20.1 测试玩家的连接不在服务器的连接表里，`doTick` 从来不调）：不发 `PlayerTickEvent`，攻击冷却不涨 | 要它每 tick 发 `PlayerTickEvent` 的 START / END 并让冷却每 tick 加一，调 `MockPlayers.tickHooks(h, player)`，到用例结束自动停；只发事件，不回血、不饿、不推进药水计时 |
| 蓄力 | 1.20.1 用反射写 `attackStrengthTicker` | 换成 `MockPlayers.setSwingTicks(entity, n)` / `readySwing(entity)`（写 `ticksSinceLastSwing`，100 = 满蓄力，0 = 刚出过手）；开着 `tickHooks` 又要「上一 tick 的蓄力」也是某个值时，用 `MockPlayers.fixSwingTicks(player, n)` 钉住 |
| 1.20.1 的 `new ServerPlayer` + `EmbeddedChannel` + `placeNewPlayer` | 对应 `MockPlayers.joinServer(world, profile)`：挂一条内存连接走完整登录（读玩家数据、进世界、发登录事件），游戏模式取世界默认（创造），要生存自己 `setGameType`；登录后 60 tick 内不受伤（和 1.20.1 一样）；用完 `MockPlayers.leaveServer(player)` | 发给它的原版包写进内存通道后每 tick 清掉；本模组的自定义包找不到 FML 的分发器，直接不发，不会报错 |
| 玩家在别的维度 | `joinServer` 进的是玩家数据里的维度，新玩家是主世界 | 要去别的维度在用例里自己换 |
| 随机刻 | 1.12.2 只给玩家看着的区块做随机刻，场地里没有玩家时作物、草不会自己长（1.20.1 强制加载的场地会） | 要随机刻的用 `h.randomTick(pos)` 手动推 |

## 和 1.20.1 不一样的地方

- 同一 tick 到点的几个 `runAfterDelay` 按登记顺序跑（1.20.1 按哈希表的顺序，先后不定）；在一个定时任务里再登记的、当 tick 就到点的任务，下一 tick 才跑。
- 序列里抛出的非断言异常、`@BeforeBatch` / `@AfterBatch` 抛的异常，1.20.1 会把整个服带崩；这里只记这一条失败（组前后方法的异常在报告里记一条错误），后面的照跑。
- 场地间距 64 格（1.20.1 是 9～10 格）；场地旁边不放信标、讲台、命令方块和按钮。
- 报告的 `classname` 写测试类的全名（1.20.1 写模板名），另加 `batch` 属性和失败时的调用栈。
