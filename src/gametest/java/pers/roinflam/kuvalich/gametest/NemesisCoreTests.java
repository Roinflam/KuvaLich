package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.BeforeBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.tileentity.MobSpawnerBaseLogic;
import net.minecraft.world.biome.Biome;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import net.minecraft.entity.EnumCreatureType;
import pers.roinflam.kuvalich.mc112.entity.MobSpawnType;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.nemesis.EncounterEnd;
import pers.roinflam.kuvalich.nemesis.LichDirector;
import pers.roinflam.kuvalich.nemesis.LichNames;
import pers.roinflam.kuvalich.nemesis.LichSpawner;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.SummonMode;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 专属玄骸服务端核心：诞生、一人一只、不自然生成、怒气到场、冷却、各种离场、不存盘、老存档补生、
 * 处决记录、一轮结束、读档清老玄骸、克隆、卡住换位
 *
 * <p>不放玄骸出来的测试放一个 batch（{@link #CORE}）；会放出玄骸的（它会追人、会走动）、
 * 改配置或难度的，各自单独一个 batch。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NemesisCoreTests {

    private static final String CORE = "kl_nemesis_core";
    private static final String ISO_ONE = "kl_nemesis_iso_onePerPlayer";
    private static final String ISO_HUNT = "kl_nemesis_iso_ownerHunt";
    private static final String ISO_SPAWNER = "kl_nemesis_iso_noNaturalOrSpawner";
    private static final String ISO_ARRIVAL = "kl_nemesis_iso_rageTriggersArrival";
    private static final String ISO_COOLDOWN = "kl_nemesis_iso_cooldownFloor";
    private static final String ISO_FAR = "kl_nemesis_iso_departWhenFar";
    private static final String ISO_DIM = "kl_nemesis_iso_departOnDimension";
    private static final String ISO_LOGOUT = "kl_nemesis_iso_departOnLogout";
    private static final String ISO_DEATH = "kl_nemesis_iso_departOnOwnerDeath";
    private static final String ISO_IDLE = "kl_nemesis_iso_departWhenIdle";
    private static final String ISO_IDLE_ENV = "kl_nemesis_iso_idleIgnoresEnvironment";
    private static final String ISO_ADMIN = "kl_nemesis_iso_departAdmin";
    private static final String ISO_STUCK = "kl_nemesis_iso_stuckRelocates";

    /** 改难度的 batch 收尾时改回去 */
    private static EnumDifficulty savedDifficulty;

    private NemesisCoreTests() {
    }

    // ==================== #1 诞生 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void birthBasics(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        h.assertTrue(card.hasLich(), "诞生后应当有玄骸");
        h.assertTrue(LichNames.isAllowed(card.getLichName()), "名字应当合规：" + card.getLichName());
        h.assertTrue(card.getLichGeneration() == 1, "第一只的代数应当是 1");
        h.assertTrue(LichDirector.stateOf(p) == LichState.STALKING, "刚诞生应当在跟踪：" + LichDirector.stateOf(p));
        h.assertTrue(Math.abs(card.getLichRage() - ModConfig.KUVA_LICH.lichBirthRage.get()) < 1.0E-4D,
                "刚诞生的怒气应当是 lichBirthRage");
        h.assertTrue(!card.getLichBirthBiome().isEmpty() && !card.getLichBirthDim().isEmpty(), "出生地应当记下");
        h.assertTrue(card.getLichWeapon() >= 0, "应当定下手里的武器");
        h.succeed();
    }

    /** 玄骸由幼体诞生，三条线索都在诞生之后揭：第一条也要加怒气 */
    @GameTest(template = "empty", batch = CORE)
    public static void firstClueAddsRage(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        h.assertTrue(LichDirector.birthNow(p), "应当能直接诞生");
        h.assertTrue(card.getUnlockedCardStatus() == 0, "诞生时还没揭线索（测试前提）");
        float rage = card.getLichRage();
        card.setDecryptionProgress(Math.max(0, ModConfig.KUVA_LICH.firstStage.get() - 1));
        card.addPotion(1);
        h.assertTrue(card.getUnlockedCardStatus() == 1, "这一点进度应当揭开第一条");
        LichDirector.onDecryptionProgress(p, card, 1, 0);
        double expect = ModConfig.KUVA_LICH.lichRagePerClueRevealed.get()
                + ModConfig.KUVA_LICH.lichRagePerProgressPoint.get();
        double delta = card.getLichRage() - rage;
        h.assertTrue(Math.abs(delta - expect) < 1.0E-3D,
                "第一条线索应当加 " + expect + " 怒气（" + rage + " → " + card.getLichRage() + "）");
        h.succeed();
    }

    // ==================== #2 同一个玩家同时最多一只 ====================

    @GameTest(template = "empty", batch = ISO_ONE, timeoutTicks = 100)
    public static void onePerPlayer(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        bornByProgress(p, card(p));
        h.assertTrue(LichDirector.summonNow(p, SummonMode.FRONT), "第一次立即召唤应当成功");
        h.assertTrue(!LichDirector.summonNow(p, SummonMode.FRONT), "已经在场时再召应当失败");
        h.assertTrue(!LichDirector.summonNow(p, SummonMode.HUNT), "已经在场时按狩猎召也应当失败");
        List<KuvaMasterEntity> mine = ownedBy(h.getLevel(), p);
        h.assertTrue(mine.size() == 1, "世界里这个主人的玄骸应当只有 1 只，实际 " + mine.size());
        KuvaMasterEntity lich = mine.get(0);
        h.assertTrue(lich.isOwner(p) && !lich.isWild(), "召出来的应当是他的、不是野生的");
        h.assertTrue(LichDirector.getLich(p).orElse(null) == lich, "导演记的应当就是这只");
        LichDirector.endEncounter(p, lich, EncounterEnd.ADMIN, false);
        h.assertTrue(lich.isDead, "不放演出的结束应当当场移除");
        h.succeed();
    }

    @AfterBatch(batch = ISO_ONE)
    public static void afterOne(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = ISO_HUNT, timeoutTicks = 140)
    public static void ownerHuntRespectsVisibility(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        bornByProgress(p, card(p));
        KuvaMasterEntity lich = summonFront(h, p);
        // 空甲隐身的发现距离约 6.72 格，固定到 10 格以免随机落点影响结果。
        lich.setLocationAndAngles(p.posX, p.posY, p.posZ + 10.0D, 0.0F, 0.0F);
        p.addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, 100));
        // 显式同步隐身标记，让测试不依赖假玩家的药水更新时机。
        p.setInvisible(true);
        // 测试区块开始更新实体的时刻可能晚于测试起点，按玄骸完成显形的时刻计时。
        long[] appeared = {-1};
        h.onEachTick(() -> {
            if (lich.isAppearing()) {
                h.assertTrue(h.getTick() < 60, "玄骸显形超时，实际年龄 " + lich.ticksExisted);
                return;
            }
            if (appeared[0] < 0) {
                appeared[0] = h.getTick();
            }
            long elapsed = h.getTick() - appeared[0];
            if (elapsed <= 3) {
                h.assertTrue(p.isInvisible(), "玩家应处于隐身状态");
                h.assertTrue(lich.getAttackTarget() == null, "显形不能强行锁定远处的隐身玩家");
                if (elapsed == 3) {
                    p.removePotionEffect(MobEffects.INVISIBILITY);
                    p.setInvisible(false);
                }
            } else if (elapsed == 15) {
                h.assertTrue(lich.getAttackTarget() == p, "隐身结束应当重新追击主人");
                p.setGameType(GameType.CREATIVE);
            } else if (elapsed == 27) {
                h.assertTrue(lich.getAttackTarget() == null, "切创造后应当放下目标");
                p.setGameType(GameType.SURVIVAL);
            } else if (elapsed == 51) {
                h.assertTrue(lich.getAttackTarget() == p, "回到生存应当恢复追击");
                LichDirector.endEncounter(p, lich, EncounterEnd.ADMIN, false);
                h.succeed();
            }
        });
    }

    @AfterBatch(batch = ISO_HUNT)
    public static void afterOwnerHunt(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== #3 自然生成、刷怪笼都出不来 ====================

    @GameTest(template = "empty", batch = ISO_SPAWNER, timeoutTicks = 500)
    public static void noNaturalOrSpawner(GameTestHelper h) {
        WorldServer level = h.getLevel();
        BlockPos center = h.absolutePos(KuvaTestKit.center(h));
        EntityEntry type = KuvaLichEntities.KUVA_MASTER.get();

        // ① 刷怪表里没有玄骸（老配置里 kuvaLichSpawnWeight 还是 15 也一样）
        List<Biome.SpawnListEntry> monsters = level.getBiome(center).getSpawnableList(EnumCreatureType.MONSTER);
        h.assertTrue(monsters.stream().noneMatch(d -> d.entityClass == KuvaMasterEntity.class), "群系刷怪表里不应当有玄骸");

        // ② 落点规则：自然生成、刷怪笼、区块生成一律 false
        // 1.12.2：落点规则挂在生成检查事件上，只分有没有刷怪笼，自然生成和区块生成是同一种
        KuvaMasterEntity probe = (KuvaMasterEntity) type.newInstance(level);
        h.assertTrue(probe != null, "应当能造出实体");
        MobSpawnerBaseLogic viaSpawner = new MobSpawnerBaseLogic() {
            @Override
            public void broadcastEvent(int id) {
            }

            @Override
            public World getSpawnerWorld() {
                return level;
            }

            @Override
            public BlockPos getSpawnerPosition() {
                return center;
            }
        };
        for (MobSpawnType t : new MobSpawnType[]{MobSpawnType.NATURAL, MobSpawnType.SPAWNER,
                MobSpawnType.CHUNK_GENERATION}) {
            Event.Result result = ForgeEventFactory.canEntitySpawn(probe, level, center.getX() + 0.5F, center.getY(),
                    center.getZ() + 0.5F, t == MobSpawnType.SPAWNER ? viaSpawner : null);
            h.assertTrue(result == Event.Result.DENY, "落点规则应当拒绝 " + t);
        }

        // ④ 1.12.2 的生成初始化不带生成原因，刷怪笼来源的玄骸在检查生成那一步就拦下了（见 ②、③）

        // ③ 两个刷玄骸的刷怪笼：一个普通、一个带自定义生成条件（亮度 0~15），旁边站一个玩家，跑 400 tick
        EntityPlayerMP p = KuvaTestKit.player(h);
        // 保持生存模式激活刷怪笼，避免附近普通僵尸在观察期内杀死测试玩家。
        p.setEntityInvulnerable(true);
        placeSpawner(h, new BlockPos(1, 1, 1), false);
        placeSpawner(h, new BlockPos(3, 1, 3), true);
        h.failIfEver(() -> {
            if (!p.isEntityAlive() || p.isSpectator()
                    || p.getDistanceSq(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D) > 24.0D * 24.0D) {
                h.fail("测试玩家离开了刷怪笼的激活范围");
            }
            if (!liches(level, center, 24.0D).isEmpty()) {
                h.fail("刷怪笼刷出了玄骸");
            }
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(p.isEntityAlive(), "测试玩家应当一直在");
            h.succeed();
        });
    }

    private static void placeSpawner(GameTestHelper h, BlockPos rel, boolean customRules) {
        h.setBlock(rel, Blocks.MOB_SPAWNER);
        BlockPos abs = h.absolutePos(rel);
        if (!(h.getLevel().getTileEntity(abs) instanceof TileEntityMobSpawner)) {
            h.fail("刷怪笼方块实体没放上");
            return;
        }
        TileEntityMobSpawner spawner = (TileEntityMobSpawner) h.getLevel().getTileEntity(abs);
        // 1.12.2 的刷怪数据就是实体本身的标签，没有自定义生成条件，两个刷怪笼的数据相同
        NBTTagCompound spawnData = new NBTTagCompound();
        spawnData.setString("id", "kuvalich:kuva_master");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("SpawnData", spawnData);
        tag.setShort("Delay", (short) 0);
        tag.setShort("MinSpawnDelay", (short) 20);
        tag.setShort("MaxSpawnDelay", (short) 40);
        tag.setShort("SpawnCount", (short) 4);
        tag.setShort("MaxNearbyEntities", (short) 6);
        tag.setShort("RequiredPlayerRange", (short) 32);
        tag.setShort("SpawnRange", (short) 3);
        spawner.getSpawnerBaseLogic().readFromNBT(tag);
        spawner.markDirty();
    }

    private static NBTTagCompound range(int min, int max) {
        NBTTagCompound t = new NBTTagCompound();
        t.setInteger("min_inclusive", min);
        t.setInteger("max_inclusive", max);
        return t;
    }

    @AfterBatch(batch = ISO_SPAWNER)
    public static void afterSpawner(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== #5 怒气满了就来 ====================

    @BeforeBatch(batch = ISO_ARRIVAL)
    public static void beforeArrival(WorldServer level) {
        rememberDifficulty(level.getMinecraftServer());
    }

    @GameTest(template = "empty", batch = ISO_ARRIVAL, timeoutTicks = 600)
    public static void rageTriggersArrival(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichArrivalDelayMinSeconds, 1);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichArrivalDelayMaxSeconds, 1);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichCommLeadTicks, 20);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichSpawnMinDistance, 10);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichSpawnMaxDistance, 12);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichLoginGraceSeconds, 0);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        loadTestChunks(h);
        BlockPos c = KuvaTestKit.center(h);
        openArena(h, c.getX() - 13, c.getX() + 13, c.getZ() - 13, c.getZ() + 13);
        bornByProgress(p, card);
        card.setLichRage(0.999F);
        boolean[] sawIncoming = new boolean[1];
        h.onEachTick(() -> {
            LichState s = LichDirector.stateOf(p);
            if (s == LichState.INCOMING || s == LichState.ARRIVING) {
                sawIncoming[0] = true;
            }
        });
        h.succeedWhen(() -> {
            Optional<KuvaMasterEntity> lich = LichDirector.getLich(p);
            h.assertTrue(lich.isPresent(), "玄骸还没到");
            KuvaMasterEntity e = lich.get();
            double dx = e.posX - p.posX;
            double dz = e.posZ - p.posZ;
            double d = Math.sqrt(dx * dx + dz * dz);
            h.assertTrue(d >= 9.0D && d <= 13.0D, "现身点离主人应当在 10~12 格，实际 " + d);
            h.assertTrue(e.isOwner(p) && card.getLichName().equals(e.getLichName())
                    && p.getGameProfile().getName().equals(e.getOwnerName()), "名字 / 主人同步数据应当对");
            h.assertTrue(e.getLichRank() == card.getLichRank(), "等级同步数据应当对");
            h.assertTrue(sawIncoming[0], "到场前应当经过「将到」");
            h.assertTrue(card.isLichEncounterOpen() && card.getLichEncounters() == 1, "遭遇应当记上");
            LichDirector.HuntView view = LichDirector.view(p);
            h.assertTrue(view != null && view.bossBarShown() && view.bossBarPlayers().contains(p),
                    "主人应当在 Boss 条上");
        });
    }

    @AfterBatch(batch = ISO_ARRIVAL)
    public static void afterArrival(WorldServer level) {
        restoreDifficulty(level.getMinecraftServer());
        KuvaTestKit.afterBatch(level);
    }

    // ==================== #6 冷却下限 ====================

    @GameTest(template = "empty", batch = ISO_COOLDOWN, timeoutTicks = 400)
    public static void cooldownFloor(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichCooldownMinutes, 10.0D / 60.0D);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        LichDirector.endEncounter(p, lich, EncounterEnd.IDLE, false);
        h.assertTrue(card.getLichRage() == 0.0F && !card.isLichEncounterOpen(), "遭遇结束应当清怒气和遭遇记号");
        long cooldownEnd = card.getLichCooldownUntil();
        h.assertTrue(cooldownEnd > overworldTime(p), "应当进了冷却");
        card.setLichRage(1.0F);
        h.startSequence()
                .thenExecuteAfter(100, () -> h.assertTrue(LichDirector.stateOf(p) == LichState.COOLDOWN,
                        "冷却 10 秒内应当还在冷却：" + LichDirector.stateOf(p)))
                .thenWaitUntil(() -> h.assertTrue(overworldTime(p) > cooldownEnd + 20, "等冷却过去"))
                .thenExecute(() -> {
                    LichDirector.tickHunt(p, overworldTime(p));
                    LichState s = LichDirector.stateOf(p);
                    h.assertTrue(s == LichState.INCOMING || s == LichState.ARRIVING || s == LichState.PRESENT,
                            "冷却过了、怒气满应当往下走：" + s);
                })
                .thenSucceed();
    }

    @AfterBatch(batch = ISO_COOLDOWN)
    public static void afterCooldown(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== #7a~e 各种离场 ====================

    @GameTest(template = "empty", batch = ISO_FAR, timeoutTicks = 200)
    public static void departWhenFar(GameTestHelper h) {
        // 拴绳调短到 32 格、主人挪开 60 格：留足余量，它往回追的那几步不会把距离拉回绳内
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichLeashDistance, 32);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        p.setGameType(GameType.CREATIVE);
        p.connection.setPlayerLocation(p.posX + 60.0D, p.posY, p.posZ, 0.0F, 0.0F);
        expectDeparted(h, p, card, lich, 80, EncounterEnd.OWNER_FAR, true);
    }

    @AfterBatch(batch = ISO_FAR)
    public static void afterFar(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = ISO_DIM, timeoutTicks = 200)
    public static void departOnDimension(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        WorldServer nether = h.getLevel().getMinecraftServer().getWorld(-1);
        h.assertTrue(nether != null, "测试服应当有下界");
        ITeleporter to = (world, entity, yaw) -> entity.setLocationAndAngles(0.5D, 100.0D, 0.5D, 0.0F, 0.0F);
        p.changeDimension(-1, to);
        expectDeparted(h, p, card, lich, 60, EncounterEnd.OWNER_DIMENSION, true);
    }

    @AfterBatch(batch = ISO_DIM)
    public static void afterDim(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = ISO_LOGOUT, timeoutTicks = 200)
    public static void departOnLogout(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        MockPlayers.leaveServer(p);
        h.succeedWhen(() -> {
            h.assertTrue(lich.isDead, "主人下线后玄骸应当离场");
            // 下线时不碰卡：「遭遇进行中」还留着，下次登录按中断补结算
            h.assertTrue(card.isLichEncounterOpen(), "下线时不应当动卡");
            h.assertTrue(lich.getEncounterEnd() == EncounterEnd.OWNER_LOGOUT, "结束原因应当是主人下线：" + lich.getEncounterEnd());
            // 移出玩家列表时能力已经失效；真正重新登录是新的玩家对象读存档，这里恢复能力来模拟
            Services.testing().revivePlayerData(p);
            LichDirector.onLogin(p);
            h.assertTrue(card.getLichRage() == 0.0F && !card.isLichEncounterOpen()
                    && card.getLichCooldownUntil() > overworldTime(p), "重新登录应当按中断补结算：怒气 0、进冷却");
        });
    }

    @AfterBatch(batch = ISO_LOGOUT)
    public static void afterLogout(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = ISO_DEATH, timeoutTicks = 200)
    public static void departOnOwnerDeath(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        // 被它杀的（刚进服的 60 tick 无敌挡掉了正常的伤害，这里直接走死亡流程）
        p.setHealth(0.0F);
        p.onDeath(DamageSource.causeMobDamage(lich));
        h.assertTrue(!p.isEntityAlive(), "测试玩家应当死了");
        // 主人死了：+3 秒才开始离场演出，再 8 tick 移除
        expectDeparted(h, p, card, lich, 90, EncounterEnd.OWNER_DIED, true);
    }

    @AfterBatch(batch = ISO_DEATH)
    public static void afterDeath(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = ISO_IDLE, timeoutTicks = 300)
    public static void departWhenIdle(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichIdleDepartSeconds, 5);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        // 创造模式：它不会盯上主人，也就没有伤害往来
        p.setGameType(GameType.CREATIVE);
        h.runAfterDelay(60, () -> h.assertTrue(!lich.isDead, "5 秒还没到时不应当离场"));
        expectDeparted(h, p, card, lich, 200, EncounterEnd.IDLE, true);
    }

    @AfterBatch(batch = ISO_IDLE)
    public static void afterIdle(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 没有攻击者的伤害（环境伤害）不算交手：一直挨仙人掌扎，照样按晾着离场 */
    @GameTest(template = "empty", batch = ISO_IDLE_ENV, timeoutTicks = 300)
    public static void idleIgnoresEnvironmentDamage(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichIdleDepartSeconds, 5);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        p.setGameType(GameType.CREATIVE);
        int[] hits = new int[1];
        h.onEachTick(() -> {
            if (h.getTick() % 10 == 0 && !lich.isDead && lich.isEntityAlive() && !lich.isDeparting()) {
                lich.hurtResistantTime = 0;
                if (lich.attackEntityFrom(DamageSource.CACTUS, 1.0F)) {
                    hits[0]++;
                }
                lich.setHealth(lich.getMaxHealth());
            }
        });
        h.runAfterDelay(60, () -> h.assertTrue(!lich.isDead, "5 秒还没到时不应当离场"));
        expectDeparted(h, p, card, lich, 200, EncounterEnd.IDLE, true,
                () -> hits[0] >= 3 ? null : "环境伤害应当真打进去了（只打进 " + hits[0] + " 次）");
    }

    @AfterBatch(batch = ISO_IDLE_ENV)
    public static void afterIdleEnv(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 管理命令让它走：离场，但不进冷却 */
    @GameTest(template = "empty", batch = ISO_ADMIN, timeoutTicks = 100)
    public static void departAdmin(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        LichDirector.endEncounter(p, lich, EncounterEnd.ADMIN, true);
        h.succeedWhen(() -> {
            h.assertTrue(lich.isDead, "应当离场");
            h.assertTrue(card.getLichRage() == 0.0F, "怒气应当清零");
            h.assertTrue(card.getLichCooldownUntil() <= overworldTime(p), "管理命令让它走不应当进冷却");
        });
    }

    @AfterBatch(batch = ISO_ADMIN)
    public static void afterAdmin(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 在 {@code withinTicks} 内实体被移除、怒气 0、冷却已设 */
    private static void expectDeparted(GameTestHelper h, EntityPlayerMP p, RequiemCard card, KuvaMasterEntity lich,
                                       int withinTicks, EncounterEnd reason, boolean cooldown) {
        expectDeparted(h, p, card, lich, withinTicks, reason, cooldown, null);
    }

    /** 同上，另加一项检查：{@code extra} 返回不为 null 的说明就算没过 */
    private static void expectDeparted(GameTestHelper h, EntityPlayerMP p, RequiemCard card, KuvaMasterEntity lich,
                                       int withinTicks, EncounterEnd reason, boolean cooldown,
                                       @Nullable Supplier<String> extra) {
        long start = h.getTick();
        h.succeedWhen(() -> {
            String problem = null;
            if (!lich.isDead) {
                problem = "玄骸还没离场";
            } else if (lich.getEncounterEnd() != reason) {
                problem = "结束原因应当是 " + reason;
            } else if (card.getLichRage() != 0.0F) {
                problem = "怒气应当清零";
            } else if (card.isLichEncounterOpen()) {
                problem = "遭遇记号应当清掉";
            } else if (cooldown && card.getLichCooldownUntil() <= overworldTime(p)) {
                problem = "应当进了冷却";
            } else if (LichDirector.getLich(p).isPresent()) {
                problem = "导演那边的引用应当清掉";
            } else if (extra != null) {
                problem = extra.get();
            }
            if (problem == null) {
                return;
            }
            String detail = problem + "（原因 " + lich.getEncounterEnd() + "，离场中 " + lich.isDeparting()
                    + "，removed " + lich.isDead + "，状态 " + LichDirector.stateOf(p)
                    + "，距离 " + (int) Math.sqrt(p.getDistanceSq(lich)) + "，怒气 " + card.getLichRage() + "）";
            if (h.getTick() - start > withinTicks) {
                h.fail(withinTicks + " tick 内没有按预期离场：" + detail);
            }
            h.fail(detail);
        });
    }

    // ==================== #8 有主的不存盘 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void notSaved(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        WorldServer level = h.getLevel();
        KuvaMasterEntity owned = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(level);
        KuvaMasterEntity wild = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(level);
        h.assertTrue(owned != null && wild != null, "应当能造出实体");
        owned.bindOwner(p, card);
        wild.markWild();
        h.assertTrue(!owned.shouldBeSaved(), "有主的不应当存盘");
        h.assertTrue(wild.shouldBeSaved(), "无主的应当存盘");
        NBTTagCompound tag = wild.writeToNBT(new NBTTagCompound());
        h.assertTrue(tag.getBoolean("KuvaWild"), "无主的存档里应当有 KuvaWild");
        h.assertTrue(!owned.canChangeDimensions(), "有主的不应当走传送门");
        h.assertTrue(card.getLichName().equals(owned.getName()), "有主的名字应当是玄骸名");
        h.succeed();
    }

    // ==================== #11 老存档补生 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void migrateOldSave(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);

        card.deserializeNBT(oldSave(2));
        h.assertTrue(card.getLichDataVersion() == RequiemCard.LICH_DATA_VERSION && !card.hasLich(),
                "读老存档：版本应当补上、先不生成玄骸");
        LichDirector.onLogin(p);
        h.assertTrue(card.hasLich(), "阶段 2 的老存档登录时应当补生一只");
        h.assertTrue(Math.abs(card.getLichRage() - ModConfig.KUVA_LICH.lichMigrationRage.get()) < 1.0E-4D,
                "补生的怒气应当是 lichMigrationRage");
        h.assertTrue(card.getUnlockedCardStatus() == 2, "谜语阶段不应当变");

        card.deserializeNBT(oldSave(0));
        LichDirector.onLogin(p);
        h.assertTrue(!card.hasLich(), "阶段 0 的老存档不应当补生");
        h.succeed();
    }

    /** 一份没有任何玄骸键的老存档，谜语阶段为 {@code stage} */
    private static NBTTagCompound oldSave(int stage) {
        RequiemCard old = new RequiemCard();
        old.setUnlockedCardStatus(stage);
        NBTTagCompound tag = old.serializeNBT();
        for (String key : Compat.listCopyOf(tag.getKeySet())) {
            if (key.startsWith("lich")) {
                tag.removeTag(key);
            }
        }
        return tag;
    }

    // ==================== #13 处决记录 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void attemptRecord(GameTestHelper h) {
        RequiemCard card = new RequiemCard();
        for (int i = 0; i < 7; i++) {
            card.recordAttempt(RequiemCard.packAttempt(new int[]{i % 8, 1, 2}, new byte[]{1, 2, 0}, i % 2 == 0));
        }
        int[] attempts = card.getAttempts();
        h.assertTrue(attempts.length == RequiemCard.MAX_ATTEMPTS, "处决记录应当只留 5 条");
        h.assertTrue(RequiemCard.attemptCardId(attempts[0], 0) == 6, "最新的应当在最前");
        int packed = RequiemCard.packAttempt(new int[]{3, 7, -1}, new byte[]{1, 1, 2}, true);
        h.assertTrue(RequiemCard.attemptCardId(packed, 0) == 3 && RequiemCard.attemptCardId(packed, 1) == 7
                && RequiemCard.attemptCardId(packed, 2) == RequiemCard.ATTEMPT_NO_CARD, "卡 id 往返");
        h.assertTrue(RequiemCard.attemptResult(packed, 0) == RequiemCard.ATTEMPT_RIGHT
                && RequiemCard.attemptResult(packed, 1) == RequiemCard.ATTEMPT_RIGHT
                && RequiemCard.attemptResult(packed, 2) == RequiemCard.ATTEMPT_WRONG, "结果往返");
        h.assertTrue(RequiemCard.attemptIsMercy(packed)
                && !RequiemCard.attemptIsMercy(RequiemCard.packAttempt(new int[0], new byte[0], false)), "怜悯之击标志往返");
        attempts[0] = -1;
        h.assertTrue(card.getAttempts()[0] != -1, "取到的应当是副本");
        h.succeed();
    }

    // ==================== #14 一轮结束 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void roundEnd(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        String first = card.getLichName();
        card.recordAttempt(RequiemCard.packAttempt(new int[]{1, 2, 3}, new byte[]{2, 0, 0}, true));
        card.setKuvaLevel(2);
        KuvaMasterEntity lich = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(h.getLevel());
        h.assertTrue(lich != null, "应当能造出实体");
        lich.bindOwner(p, card);

        LichDirector.onVanquished(p, lich);
        card.reset();
        h.assertTrue(!card.hasLich(), "终结后应当没有玄骸");
        h.assertTrue(card.getAttempts().length == 0, "处决记录应当清空");
        RequiemCard.HistoryEntry last = card.getLastHistory();
        h.assertTrue(last != null && first.equals(last.name()) && last.rank() == 3
                && last.fate() == RequiemCard.FATE_VANQUISHED, "名字、等级、结局应当进历史");
        h.assertTrue(LichDirector.stateOf(p) == LichState.UNBORN, "终结后状态应当是没有玄骸");

        bornByProgress(p, card);
        h.assertTrue(card.hasLich() && !first.equalsIgnoreCase(card.getLichName()),
                "再揭开第一条应当诞生一只名字不同的新玄骸");
        h.assertTrue(card.getLichGeneration() == 2, "第二只的代数应当是 2");
        h.succeed();
    }

    // ==================== #15 读档时清掉以前自然生成的 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void purgeLegacy(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichPurgeLegacy, true);
        WorldServer level = h.getLevel();
        Vec3d at = h.absoluteVec(new Vec3d(2.5D, 0.0D, 2.5D));

        KuvaMasterEntity legacy = reloaded(level, at, false);
        loadFromChunk(level, legacy);
        h.assertTrue(!legacy.hasWildTag(), "老玄骸读回来不应当带 KuvaWild");
        h.assertTrue(level.getEntityFromUuid(legacy.getUniqueID()) == null,
                "没有 KuvaWild 的老玄骸读档时应当被拦下（added=" + Services.testing().isAddedToWorld(legacy)
                        + "，removed=" + legacy.isDead + "，wild=" + legacy.isWild() + "）");

        KuvaMasterEntity wild = reloaded(level, at, true);
        loadFromChunk(level, wild);
        h.assertTrue(level.getEntityFromUuid(wild.getUniqueID()) == wild && wild.isWild(),
                "带 KuvaWild 的应当留下、还是野生的（added=" + Services.testing().isAddedToWorld(wild) + "，removed=" + wild.isDead
                        + "，tag=" + wild.hasWildTag() + "，wild=" + wild.isWild() + "，同 UUID=" + wild.getUniqueID().equals(legacy.getUniqueID())
                        + "，世界里那只=" + level.getEntityFromUuid(wild.getUniqueID()) + "）");
        wild.setDead();
        level.getChunkFromBlockCoords(new BlockPos(at)).removeEntity(legacy);
        h.succeed();
    }

    /** 1.12.2：读区块时实体先记进区块，再整批交给世界；加入世界的事件靠「已在区块里」认出是读档来的 */
    private static void loadFromChunk(WorldServer level, KuvaMasterEntity e) {
        level.getChunkFromBlockCoords(new BlockPos(e)).addEntity(e);
        level.loadEntities(Collections.singletonList(e));
    }

    /** 造一只玄骸、存成 NBT 再读回来（模拟区块读档时的实体） */
    private static KuvaMasterEntity reloaded(WorldServer level, Vec3d at, boolean wild) {
        KuvaMasterEntity e = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(level);
        e.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        if (wild) {
            e.markWild();
        }
        NBTTagCompound tag = new NBTTagCompound();
        e.writeToNBTOptional(tag);
        Entity loaded = EntityList.createEntityFromNBT(tag, level);
        return (KuvaMasterEntity) loaded;
    }

    // ==================== #16 克隆一个不漏 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void cloneCopiesLichFields(GameTestHelper h) {
        RequiemCard card = new RequiemCard();
        card.beginLich("Grul Morr", 77L, 2, "minecraft:plains", "minecraft:overworld");
        card.setKuvaLevel(1);
        card.endLichRound(RequiemCard.FATE_ADMIN);
        card.beginLich("Zhaux Bekk", -991L, 4, "minecraft:desert", "minecraft:the_nether");
        card.setLichRage(0.42F);
        card.setLichCooldownUntil(123456L);
        card.setLichEncounterOpen(true);
        card.incLichEncounters();
        card.incLichEncounters();
        card.recordAttempt(11);
        card.recordAttempt(22);
        card.setLichPaused(true);

        RequiemCard copy = new RequiemCard();
        copy.clone(card);
        h.assertTrue(copy.getLichDataVersion() == card.getLichDataVersion(), "版本");
        h.assertTrue(copy.getLichName().equals(card.getLichName()), "名字");
        h.assertTrue(copy.getLichSeed() == card.getLichSeed(), "种子");
        h.assertTrue(copy.getLichGeneration() == card.getLichGeneration(), "代数");
        h.assertTrue(copy.getLichRage() == card.getLichRage(), "怒气");
        h.assertTrue(copy.getLichCooldownUntil() == card.getLichCooldownUntil(), "冷却");
        h.assertTrue(copy.isLichEncounterOpen() == card.isLichEncounterOpen(), "遭遇记号");
        h.assertTrue(copy.getLichEncounters() == card.getLichEncounters(), "交手次数");
        h.assertTrue(copy.getLichWeapon() == card.getLichWeapon(), "武器");
        h.assertTrue(copy.getLichBirthBiome().equals(card.getLichBirthBiome())
                && copy.getLichBirthDim().equals(card.getLichBirthDim()), "出生地");
        h.assertTrue(Arrays.equals(copy.getAttempts(), card.getAttempts()), "处决记录");
        h.assertTrue(copy.getHistory().equals(card.getHistory()), "历史");
        h.assertTrue(copy.isLichPaused() == card.isLichPaused(), "暂停");
        // 以后加了新字段却忘了抄：存档里所有 lich 开头的键也要一致
        NBTTagCompound a = card.serializeNBT();
        NBTTagCompound b = copy.serializeNBT();
        for (String key : a.getKeySet()) {
            if (key.startsWith("lich")) {
                h.assertTrue(a.getTag(key).equals(b.getTag(key)), "克隆后存档键 " + key + " 不一致");
            }
        }
        h.succeed();
    }

    // ==================== #17 卡住了借雾换位 ====================

    @GameTest(template = "empty", batch = ISO_STUCK, timeoutTicks = 600)
    public static void stuckRelocates(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichRepositionSeconds, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichIdleDepartSeconds, 0);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        bornByProgress(p, card);
        KuvaMasterEntity lich = summonFront(h, p);
        p.setGameType(GameType.CREATIVE);

        // 主人关进封闭的石盒子，玄骸挪到盒子外 20 格
        BlockPos c = KuvaTestKit.center(h);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                h.setBlock(c.add(dx, 3, dz), Blocks.STONE);
                if (dx != 0 || dz != 0) {
                    h.setBlock(c.add(dx, 1, dz), Blocks.STONE);
                    h.setBlock(c.add(dx, 2, dz), Blocks.STONE);
                }
            }
        }
        // 盒子外 14~26 格另开一块封闭的空地，和主人那边不连通
        openArena(h, c.getX() + 14, c.getX() + 26, c.getZ() - 10, c.getZ() + 10);
        Vec3d away = h.absoluteVec(new Vec3d(c.getX() + 20.5D, 0.0D, c.getZ() + 0.5D));
        BlockPos awayPos = new BlockPos(away);
        h.assertTrue(LichSpawner.standingAt(h.getLevel(), awayPos) != null, "挪过去的那一格应当站得住：" + awayPos + " "
                + h.getLevel().getBlockState(awayPos.down()) + " / " + h.getLevel().getBlockState(awayPos)
                + " / " + h.getLevel().getBlockState(awayPos.up(2)) + " 主人 " + new BlockPos(p));
        lich.setPositionAndUpdate(away.x, away.y, away.z);
        h.succeedWhen(() -> {
            LichDirector.HuntView view = LichDirector.view(p);
            h.assertTrue(view != null && view.repositions() >= 1, "还没换位（卡住计时 "
                    + (view == null ? -1 : view.stuckTicks()) + "；" + stuckDetail(h, p, lich, view) + "）");
            h.assertTrue(!lich.isDead, "换位后玄骸应当还在");
            h.assertTrue(view.bossBarShown() && view.bossBarPlayers().contains(p), "换位不应当撤 Boss 条");
            h.assertTrue(lich.getEncounterEnd() == null && card.isLichEncounterOpen(), "换位不应当结算");
        });
    }

    /** 换位断言失败时的现场：玄骸在哪、在不在跑 tick、是不是在显形 / 离场，寻路和换位相关的配置读出来是多少 */
    private static String stuckDetail(GameTestHelper h, EntityPlayerMP p, KuvaMasterEntity lich,
                                      @Nullable LichDirector.HuntView view) {
        BlockPos at = new BlockPos(lich);
        net.minecraft.pathfinding.Path path = lich.getNavigator().getPath();
        return "状态 " + (view == null ? "-" : view.state())
                + "，玄骸 " + h.relativePos(at) + (lich.isDead ? " 已移除" : "")
                + (lich.isAppearing() ? " 显形中" : "") + (lich.isDeparting() ? " 离场中" : "")
                + "，离主人 " + String.format("%.1f", Math.sqrt(lich.getDistanceSq(p)))
                + "，实体 tick " + h.getLevel().isBlockLoaded(at)
                + "，路径 " + (path == null ? "无" : (lich.getNavigator().noPath() ? "走完" : "在走") + "/已到 " + path.isFinished())
                + "，结算 " + lich.getEncounterEnd()
                + "，配置 换位 " + ModConfig.KUVA_LICH.lichRepositionSeconds.get() + " 秒 / 闲置 "
                + ModConfig.KUVA_LICH.lichIdleDepartSeconds.get() + " 秒";
    }

    @AfterBatch(batch = ISO_STUCK)
    public static void afterStuck(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = CORE)
    public static void afterCore(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 工具 ====================

    private static RequiemCard card(EntityPlayerMP p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), () -> new IllegalStateException("测试玩家没有安魂卡能力"));
    }

    /** 走正常的进度流程揭开第一条密语，再让玄骸诞生（平常要处决一只幼体，这里直接生） */
    private static void bornByProgress(EntityPlayerMP p, RequiemCard card) {
        int threshold = ModConfig.KUVA_LICH.firstStage.get();
        card.setDecryptionProgress(Math.max(0, threshold - 1));
        int levelBefore = card.getUnlockedCardStatus();
        card.addPotion(1);
        LichDirector.onDecryptionProgress(p, card, 1, levelBefore);
        LichDirector.birthNow(p);
    }

    /** 立即召到面前并返回那只 */
    private static KuvaMasterEntity summonFront(GameTestHelper h, EntityPlayerMP p) {
        loadTestChunks(h);
        BlockPos c = KuvaTestKit.center(h);
        openArena(h, c.getX() - 6, c.getX() + 6, c.getZ() - 3, c.getZ() + 11);
        if (!LichDirector.summonNow(p, SummonMode.FRONT)) {
            StringBuilder sb = new StringBuilder();
            for (int dz = 5; dz <= 9; dz += 2) {
                BlockPos col = new BlockPos(p).add(0, -1, dz);
                sb.append(" dz").append(dz).append(':').append(h.getLevel().isBlockLoaded(col) ? "" : "未载")
                        .append(h.getLevel().getBlockState(col.down()).getBlock().getUnlocalizedName().replace("tile.", ""))
                        .append('/').append(h.getLevel().getBlockState(col).getBlock().getUnlocalizedName().replace("tile.", ""))
                        .append('/').append(LichSpawner.standingAt(h.getLevel(), col) != null);
            }
            h.fail("立即召唤应当成功（" + new BlockPos(p) + "，朝向 " + p.rotationYaw + "，有玄骸 " + card(p).hasLich()
                    + "，状态 " + LichDirector.stateOf(p) + "，前方" + sb + "）");
        }
        return LichDirector.getLich(p).orElseThrow(() -> new IllegalStateException("召唤后应当有在场的玄骸"));
    }

    /** 挖一块封闭的场地（地板、围墙、封顶，和天然地形隔开），见 {@link KuvaTestKit#openArena} */
    private static void openArena(GameTestHelper h, int x0, int x1, int z0, int z1) {
        KuvaTestKit.openArena(h, x0, x1, z0, z1);
    }

    /**
     * 测试结构摆下时只给周围 5 × 5 个区块加了强制加载票，真正载入是异步的；batch 一开始就跑的测试
     * 找落点时旁边的区块可能还没载完，这里同步载入。只载有强制票的那些，免得临时载入的区块过后又卸掉、
     * 把站在上面的玄骸一起卸了
     */
    private static void loadTestChunks(GameTestHelper h) {
        ChunkPos origin = new ChunkPos(h.absolutePos(BlockPos.ORIGIN));
        for (int dx = -1; dx < 4; dx++) {
            for (int dz = -1; dz < 4; dz++) {
                h.getLevel().getChunkFromChunkCoords(origin.x + dx, origin.z + dz);
            }
        }
    }

    private static List<KuvaMasterEntity> ownedBy(WorldServer level, EntityPlayerMP p) {
        return level.getEntitiesWithinAABB(KuvaMasterEntity.class, new AxisAlignedBB(new BlockPos(p)).grow(96.0D),
                e -> e.isOwner(p) && !e.isDead);
    }

    private static List<KuvaMasterEntity> liches(WorldServer level, BlockPos center, double radius) {
        return level.getEntitiesWithinAABB(KuvaMasterEntity.class, new AxisAlignedBB(center).grow(radius), e -> !e.isDead);
    }

    private static long overworldTime(EntityPlayerMP p) {
        return p.getServer().getWorld(0).getTotalWorldTime();
    }

    private static void rememberDifficulty(MinecraftServer server) {
        savedDifficulty = server.getDifficulty();
        if (savedDifficulty == EnumDifficulty.PEACEFUL) {
            server.setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        }
    }

    private static void restoreDifficulty(MinecraftServer server) {
        if (savedDifficulty != null) {
            server.setDifficultyForAllWorlds(savedDifficulty);
            savedDifficulty = null;
        }
    }
}
