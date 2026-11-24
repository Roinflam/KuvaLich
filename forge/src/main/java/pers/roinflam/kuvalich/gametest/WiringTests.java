package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;

import java.lang.reflect.Field;
import java.util.function.Consumer;

/**
 * 接线测试：全部调真的原版方法（下线、跨维度、扔东西、打死怪、剪羊毛、攻击），不直接发事件，
 * 证明本模组挂在这些原版流程上的处理真的接上了。换加载器以后这些就是接线本身的检查。
 *
 * <p>观察事件的那几处（掉落、攻击）只是挂个监听看一眼，测试自己不发事件。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WiringTests {

    private static final String BATCH = "kl_wiring";
    // 处决锁定、跨维度各自单独一个 batch：锁定是全局表，传送会把玩家带出测试场地
    private static final String BATCH_MERCY = "kl_wiring_mercy";
    private static final String BATCH_TRAVEL = "kl_wiring_travel";
    private static final int EPH = RequiemWarframeTableMenu.EPHEMERA_SLOT;

    private WiringTests() {
    }

    private static WarframeModules wm(Player p) {
        return p.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).orElseThrow(IllegalStateException::new);
    }

    /** 下线后能力已失效，临时恢复一下读完再失效回去 */
    private static boolean ephemeraInCapability(Player p) {
        WarframeModules m = p.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).orElse(null);
        if (m != null) {
            return !m.getEphemera().isEmpty();
        }
        p.reviveCaps();
        try {
            return !wm(p).getEphemera().isEmpty();
        } finally {
            p.invalidateCaps();
        }
    }

    /** 开着战甲军械库、幻纹格里那件拿在光标上 */
    private static RequiemWarframeTableMenu armoryWithEphemeraOnCursor(GameTestHelper h, ServerPlayer p) {
        wm(p).setEphemera(EphemeraItem.create(EphemeraType.ORBIT, "fire", "Vesk Arru"));
        RequiemWarframeTableMenu menu = new RequiemWarframeTableMenu(0, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = menu;
        menu.clicked(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(menu.getCarried().is(KuvaLichItems.EPHEMERA.get()), "幻纹应当拿在光标上");
        return menu;
    }

    /** 背包 + 能力里 + 光标 + 待领取里的幻纹件数 */
    private static int ephemeraOwned(ServerPlayer p) {
        int n = p.getInventory().countItem(KuvaLichItems.EPHEMERA.get());
        if (ephemeraInCapability(p)) {
            n++;
        }
        if (p.containerMenu.getCarried().is(KuvaLichItems.EPHEMERA.get())) {
            n += p.containerMenu.getCarried().getCount();
        }
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.is(KuvaLichItems.EPHEMERA.get())) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static int ephemeraOnGround(ServerLevel level, Vec3 at) {
        int n = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(6.0D))) {
            if (e.getItem().is(KuvaLichItems.EPHEMERA.get())) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void logoutWithEphemeraOnCursor(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, p);
        Vec3 at = p.position();
        h.getLevel().getServer().getPlayerList().remove(p);
        h.assertTrue(p.containerMenu == p.inventoryMenu, "下线后界面应当关了");
        h.assertTrue(ephemeraOwned(p) == 1, "下线：幻纹应当在背包或待领取里，实际 " + ephemeraOwned(p) + " 件");
        h.assertTrue(ephemeraOnGround(h.getLevel(), at) == 0, "下线：幻纹不该掉在地上");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH_TRAVEL, timeoutTicks = 60)
    public static void travelWithEphemeraOnCursor(GameTestHelper h) {
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "测试服应当有下界");
        nether.getChunk(0, 0);

        ServerPlayer a = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, a);
        a.teleportTo(nether, 0.5D, 100.0D, 0.5D, 0.0F, 0.0F);
        h.assertTrue(a.level() == nether, "teleportTo 应当到了下界");
        h.assertTrue(ephemeraOwned(a) == 1, "teleportTo：光标上的幻纹应当还在，实际 " + ephemeraOwned(a) + " 件");

        // changeDimension 去下界要先踩过传送门（没有入口位置会空指针），去末地不用，所以这条走末地
        ServerLevel end = h.getLevel().getServer().getLevel(Level.END);
        h.assertTrue(end != null, "测试服应当有末地");
        ServerPlayer b = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, b);
        b.changeDimension(end);
        h.assertTrue(b.level() == end, "changeDimension 应当到了末地");
        h.assertTrue(ephemeraOwned(b) == 1, "changeDimension：光标上的幻纹应当还在，实际 " + ephemeraOwned(b) + " 件");
        h.succeed();
    }

    private static KuvaSlaveEntity downedThrall(GameTestHelper h, ServerPlayer p) {
        ChunkPos origin = new ChunkPos(h.absolutePos(BlockPos.ZERO));
        for (int dx = -1; dx < 4; dx++) {
            for (int dz = -1; dz < 4; dz++) {
                h.getLevel().getChunk(origin.x + dx, origin.z + dz);
            }
        }
        KuvaSlaveEntity thrall = KuvaLichEntities.KUVA_SLAVE.get().create(h.getLevel());
        Vec3 at = p.position().add(1.0D, 0.0D, 1.5D);
        thrall.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        thrall.setNoAi(true);
        h.assertTrue(h.getLevel().addFreshEntity(thrall), "奴仆应当加得进世界");
        thrall.forceDowned(p);
        return thrall;
    }

    @GameTest(template = "empty", batch = BATCH_MERCY, timeoutTicks = 60)
    public static void lockedDropGoesBack(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        KuvaSlaveEntity thrall = downedThrall(h, p);
        h.assertTrue(MercyServer.executeNow(p, thrall) == null && MercyServer.isBusy(p), "应当进入处决锁定");
        AABB around = p.getBoundingBox().inflate(8.0D);
        h.getLevel().getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        try {
            p.drop(new ItemStack(Items.ARROW, 12), true);
            p.getInventory().selected = 0;
            p.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
            p.drop(false);
            int ground = 0;
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, around)) {
                ground += e.getItem().getCount();
            }
            h.assertTrue(ground == 0, "锁定中扔的东西不该落地，地上 " + ground + " 件");
            h.assertTrue(p.getInventory().countItem(Items.ARROW) == 12, "drop(stack, true) 的箭应当回背包，实际 "
                    + p.getInventory().countItem(Items.ARROW));
            h.assertTrue(p.getInventory().countItem(Items.GOLD_INGOT) == 5, "drop(false) 扔出的那件应当回背包，实际 "
                    + p.getInventory().countItem(Items.GOLD_INGOT));
        } finally {
            MercyServer.onExecutorGone(p, MercyServer.Gone.LOGOUT);
            thrall.discard();
        }
        h.succeed();
    }

    private static Zombie armedZombie(GameTestHelper h) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(1.5D, 1.0D, 1.5D));
        z.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAi(true);
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
        // 大于 1 的掉率是必掉，结果不随机
        z.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    private static int diamondsNear(GameTestHelper h, LivingEntity e) {
        int n = 0;
        for (ItemEntity it : h.getLevel().getEntitiesOfClass(ItemEntity.class, e.getBoundingBox().inflate(4.0D))) {
            if (it.getItem().is(Items.DIAMOND)) {
                n += it.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void killFiresDropsAndCancelStops(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie seen = armedZombie(h);
        int[] fired = new int[1];
        Consumer<LivingDropsEvent> watch = e -> {
            if (e.getEntity() == seen) {
                fired[0]++;
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, watch);
        try {
            seen.hurt(p.damageSources().playerAttack(p), 1000.0F);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(watch);
        }
        h.assertTrue(!seen.isAlive(), "第一只应当死了");
        h.assertTrue(fired[0] == 1, "掉落事件应当收到一次，实际 " + fired[0]);
        h.assertTrue(diamondsNear(h, seen) == 1, "没取消：钻石应当掉一个，实际 " + diamondsNear(h, seen));
        h.getLevel().getEntitiesOfClass(ItemEntity.class, seen.getBoundingBox().inflate(4.0D)).forEach(ItemEntity::discard);

        Zombie stopped = armedZombie(h);
        Consumer<LivingDropsEvent> cancel = e -> {
            if (e.getEntity() == stopped) {
                e.setCanceled(true);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, cancel);
        try {
            stopped.hurt(p.damageSources().playerAttack(p), 1000.0F);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }
        h.assertTrue(!stopped.isAlive(), "第二只应当死了");
        h.assertTrue(diamondsNear(h, stopped) == 0, "取消后不该掉，实际 " + diamondsNear(h, stopped));
        h.succeed();
    }

    /** dropCustomDeathLoot 抛异常的怪 */
    private static final class BrokenLootZombie extends Zombie {
        BrokenLootZombie(Level level) {
            super(EntityType.ZOMBIE, level);
        }

        @Override
        protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
            throw new IllegalStateException("测试用：掉落途中抛异常");
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void brokenLootDoesNotStickCapture(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        BrokenLootZombie z = new BrokenLootZombie(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(1.5D, 1.0D, 1.5D));
        z.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        try {
            z.hurt(p.damageSources().playerAttack(p), 1000.0F);
        } catch (IllegalStateException expected) {
            // 就是要它抛
        }
        Sheep sheep = EntityType.SHEEP.create(h.getLevel());
        Vec3 s = h.absoluteVec(new Vec3(3.5D, 1.0D, 3.5D));
        sheep.moveTo(s.x, s.y, s.z, 0.0F, 0.0F);
        sheep.setNoAi(true);
        sheep.setColor(DyeColor.WHITE);
        h.getLevel().addFreshEntity(sheep);
        AABB box = sheep.getBoundingBox().inflate(3.0D);
        h.getLevel().getEntitiesOfClass(ItemEntity.class, box).forEach(ItemEntity::discard);
        sheep.shear(SoundSource.PLAYERS);
        int wool = 0;
        for (ItemEntity it : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
            if (it.getItem().is(Items.WHITE_WOOL)) {
                wool += it.getItem().getCount();
            }
        }
        h.assertTrue(wool >= 1, "前一只怪掉落途中抛了异常，之后剪羊毛照样该掉羊毛，实际 " + wool);
        h.succeed();
    }

    private static final Field ATTACK_TICKER;

    static {
        try {
            ATTACK_TICKER = LivingEntity.class.getDeclaredField("attackStrengthTicker");
            ATTACK_TICKER.setAccessible(true);
        } catch (NoSuchFieldException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static void fullyCharge(Player p) {
        try {
            ATTACK_TICKER.setInt(p, 200);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void attackSeesChargeBeforeReset(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        Vec3 at = p.position().add(1.0D, 0.0D, 0.0D);
        z.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        float[] seen = {-1.0F};
        Consumer<AttackEntityEvent> watch = e -> {
            if (e.getEntity() == p) {
                seen[0] = p.getAttackStrengthScale(0.5F);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, AttackEntityEvent.class, watch);
        try {
            fullyCharge(p);
            p.attack(z);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(watch);
        }
        h.assertTrue(seen[0] >= 0.999F, "攻击事件里应当读到清零前的满蓄力，实际 " + seen[0]);
        h.assertTrue(p.getAttackStrengthScale(0.5F) < 0.5F, "攻击完蓄力应当清了，实际 " + p.getAttackStrengthScale(0.5F));

        ItemEntity notAttackable = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.STICK));
        notAttackable.setNoPickUpDelay();
        notAttackable.setPickUpDelay(32767);
        h.getLevel().addFreshEntity(notAttackable);
        fullyCharge(p);
        p.attack(notAttackable);
        float after = p.getAttackStrengthScale(0.5F);
        notAttackable.discard();
        h.assertTrue(after >= 0.999F, "打不可攻击的实体不该清蓄力，实际 " + after);
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_MERCY)
    public static void afterMercy(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_TRAVEL)
    public static void afterTravel(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
