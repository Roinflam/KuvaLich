package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.ServerSafe;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.item.Item;
import net.minecraft.init.Blocks;
import java.util.List;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.EnumDyeColor;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.KuvaEventBus;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;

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

    private static int countItem(EntityPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.inventory.mainInventory) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        for (ItemStack s : p.inventory.armorInventory) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        for (ItemStack s : p.inventory.offHandInventory) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static WarframeModules wm(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().modules(p), IllegalStateException::new);
    }

    /** 下线后能力已失效，临时恢复一下读完再失效回去 */
    private static boolean ephemeraInCapability(EntityPlayer p) {
        WarframeModules m = KuvaPlayerData.get().modules(p);
        if (m != null) {
            return !m.getEphemera().isEmpty();
        }
        Services.testing().revivePlayerData(p);
        try {
            return !wm(p).getEphemera().isEmpty();
        } finally {
            Services.testing().invalidatePlayerData(p);
        }
    }

    /** 开着战甲军械库、幻纹格里那件拿在光标上 */
    private static RequiemWarframeTableMenu armoryWithEphemeraOnCursor(GameTestHelper h, EntityPlayerMP p) {
        wm(p).setEphemera(EphemeraItem.create(EphemeraType.ORBIT, "fire", "Vesk Arru"));
        RequiemWarframeTableMenu menu = new RequiemWarframeTableMenu(0, p.inventory, p.world, p.getPosition());
        p.openContainer = menu;
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(p.inventory.getItemStack().getItem() == KuvaLichItems.EPHEMERA.get(), "幻纹应当拿在光标上");
        return menu;
    }

    /** 背包 + 能力里 + 光标 + 待领取里的幻纹件数 */
    private static int ephemeraOwned(EntityPlayerMP p) {
        int n = countItem(p, KuvaLichItems.EPHEMERA.get());
        if (ephemeraInCapability(p)) {
            n++;
        }
        if (p.inventory.getItemStack().getItem() == KuvaLichItems.EPHEMERA.get()) {
            n += p.inventory.getItemStack().getCount();
        }
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.getItem() == KuvaLichItems.EPHEMERA.get()) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static int ephemeraOnGround(WorldServer level, Vec3d at) {
        int n = 0;
        for (EntityItem e : level.getEntitiesWithinAABB(EntityItem.class, ServerSafe.box(at, at).grow(6.0D))) {
            if (e.getItem().getItem() == KuvaLichItems.EPHEMERA.get()) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void logoutWithEphemeraOnCursor(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, p);
        Vec3d at = p.getPositionVector();
        MockPlayers.leaveServer(p);
        h.assertTrue(p.openContainer == p.inventoryContainer, "下线后界面应当关了");
        h.assertTrue(ephemeraOwned(p) == 1, "下线：幻纹应当在背包或待领取里，实际 " + ephemeraOwned(p) + " 件");
        h.assertTrue(ephemeraOnGround(h.getLevel(), at) == 0, "下线：幻纹不该掉在地上");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH_TRAVEL, timeoutTicks = 60)
    public static void travelWithEphemeraOnCursor(GameTestHelper h) {
        WorldServer nether = h.getLevel().getMinecraftServer().getWorld(-1);
        h.assertTrue(nether != null, "测试服应当有下界");
        nether.getChunkFromChunkCoords(0, 0);

        EntityPlayerMP a = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, a);
        // 1.12.2 没有 teleportTo，跨维度传送都走 changeDimension；这里用指定落点的传送器代替「直接传到某个坐标」
        ITeleporter at = (world, entity, yaw) -> entity.setLocationAndAngles(0.5D, 100.0D, 0.5D, 0.0F, 0.0F);
        a.changeDimension(-1, at);
        h.assertTrue(a.world == nether, "teleportTo 应当到了下界");
        h.assertTrue(ephemeraOwned(a) == 1, "teleportTo：光标上的幻纹应当还在，实际 " + ephemeraOwned(a) + " 件");

        // changeDimension 去下界要先踩过传送门（没有入口位置会空指针），去末地不用，所以这条走末地
        WorldServer end = h.getLevel().getMinecraftServer().getWorld(1);
        h.assertTrue(end != null, "测试服应当有末地");
        EntityPlayerMP b = KuvaTestKit.player(h);
        armoryWithEphemeraOnCursor(h, b);
        b.changeDimension(1);
        h.assertTrue(b.world == end, "changeDimension 应当到了末地");
        h.assertTrue(ephemeraOwned(b) == 1, "changeDimension：光标上的幻纹应当还在，实际 " + ephemeraOwned(b) + " 件");
        h.succeed();
    }

    private static KuvaSlaveEntity downedThrall(GameTestHelper h, EntityPlayerMP p) {
        ChunkPos origin = new ChunkPos(h.absolutePos(BlockPos.ORIGIN));
        for (int dx = -1; dx < 4; dx++) {
            for (int dz = -1; dz < 4; dz++) {
                h.getLevel().getChunkFromChunkCoords(origin.x + dx, origin.z + dz);
            }
        }
        KuvaSlaveEntity thrall = new KuvaSlaveEntity(h.getLevel());
        Vec3d at = p.getPositionVector().addVector(1.0D, 0.0D, 1.5D);
        thrall.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        thrall.setNoAI(true);
        h.assertTrue(h.getLevel().spawnEntity(thrall), "奴仆应当加得进世界");
        thrall.forceDowned(p);
        return thrall;
    }

    @GameTest(template = "empty", batch = BATCH_MERCY, timeoutTicks = 60)
    public static void lockedDropGoesBack(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        KuvaSlaveEntity thrall = downedThrall(h, p);
        h.assertTrue(MercyServer.executeNow(p, thrall) == null && MercyServer.isBusy(p), "应当进入处决锁定");
        AxisAlignedBB around = p.getEntityBoundingBox().grow(8.0D);
        h.getLevel().getEntitiesWithinAABB(EntityItem.class, around).forEach(EntityItem::setDead);
        try {
            // 1.12.2：对应 1.20.1 drop(stack, true) 的是发扔出事件、记下扔出者的这一个；三个参数的 dropItem 不发事件
            ForgeHooks.onPlayerTossEvent(p, new ItemStack(Items.ARROW, 12), true);
            p.inventory.currentItem = 0;
            p.inventory.setInventorySlotContents(0, new ItemStack(Items.GOLD_INGOT, 5));
            p.dropItem(false);
            int ground = 0;
            for (EntityItem e : h.getLevel().getEntitiesWithinAABB(EntityItem.class, around)) {
                if (!e.isDead) {
                    ground += e.getItem().getCount();
                }
            }
            h.assertTrue(ground == 0, "锁定中扔的东西不该落地，地上 " + ground + " 件");
            h.assertTrue(countItem(p, Items.ARROW) == 12, "drop(stack, true) 的箭应当回背包，实际 "
                    + countItem(p, Items.ARROW));
            h.assertTrue(countItem(p, Items.GOLD_INGOT) == 5, "drop(false) 扔出的那件应当回背包，实际 "
                    + countItem(p, Items.GOLD_INGOT));
        } finally {
            MercyServer.onExecutorGone(p, MercyServer.Gone.LOGOUT);
            thrall.setDead();
        }
        h.succeed();
    }

    /** 1.12.2 的装备掉率只有 protected 数组，没有 setDropChance */
    private static final class ArmedZombie extends EntityZombie {
        ArmedZombie(World level) {
            super(level);
        }

        void setMainHandDropChance(float chance) {
            this.inventoryHandsDropChances[EntityEquipmentSlot.MAINHAND.getIndex()] = chance;
        }
    }

    private static EntityZombie armedZombie(GameTestHelper h) {
        ArmedZombie z = new ArmedZombie(h.getLevel());
        Vec3d at = h.absoluteVec(new Vec3d(1.5D, 1.0D, 1.5D));
        z.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAI(true);
        z.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
        // 大于 1 的掉率是必掉，结果不随机
        z.setMainHandDropChance(2.0F);
        h.getLevel().spawnEntity(z);
        return z;
    }

    private static int diamondsNear(GameTestHelper h, EntityLivingBase e) {
        int n = 0;
        for (EntityItem it : h.getLevel().getEntitiesWithinAABB(EntityItem.class, e.getEntityBoundingBox().grow(4.0D))) {
            // 1.12.2：setDead 过的掉落物要到下一 tick 才从世界里拿走，同一 tick 里还查得到
            if (!it.isDead && it.getItem().getItem() == Items.DIAMOND) {
                n += it.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void killFiresDropsAndCancelStops(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie seen = armedZombie(h);
        int[] fired = new int[1];
        Consumer<LivingDropsEvent> watch = e -> {
            if (e.getEntity() == seen) {
                fired[0]++;
            }
        };
        KuvaEventBus.Handle watching = KuvaBus.on(LivingDropsEvent.class, EventPriority.NORMAL, false, watch);
        try {
            seen.attackEntityFrom(DamageSource.causePlayerDamage(p), 1000.0F);
        } finally {
            watching.run();
        }
        h.assertTrue(!seen.isEntityAlive(), "第一只应当死了");
        h.assertTrue(fired[0] == 1, "掉落事件应当收到一次，实际 " + fired[0]);
        h.assertTrue(diamondsNear(h, seen) == 1, "没取消：钻石应当掉一个，实际 " + diamondsNear(h, seen));
        h.getLevel().getEntitiesWithinAABB(EntityItem.class, seen.getEntityBoundingBox().grow(4.0D)).forEach(EntityItem::setDead);

        EntityZombie stopped = armedZombie(h);
        Consumer<LivingDropsEvent> cancel = e -> {
            if (e.getEntity() == stopped) {
                e.setCanceled(true);
            }
        };
        KuvaEventBus.Handle canceling = KuvaBus.on(LivingDropsEvent.class, EventPriority.NORMAL, false, cancel);
        try {
            stopped.attackEntityFrom(DamageSource.causePlayerDamage(p), 1000.0F);
        } finally {
            canceling.run();
        }
        h.assertTrue(!stopped.isEntityAlive(), "第二只应当死了");
        h.assertTrue(diamondsNear(h, stopped) == 0, "取消后不该掉，实际 " + diamondsNear(h, stopped));
        h.succeed();
    }

    /** dropLoot 抛异常的怪（1.12.2 里对应 1.20.1 的 dropCustomDeathLoot） */
    private static final class BrokenLootZombie extends EntityZombie {
        BrokenLootZombie(World level) {
            super(level);
        }

        @Override
        protected void dropLoot(boolean wasRecentlyHit, int lootingModifier, DamageSource source) {
            throw new IllegalStateException("测试用：掉落途中抛异常");
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void brokenLootDoesNotStickCapture(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        BrokenLootZombie z = new BrokenLootZombie(h.getLevel());
        Vec3d at = h.absoluteVec(new Vec3d(1.5D, 1.0D, 1.5D));
        z.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAI(true);
        h.getLevel().spawnEntity(z);
        try {
            z.attackEntityFrom(DamageSource.causePlayerDamage(p), 1000.0F);
        } catch (IllegalStateException expected) {
            // 就是要它抛
        }
        EntitySheep sheep = new EntitySheep(h.getLevel());
        Vec3d s = h.absoluteVec(new Vec3d(3.5D, 1.0D, 3.5D));
        sheep.setLocationAndAngles(s.x, s.y, s.z, 0.0F, 0.0F);
        sheep.setNoAI(true);
        sheep.setFleeceColor(EnumDyeColor.WHITE);
        h.getLevel().spawnEntity(sheep);
        AxisAlignedBB box = sheep.getEntityBoundingBox().grow(3.0D);
        h.getLevel().getEntitiesWithinAABB(EntityItem.class, box).forEach(EntityItem::setDead);
        // 1.12.2 的剪羊毛：onSheared 只给出掉落清单，由剪刀（ItemShears）把它们扔到世界里
        List<ItemStack> sheared = sheep.onSheared(new ItemStack(Items.SHEARS), h.getLevel(), sheep.getPosition(), 0);
        for (ItemStack st : sheared) {
            sheep.entityDropItem(st, 1.0F);
        }
        int wool = 0;
        for (EntityItem it : h.getLevel().getEntitiesWithinAABB(EntityItem.class, box)) {
            if (it.getItem().getItem() == Item.getItemFromBlock(Blocks.WOOL)) {
                wool += it.getItem().getCount();
            }
        }
        h.assertTrue(wool >= 1, "前一只怪掉落途中抛了异常，之后剪羊毛照样该掉羊毛，实际 " + wool);
        h.succeed();
    }

    private static void fullyCharge(EntityPlayer p) {
        MockPlayers.setSwingTicks(p, 200);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void attackSeesChargeBeforeReset(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie z = new EntityZombie(h.getLevel());
        Vec3d at = p.getPositionVector().addVector(1.0D, 0.0D, 0.0D);
        z.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        z.setNoAI(true);
        h.getLevel().spawnEntity(z);
        float[] seen = {-1.0F};
        Consumer<AttackEntityEvent> watch = e -> {
            if (e.getEntity() == p) {
                seen[0] = p.getCooledAttackStrength(0.5F);
            }
        };
        KuvaEventBus.Handle watching = KuvaBus.on(AttackEntityEvent.class, EventPriority.NORMAL, false, watch);
        try {
            fullyCharge(p);
            p.attackTargetEntityWithCurrentItem(z);
        } finally {
            watching.run();
        }
        h.assertTrue(seen[0] >= 0.999F, "攻击事件里应当读到清零前的满蓄力，实际 " + seen[0]);
        h.assertTrue(p.getCooledAttackStrength(0.5F) < 0.5F, "攻击完蓄力应当清了，实际 " + p.getCooledAttackStrength(0.5F));

        EntityItem notAttackable = new EntityItem(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.STICK));
        notAttackable.setNoPickupDelay();
        notAttackable.setPickupDelay(32767);
        h.getLevel().spawnEntity(notAttackable);
        fullyCharge(p);
        p.attackTargetEntityWithCurrentItem(notAttackable);
        float after = p.getCooledAttackStrength(0.5F);
        notAttackable.setDead();
        h.assertTrue(after >= 0.999F, "打不可攻击的实体不该清蓄力，实际 " + after);
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_MERCY)
    public static void afterMercy(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_TRAVEL)
    public static void afterTravel(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
