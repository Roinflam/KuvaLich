package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.GameType;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.nemesis.LarvlingDirector;
import pers.roinflam.kuvalich.nemesis.LichDirector;
import pers.roinflam.kuvalich.nemesis.LichNames;
import pers.roinflam.kuvalich.nemesis.LichProfile;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.ThrallDirector;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;
import java.util.UUID;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 赤毒幼体和奴仆小队：幼体什么时候出、倒地等多久、处决后诞生的玄骸拿的是不是头顶那把；
 * 奴仆只找有玄骸的人、身边有上限；奴仆的进度分给附近所有有玄骸的人
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LarvlingTests {

    private static final String CFG_RULES = "kl_cfg_larvlingRules";
    private static final String ISO_BIRTH = "kl_larvling_iso_birth";
    private static final String ISO_CLAIM = "kl_larvling_iso_claim";
    private static final String ISO_TIMEOUT = "kl_larvling_iso_timeout";
    private static final String ISO_HIT = "kl_larvling_iso_hitWhileDown";
    private static final String CFG_SQUAD = "kl_cfg_thrallSquad";
    private static final String ISO_SHARE = "kl_larvling_iso_shareProgress";
    private static final String CFG_SQUAD_RETURN = "kl_cfg_thrallReturn";
    private static final String CFG_SQUAD_SPAWN = "kl_cfg_thrallSpawnSafe";
    private static final String CFG_SQUAD_HOUR = "kl_cfg_thrallHourly";
    private static final String CFG_SQUAD_PAIR = "kl_cfg_thrallPair";
    private static final String CFG_SQUAD_RESUME = "kl_cfg_thrallResumeDelay";

    private LarvlingTests() {
    }

    // ==================== 什么时候出幼体 ====================

    @GameTest(template = "empty", batch = CFG_RULES, timeoutTicks = 100)
    public static void larvlingSpawnRules(GameTestHelper h) {
        openBig(h);
        WorldServer level = h.getLevel();
        long now = now(h);

        // 创造模式不出
        EntityPlayerMP creative = KuvaTestKit.player(h);
        creative.setGameType(GameType.CREATIVE);
        LarvlingDirector.setWait(creative, 0);
        LarvlingDirector.tick(creative, now);
        h.assertTrue("creative".equals(LarvlingDirector.blocker(creative)), "创造模式应当挡住：" + LarvlingDirector.blocker(creative));
        h.assertTrue(LarvlingDirector.larvlingOf(creative) == null, "创造模式不应当出幼体");

        // 已经有玄骸的不出
        EntityPlayerMP owner = KuvaTestKit.player(h);
        giveLich(owner, 0x11L);
        LarvlingDirector.setWait(owner, 0);
        LarvlingDirector.tick(owner, now);
        h.assertTrue(LarvlingDirector.larvlingOf(owner) == null, "有玄骸的人不应当出幼体");

        // 不在名单里的维度不出
        EntityPlayerMP p = KuvaTestKit.player(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.larvlingDimensions, Compat.listOf("minecraft:the_nether"));
        LarvlingDirector.setWait(p, 0);
        LarvlingDirector.tick(p, now);
        h.assertTrue("dimension".equals(LarvlingDirector.blocker(p)), "维度不对应当挡住：" + LarvlingDirector.blocker(p));
        h.assertTrue(LarvlingDirector.larvlingOf(p) == null, "维度不对不应当出幼体");
        KuvaTestKit.override(ModConfig.KUVA_LICH.larvlingDimensions, Compat.listOf("minecraft:overworld"));

        // 计时没到不出：计时只在调导演时往下走 20 tick
        LarvlingDirector.setWait(p, 200);
        LarvlingDirector.tick(p, now);
        h.assertTrue(LarvlingDirector.larvlingOf(p) == null, "计时没到不应当出幼体");
        h.assertTrue(cardOf(p).getLarvlingWait() == 180, "计时每次走 20 tick，实际剩 " + cardOf(p).getLarvlingWait());

        // 到点：出一只，武器按种子定、记成他的
        LarvlingDirector.setWait(p, 0);
        LarvlingDirector.tick(p, now);
        KuvaLarvlingEntity l = LarvlingDirector.larvlingOf(p);
        h.assertTrue(l != null, "到点应当出一只幼体（场地 " + new BlockPos(p) + "）");
        h.assertTrue(p.getUniqueID().equals(l.getOwnerUUID()), "幼体应当记成他的");
        h.assertTrue(l.getAttackTarget() == p, "出场时应当追附近触发这次生成的生存玩家");
        h.assertTrue(l.getWeaponIndex() == LichProfile.weaponIndex(l.getLichSeed(), KuvaLichItems.KUVA_WEAPONS.size()),
                "武器应当按种子算");
        double d = Math.sqrt(l.getDistanceSq(p));
        h.assertTrue(d >= 9.5D && d <= 29.0D, "应当出在 10~28 格外，实际 " + d);
        h.assertTrue(cardOf(p).getLarvlingWait() == LarvlingDirector.RETRY_AFTER_LOST, "在场期间计时停在「走丢重试」");

        // 每人最多一只：再到点也不出第二只
        LarvlingDirector.setWait(p, 0);
        LarvlingDirector.tick(p, now);
        h.assertTrue(LarvlingDirector.larvlingOf(p) == l, "还在场时不应当换一只");
        int count = level.getEntitiesWithinAABB(KuvaLarvlingEntity.class, l.getEntityBoundingBox().grow(64.0D)).size();
        h.assertTrue(count == 1, "附近应当只有一只幼体，实际 " + count);

        // 和平难度不出（难度全服共用，这一项在单独的 batch 里，当场改回）
        MinecraftServer server = level.getMinecraftServer();
        EnumDifficulty before = server.getDifficulty();
        server.setDifficultyForAllWorlds(EnumDifficulty.PEACEFUL);
        String blocker = LarvlingDirector.blocker(p);
        server.setDifficultyForAllWorlds(before);
        h.assertTrue("peaceful".equals(blocker), "和平难度应当挡住：" + blocker);
        l.setDead();
        h.succeed();
    }

    @AfterBatch(batch = CFG_RULES)
    public static void afterRules(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 处决幼体：诞生的玄骸拿的就是头顶那把，重名也不换 ====================

    @GameTest(template = "empty", batch = ISO_BIRTH, timeoutTicks = 120)
    public static void larvlingMercyBirthsLichWithShownWeapon(GameTestHelper h) {
        clearAround(h);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = cardOf(p);
        // 找一个能直接起名的种子，再让另一个在线的人的玄骸占住这个名字，逼诞生时换名
        long seed = 0x6A11L;
        while (!LichNames.isAllowed(LichNames.generate(seed))) {
            seed++;
        }
        String shownName = LichNames.generate(seed);
        EntityPlayerMP rival = KuvaTestKit.player(h);
        cardOf(rival).beginLich(shownName, seed ^ 0x5555L, 0, "minecraft:plains", "minecraft:overworld");

        KuvaLarvlingEntity l = spawnLarvling(h, p.getUniqueID(), seed, p.getPositionVector().addVector(0.0D, 0.0D, 2.0D));
        int weapon = l.getWeaponIndex();
        h.assertTrue(weapon >= 0 && weapon == LichProfile.weaponIndex(seed, KuvaLichItems.KUVA_WEAPONS.size()),
                "幼体的武器应当按种子定：" + weapon);
        // 等级、元素出现时就定死：等级在主人的武器等级范围里按种子取，元素是赤毒武器那 7 种之一
        int shownLevel = l.getWeaponLevel();
        String shownType = l.getWeaponType();
        h.assertTrue(shownLevel == LichProfile.weaponLevel(seed, card.getMinimumLevelWeapon(), card.getMaximumLevelWeapon())
                        && shownLevel >= card.getMinimumLevelWeapon() && shownLevel <= card.getMaximumLevelWeapon(),
                "幼体的武器等级应当在主人的范围里按种子定：" + shownLevel);
        h.assertTrue(shownType.equals(LichProfile.weaponElement(seed)) && KuvaWeaponUtil.LICH_ELEMENTS.contains(shownType),
                "幼体的武器元素应当按种子定：" + shownType);
        l.setHealth(1.0F);
        h.assertTrue(l.attackEntityFrom(DamageSource.causePlayerDamage(p), 20.0F), "致命一击应当打得进去");
        h.assertTrue(l.getMercyState() == MercyState.DOWNED && l.isEntityAlive(), "幼体应当倒地");
        h.assertTrue(l.getMercyTotalSeconds() == ModConfig.KUVA_LICH.larvlingDownedSeconds.get(),
                "倒地时长应当是幼体自己的配置，实际 " + l.getMercyTotalSeconds());
        h.assertTrue(p.getUniqueID().equals(l.getMercyQualified()), "打倒它的人还没有玄骸，资格人就是他");
        h.assertTrue(MercyServer.executeNow(p, l) == null, "应当能开始处决");
        long finalSeed = seed;
        h.runAfterDelay(30, () -> {
            h.assertTrue(!l.isEntityAlive(), "tick 30 应当死了");
            h.assertTrue(card.hasLich(), "处决幼体应当诞生玄骸");
            h.assertTrue(card.getLichWeapon() == weapon, "玄骸的武器应当是幼体头顶那把：" + weapon + "，实际 "
                    + card.getLichWeapon());
            h.assertTrue(card.getLichSeed() == finalSeed, "种子应当是幼体刷出来时掷的那个");
            h.assertTrue(card.getLichWeaponLevel() == shownLevel && shownType.equals(card.getLichWeaponType()),
                    "玄骸那把武器的等级、元素应当是幼体倒地时亮的：" + shownLevel + " " + shownType + "，实际 "
                            + card.getLichWeaponLevel() + " " + card.getLichWeaponType());
            h.assertTrue(!shownName.equalsIgnoreCase(card.getLichName()), "名字被占时应当换名：" + card.getLichName());
            h.assertTrue(LichDirector.stateOf(p) == LichState.STALKING, "刚诞生应当在跟踪：" + LichDirector.stateOf(p));
            double birth = ModConfig.KUVA_LICH.lichBirthRage.get();
            h.assertTrue(Math.abs(card.getLichRage() - birth) < 1.0E-3D, "刚诞生的怒气应当是 " + birth);
            h.assertTrue(card.getDecryptionProgress() == 0 && card.getUnlockedCardStatus() == 0, "幼体不给解密进度");
            h.succeed();
        });
    }

    @AfterBatch(batch = ISO_BIRTH)
    public static void afterBirth(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 谁能处决：有玄骸的人永远不行，退给主人 ====================

    @GameTest(template = "empty", batch = ISO_CLAIM, timeoutTicks = 120)
    public static void larvlingClaimant(GameTestHelper h) {
        clearAround(h);
        EntityPlayerMP owner = KuvaTestKit.player(h);
        EntityPlayerMP hunter = KuvaTestKit.player(h);
        giveLich(hunter, 0x22L);
        long hunterSeed = cardOf(hunter).getLichSeed();
        KuvaLarvlingEntity l = spawnLarvling(h, owner.getUniqueID(), 0x33L, owner.getPositionVector().addVector(0.0D, 0.0D, 2.0D));
        h.assertTrue(owner.getUniqueID().equals(l.pickClaimant(hunter.getUniqueID())), "有玄骸的人打倒的，资格人退给主人");
        h.assertTrue(owner.getUniqueID().equals(l.pickClaimant(owner.getUniqueID())), "主人自己打倒的就是主人");
        EntityPlayerMP passer = KuvaTestKit.player(h);
        h.assertTrue(passer.getUniqueID().equals(l.pickClaimant(passer.getUniqueID())), "没有玄骸的路人打倒的就是路人");

        // 有玄骸的人硬处决（开发路径不查资格）：幼体照样死，但他什么都不得，主人也不得
        l.setHealth(1.0F);
        h.assertTrue(l.attackEntityFrom(DamageSource.causePlayerDamage(hunter), 20.0F), "致命一击应当打得进去");
        h.assertTrue(l.getMercyState() == MercyState.DOWNED, "幼体应当倒地");
        h.assertTrue(owner.getUniqueID().equals(l.getMercyQualified()), "倒地时资格人应当是主人");
        h.assertTrue(MercyServer.executeNow(hunter, l) == null, "开发路径应当能开始处决");
        h.runAfterDelay(30, () -> {
            h.assertTrue(!l.isEntityAlive(), "tick 30 应当死了");
            h.assertTrue(cardOf(hunter).getLichSeed() == hunterSeed, "已经有玄骸的人不应当换一只");
            h.assertTrue(!cardOf(owner).hasLich(), "不是主人处决的，主人不应当得到玄骸");
            h.succeed();
        });
    }

    @AfterBatch(batch = ISO_CLAIM)
    public static void afterClaim(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 倒地 30 秒没人处决：消散，什么都没有 ====================

    @GameTest(template = "empty", batch = ISO_TIMEOUT, timeoutTicks = 760)
    public static void larvlingDownedTimeout(GameTestHelper h) {
        clearAround(h);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = cardOf(p);
        KuvaLarvlingEntity l = spawnLarvling(h, p.getUniqueID(), 0x44L, p.getPositionVector().addVector(0.0D, 0.0D, 3.0D));
        l.setHealth(1.0F);
        h.assertTrue(l.attackEntityFrom(DamageSource.causePlayerDamage(p), 20.0F), "致命一击应当打得进去");
        h.assertTrue(l.getMercyState() == MercyState.DOWNED, "幼体应当倒地");
        int seconds = ModConfig.KUVA_LICH.larvlingDownedSeconds.get();
        h.assertTrue(seconds == 30, "默认倒地 30 秒，实际 " + seconds);
        // 人走开，免得站在旁边一直被它当成目标
        p.connection.setPlayerLocation(p.posX - 4.0D, p.posY, p.posZ, 0.0F, 0.0F);
        h.runAfterDelay(seconds * 20L - 20L, () -> {
            h.assertTrue(l.isEntityAlive() && l.getMercyState() == MercyState.DOWNED,
                    "第 " + (seconds - 1) + " 秒应当还倒着：" + l.getMercyState());
            h.runAfterDelay(40, () -> {
                h.assertTrue(!l.isEntityAlive() || l.isDead || l.getMercyState() == MercyState.LEAVING,
                        "超时应当消散：" + l.getMercyState());
                h.assertTrue(!card.hasLich(), "没被处决不应当诞生玄骸");
                h.assertTrue(l.wasEverDowned() && !l.isBirthGiven(), "记成打过、没给过玄骸");
                h.succeed();
            });
        });
    }

    @AfterBatch(batch = ISO_TIMEOUT)
    public static void afterTimeout(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 倒地时接着挨打：无敌，照样能处决 ====================

    @GameTest(template = "empty", batch = ISO_HIT, timeoutTicks = 120)
    public static void larvlingHitWhileDown(GameTestHelper h) {
        clearAround(h);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = cardOf(p);
        KuvaLarvlingEntity l = spawnLarvling(h, p.getUniqueID(), 0x55L, p.getPositionVector().addVector(0.0D, 0.0D, 2.0D));
        l.setHealth(1.0F);
        h.assertTrue(l.attackEntityFrom(DamageSource.causePlayerDamage(p), 20.0F), "致命一击应当打得进去");
        h.assertTrue(l.getMercyState() == MercyState.DOWNED, "幼体应当倒地");
        float downedHealth = l.getHealth();
        // 同一梭子后面的子弹：近战、弹射物各来几下，每下之前清无敌帧（枪械模组就是这么连着打的）
        for (int i = 0; i < 8; i++) {
            l.hurtResistantTime = 0;
            h.assertTrue(!l.attackEntityFrom(DamageSource.causePlayerDamage(p), 20.0F), "倒地时近战不算伤害");
            l.hurtResistantTime = 0;
            h.assertTrue(!l.attackEntityFrom(DamageSource.causeThrownDamage(p, p), 20.0F), "倒地时弹射物不算伤害");
        }
        h.assertTrue(l.isEntityAlive() && l.getMercyState() == MercyState.DOWNED,
                "倒地时挨打应当还倒着，不消散：" + l.getMercyState());
        h.assertTrue(l.getHealth() == downedHealth, "倒地时挨打不掉血：" + l.getHealth());
        // 别的模组的真伤、斩杀（命定之死的致死一击、借 genericKill 的真伤、直接写血量……）同样打不死
        KuvaTestKit.assaultLikeOtherMods(l, p);
        h.runAfterDelay(2, () -> {
            h.assertTrue(l.isEntityAlive() && !l.isDead && l.getMercyState() == MercyState.DOWNED,
                    "别的模组的几种强杀之后应当还倒着：" + l.getMercyState() + "，活着 " + l.isEntityAlive() + "，血 " + l.getHealth());
            h.assertTrue(l.getHealth() == downedHealth, "别的模组的几种强杀之后血量应当补回倒地时的值：" + l.getHealth());
            executeAfterHits(h, p, l, card);
        });
    }

    private static void executeAfterHits(GameTestHelper h, EntityPlayerMP p, KuvaLarvlingEntity l, RequiemCard card) {
        h.assertTrue(p.getUniqueID().equals(l.getMercyQualified()), "资格人还是打倒它的人");
        h.assertTrue(MercyServer.executeNow(p, l) == null, "挨过打照样能处决");
        h.runAfterDelay(30, () -> {
            h.assertTrue(!l.isEntityAlive(), "tick 30 应当死了");
            h.assertTrue(card.hasLich(), "倒地挨过打再处决，照样诞生玄骸");
            h.succeed();
        });
    }

    @AfterBatch(batch = ISO_HIT)
    public static void afterHit(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 奴仆小队：只找有玄骸的人，身边有上限 ====================

    @GameTest(template = "empty", batch = CFG_SQUAD, timeoutTicks = 100)
    public static void thrallSquadsOnlyForLichOwners(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMin, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMax, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadMaxNearby, 4);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 0);

        // 没有玄骸：到点也不放，也不留计时
        EntityPlayerMP none = KuvaTestKit.player(h);
        ThrallDirector.setNext(none, 0);
        ThrallDirector.tick(none, now);
        h.assertTrue(ThrallDirector.nearby(none) == 0, "没有玄骸不应当放奴仆");
        h.assertTrue(ThrallDirector.view(none).nextInTicks() < 0, "没有玄骸不应当计时");

        // 有玄骸但在创造模式：不放
        EntityPlayerMP creative = KuvaTestKit.player(h);
        giveLich(creative, 0x66L);
        creative.setGameType(GameType.CREATIVE);
        ThrallDirector.setNext(creative, 0);
        ThrallDirector.tick(creative, now);
        h.assertTrue(ThrallDirector.nearby(creative) == 0, "创造模式不应当放奴仆");

        // 玄骸被管理员暂停：奴仆也不来
        EntityPlayerMP paused = KuvaTestKit.player(h);
        giveLich(paused, 0x55L);
        cardOf(paused).setLichPaused(true);
        ThrallDirector.setNext(paused, 0);
        ThrallDirector.tick(paused, now);
        h.assertTrue(ThrallDirector.nearby(paused) == 0, "玄骸暂停时不应当放奴仆");
        h.assertTrue("paused".equals(ThrallDirector.blocker(paused)), "暂停应当报 paused，实际 " + ThrallDirector.blocker(paused));
        cardOf(paused).setLichPaused(false);
        h.assertTrue(ThrallDirector.blocker(paused).isEmpty(), "取消暂停后应当能放");

        // 有玄骸：到点放一队（一队 3 只）
        EntityPlayerMP owner = KuvaTestKit.player(h);
        giveLich(owner, 0x77L);
        ThrallDirector.setNext(owner, 0);
        ThrallDirector.tick(owner, now);
        int first = ThrallDirector.nearby(owner);
        // 一队 3 只，第一只以外的贴着它找落点，挨着墙时可能少放
        h.assertTrue(first >= 1 && first <= 3, "有玄骸应当放一队（最多 3 只），实际 " + first);
        h.assertTrue(ThrallDirector.view(owner).nextInTicks() > 0, "放完应当重新计时");

        // 上限 4：再到点只补到 4 只为止；满了就不放
        for (int i = 0; i < 6 && ThrallDirector.nearby(owner) < 4; i++) {
            ThrallDirector.setNext(owner, 0);
            ThrallDirector.tick(owner, now);
            h.assertTrue(ThrallDirector.nearby(owner) <= 4, "不应当超过上限，实际 " + ThrallDirector.nearby(owner));
        }
        h.assertTrue(ThrallDirector.nearby(owner) == 4, "应当补到上限 4，实际 " + ThrallDirector.nearby(owner));
        ThrallDirector.setNext(owner, 0);
        ThrallDirector.tick(owner, now);
        h.assertTrue(ThrallDirector.nearby(owner) == 4, "够数了不应当再放，实际 " + ThrallDirector.nearby(owner));
        for (KuvaSlaveEntity t : h.getLevel().getEntitiesWithinAABB(KuvaSlaveEntity.class,
                owner.getEntityBoundingBox().grow(64.0D), e -> EntityRegistry.getEntry(e.getClass()) == KuvaLichEntities.KUVA_SLAVE.get())) {
            t.setDead();
        }
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD)
    public static void afterSquad(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 奴仆小队：倒数只在能放时走、出生点保护、小时上限、几个人只按一个节奏 ====================

    /** 在别的维度待够一个间隔再回来，不会一回来就来一队：倒数停着，回来至少补到 30 秒 */
    @GameTest(template = "empty", batch = CFG_SQUAD_RETURN, timeoutTicks = 100)
    public static void thrallSquadWaitsAfterReturning(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 0);
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p, 0x81L);
        ThrallDirector.setNext(p, 0);
        // 「主世界不在名单里」= 人在别的维度，走的是同一个判断
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:the_nether"));
        for (int i = 0; i < 20; i++) {
            ThrallDirector.tick(p, now + i * 20L);
        }
        h.assertTrue("dimension".equals(ThrallDirector.blocker(p)), "应当报 dimension，实际 " + ThrallDirector.blocker(p));
        h.assertTrue(ThrallDirector.nearby(p) == 0, "不在名单里的维度不应当放");
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:overworld"));
        ThrallDirector.tick(p, now + 400L);
        h.assertTrue(ThrallDirector.nearby(p) == 0, "刚回来不应当马上放");
        long left = ThrallDirector.view(p).nextInTicks();
        int resume = ModConfig.KUVA_LICH.thrallSquadResumeDelaySeconds.get() * 20;
        h.assertTrue(resume == 30 * 20, "默认应当补到 30 秒，配置读出来是 " + resume + " tick");
        h.assertTrue(left == resume - 20, "回来后应当至少再等 30 秒，实际剩 " + left);
        for (int i = 1; i <= (resume - 20) / 20; i++) {
            ThrallDirector.tick(p, now + 400L + i * 20L);
        }
        h.assertTrue(ThrallDirector.nearby(p) >= 1, "等够 30 秒应当来一队");
        discardThralls(h, p);
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD_RETURN)
    public static void afterSquadReturn(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 回来后补的等待跟着 thrallSquadResumeDelaySeconds 走：0 = 不补，接着剩下的数；改成 10 秒就补到 10 秒 */
    @GameTest(template = "empty", batch = CFG_SQUAD_RESUME, timeoutTicks = 100)
    public static void thrallSquadResumeDelayFollowsConfig(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 0);
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p, 0x86L);

        // 0：倒数早就数完了，一回来当场就来
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadResumeDelaySeconds, 0);
        ThrallDirector.setNext(p, 0);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:the_nether"));
        ThrallDirector.tick(p, now);
        h.assertTrue("dimension".equals(ThrallDirector.blocker(p)), "应当报 dimension，实际 " + ThrallDirector.blocker(p));
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:overworld"));
        ThrallDirector.tick(p, now + 20L);
        h.assertTrue(ThrallDirector.nearby(p) >= 1, "不补等待时回来就该来一队，实际 " + ThrallDirector.nearby(p));
        discardThralls(h, p);

        // 10 秒：回来后剩 10 秒（这一次已经走掉 1 秒）
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadResumeDelaySeconds, 10);
        ThrallDirector.setNext(p, 0);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:the_nether"));
        ThrallDirector.tick(p, now + 40L);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadDimensions, Compat.listOf("minecraft:overworld"));
        ThrallDirector.tick(p, now + 60L);
        long left = ThrallDirector.view(p).nextInTicks();
        h.assertTrue(ThrallDirector.nearby(p) == 0, "补 10 秒时回来不应当马上来");
        h.assertTrue(left == 10 * 20 - 20, "回来后应当剩 9 秒（180 tick），实际剩 " + left);
        for (int i = 1; i <= 9; i++) {
            ThrallDirector.tick(p, now + 60L + i * 20L);
        }
        h.assertTrue(ThrallDirector.nearby(p) >= 1, "等够 10 秒应当来一队");
        discardThralls(h, p);
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD_RESUME)
    public static void afterSquadResume(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 出生点半径内的人不来，半径外的人落点也不落进半径 */
    @GameTest(template = "empty", batch = CFG_SQUAD_SPAWN, timeoutTicks = 100)
    public static void thrallSquadKeepsOffWorldSpawn(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        WorldServer level = h.getLevel();
        BlockPos oldSpawn = level.getSpawnPoint();
        try {
            KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMin, 1);
            KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMax, 1);
            KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadMaxNearby, 32);
            EntityPlayerMP p = KuvaTestKit.player(h);
            giveLich(p, 0x82L);
            // 出生点挪到他东边 30 格
            level.setSpawnPoint(new BlockPos(p.posX + 30.0D, p.posY, p.posZ));

            KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 100);
            ThrallDirector.setNext(p, 0);
            ThrallDirector.tick(p, now);
            h.assertTrue("spawn".equals(ThrallDirector.blocker(p)), "出生点半径内应当报 spawn，实际 " + ThrallDirector.blocker(p));
            h.assertTrue(ThrallDirector.nearby(p) == 0, "出生点半径内不应当放");

            // 半径 24：他在 30 格外能放，但东边一大片落点在半径里
            KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 24);
            h.assertTrue(ThrallDirector.blocker(p).isEmpty(), "出生点半径外应当能放，实际 " + ThrallDirector.blocker(p));
            for (int i = 0; i < 8; i++) {
                ThrallDirector.setNext(p, 0);
                ThrallDirector.tick(p, now + i * 20L);
            }
            List<KuvaSlaveEntity> placed = thralls(h, p);
            h.assertTrue(!placed.isEmpty(), "出生点半径外应当放得出来");
            for (KuvaSlaveEntity t : placed) {
                h.assertTrue(!ThrallDirector.nearSpawn(level, t.posX, t.posZ),
                        "落点不应当在出生点半径内：" + new BlockPos(t));
            }
            discardThralls(h, p);
        } finally {
            level.setSpawnPoint(oldSpawn);
        }
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD_SPAWN)
    public static void afterSquadSpawn(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 一小时满 20 只就不来，最早那批滑出一小时后才再来 */
    @GameTest(template = "empty", batch = CFG_SQUAD_HOUR, timeoutTicks = 100)
    public static void thrallSquadHourlyCap(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 0);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadMaxPerHour, 20);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMin, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMax, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadMaxNearby, 32);
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p, 0x83L);
        for (int i = 0; i < 40 && ThrallDirector.view(p).lastHour() < 20; i++) {
            ThrallDirector.setNext(p, 0);
            ThrallDirector.tick(p, now);
        }
        // 一队会超就少放：正好停在 20
        h.assertTrue(ThrallDirector.view(p).lastHour() == 20, "一小时应当正好放满 20 只，实际 " + ThrallDirector.view(p).lastHour());
        h.assertTrue(ThrallDirector.nearby(p) == 20, "身边应当正好 20 只，实际 " + ThrallDirector.nearby(p));
        ThrallDirector.setNext(p, 0);
        ThrallDirector.tick(p, now + 20L);
        h.assertTrue(ThrallDirector.nearby(p) == 20, "满 20 只后不应当再放，实际 " + ThrallDirector.nearby(p));
        h.assertTrue(ThrallDirector.view(p).nextInTicks() > 60L * 60L * 20L - 100L,
                "满了应当等到最早那批滑出窗口，实际剩 " + ThrallDirector.view(p).nextInTicks());
        // 过了一小时：额度空出来
        ThrallDirector.setNext(p, 0);
        ThrallDirector.tick(p, now + 60L * 60L * 20L + 20L);
        h.assertTrue(ThrallDirector.nearby(p) > 20, "过了一小时应当又能来，实际 " + ThrallDirector.nearby(p));
        discardThralls(h, p);
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD_HOUR)
    public static void afterSquadHour(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 两个有玄骸的人站一起：给一个放了，另一个的倒数也重来、小时额度也记上，不会两倍地来 */
    @GameTest(template = "empty", batch = CFG_SQUAD_PAIR, timeoutTicks = 100)
    public static void thrallSquadSharedRhythm(GameTestHelper h) {
        openBig(h);
        long now = now(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSpawnSafeRadius, 0);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMin, 1);
        KuvaTestKit.override(ModConfig.KUVA_LICH.thrallSquadSizeMax, 1);
        EntityPlayerMP a = KuvaTestKit.player(h);
        EntityPlayerMP b = KuvaTestKit.player(h);
        giveLich(a, 0x84L);
        giveLich(b, 0x85L);
        ThrallDirector.setNext(a, 0);
        ThrallDirector.setNext(b, 0);
        ThrallDirector.tick(a, now);
        h.assertTrue(ThrallDirector.nearby(a) == 1, "应当给 a 放一只，实际 " + ThrallDirector.nearby(a));
        ThrallDirector.tick(b, now);
        h.assertTrue(ThrallDirector.nearby(b) == 1, "b 和 a 站一起，不应当再单独来一队，实际 " + ThrallDirector.nearby(b));
        long minWait = ModConfig.KUVA_LICH.thrallSquadIntervalMinSeconds.get() * 20L - 20L;
        h.assertTrue(ThrallDirector.view(b).nextInTicks() >= minWait,
                "b 的倒数应当重置成一整个间隔，实际剩 " + ThrallDirector.view(b).nextInTicks());
        h.assertTrue(ThrallDirector.view(b).lastHour() == 1, "这一队应当也记进 b 的小时额度，实际 " + ThrallDirector.view(b).lastHour());
        discardThralls(h, a);
        h.succeed();
    }

    @AfterBatch(batch = CFG_SQUAD_PAIR)
    public static void afterSquadPair(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    private static List<KuvaSlaveEntity> thralls(GameTestHelper h, EntityPlayerMP p) {
        return h.getLevel().getEntitiesWithinAABB(KuvaSlaveEntity.class, p.getEntityBoundingBox().grow(64.0D),
                e -> EntityRegistry.getEntry(e.getClass()) == KuvaLichEntities.KUVA_SLAVE.get());
    }

    private static void discardThralls(GameTestHelper h, EntityPlayerMP p) {
        for (KuvaSlaveEntity t : thralls(h, p)) {
            t.setDead();
        }
    }

    // ==================== 奴仆进度分给 48 格内所有有玄骸的人 ====================

    @GameTest(template = "empty", batch = ISO_SHARE, timeoutTicks = 120)
    public static void thrallProgressShared(GameTestHelper h) {
        clearAround(h);
        int range = ModConfig.KUVA_LICH.thrallProgressShareRange.get();
        h.assertTrue(range == 48, "默认共享范围 48 格，实际 " + range);
        EntityPlayerMP killer = KuvaTestKit.player(h);
        giveLich(killer, 0x88L);
        // 场地里的另一个有玄骸的人
        EntityPlayerMP near = KuvaTestKit.player(h);
        giveLich(near, 0x99L);
        near.connection.setPlayerLocation(killer.posX + 3.0D, killer.posY, killer.posZ, 0.0F, 0.0F);
        // 有玄骸、但在 60 格外（在石头里，开创造免得窒息）
        EntityPlayerMP far = KuvaTestKit.player(h);
        giveLich(far, 0xAAL);
        far.setGameType(GameType.CREATIVE);
        far.connection.setPlayerLocation(killer.posX + 60.0D, killer.posY, killer.posZ, 0.0F, 0.0F);
        // 就在旁边、但没有玄骸
        EntityPlayerMP bystander = KuvaTestKit.player(h);
        bystander.setGameType(GameType.CREATIVE);
        bystander.connection.setPlayerLocation(killer.posX - 3.0D, killer.posY, killer.posZ, 0.0F, 0.0F);

        KuvaSlaveEntity thrall = (KuvaSlaveEntity) KuvaLichEntities.KUVA_SLAVE.get().newInstance(h.getLevel());
        h.assertTrue(thrall != null, "应当能造出奴仆");
        Vec3d at = killer.getPositionVector().addVector(0.0D, 0.0D, 2.0D);
        thrall.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        h.assertTrue(h.getLevel().spawnEntity(thrall), "奴仆应当加得进世界");
        thrall.setHealth(1.0F);
        h.assertTrue(thrall.attackEntityFrom(DamageSource.causePlayerDamage(killer), 20.0F), "致命一击应当打得进去");
        h.assertTrue(thrall.getMercyState() == MercyState.DOWNED, "奴仆应当倒地");
        h.assertTrue(MercyServer.executeNow(killer, thrall) == null, "应当能开始处决");
        h.runAfterDelay(30, () -> {
            h.assertTrue(!thrall.isEntityAlive(), "tick 30 应当死了");
            int got = cardOf(killer).getDecryptionProgress();
            h.assertTrue(got > 0, "击杀者应当加进度");
            h.assertTrue(cardOf(near).getDecryptionProgress() == got,
                    "48 格内有玄骸的人应当加一样多：" + got + " / " + cardOf(near).getDecryptionProgress());
            h.assertTrue(cardOf(far).getDecryptionProgress() == 0, "60 格外的不应当加");
            h.assertTrue(cardOf(bystander).getDecryptionProgress() == 0, "没有玄骸的不应当加");
            h.succeed();
        });
    }

    @AfterBatch(batch = ISO_SHARE)
    public static void afterShare(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 工具 ====================

    private static RequiemCard cardOf(EntityPlayerMP p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), () -> new IllegalStateException("测试玩家没有安魂卡能力"));
    }

    /** 直接写上一只玄骸（不走诞生流程，不排诞生通讯） */
    private static void giveLich(EntityPlayerMP p, long salt) {
        long seed = p.getUniqueID().getLeastSignificantBits() ^ salt;
        cardOf(p).beginLich(LichNames.generate(seed), seed,
                LichProfile.weaponIndex(seed, KuvaLichItems.KUVA_WEAPONS.size()), "minecraft:plains", "minecraft:overworld");
    }

    private static KuvaLarvlingEntity spawnLarvling(GameTestHelper h, @Nullable UUID owner, long seed, Vec3d at) {
        KuvaLarvlingEntity l = (KuvaLarvlingEntity) KuvaLichEntities.KUVA_LARVLING.get().newInstance(h.getLevel());
        h.assertTrue(l != null, "应当能造出幼体");
        l.setup(owner, seed);
        l.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        h.assertTrue(h.getLevel().spawnEntity(l), "幼体应当加得进世界");
        return l;
    }

    private static long now(GameTestHelper h) {
        return h.getLevel().getMinecraftServer().getWorld(0).getTotalWorldTime();
    }

    /** 以结构中心为心挖一块 13 × 13 的空地 */
    private static void clearAround(GameTestHelper h) {
        loadTestChunks(h);
        BlockPos c = KuvaTestKit.center(h);
        KuvaTestKit.openArena(h, c.getX() - 6, c.getX() + 6, c.getZ() - 6, c.getZ() + 6);
    }

    /** 导演要在 10~28 格外找落点：挖一块 41 × 41 的封闭场地 */
    private static void openBig(GameTestHelper h) {
        loadTestChunks(h);
        BlockPos c = KuvaTestKit.center(h);
        KuvaTestKit.openArena(h, c.getX() - 20, c.getX() + 20, c.getZ() - 20, c.getZ() + 20);
    }

    private static void loadTestChunks(GameTestHelper h) {
        ChunkPos origin = new ChunkPos(h.absolutePos(BlockPos.ORIGIN));
        for (int dx = -2; dx < 5; dx++) {
            for (int dz = -2; dz < 5; dz++) {
                h.getLevel().getChunkFromChunkCoords(origin.x + dx, origin.z + dz);
            }
        }
    }
}
