package pers.roinflam.kuvalich.gametest;

import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.command.ICommandSender;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.mc112.command.CommandBuildContext;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.world.GameType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.mercy.MercyVariant;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.Finale;
import pers.roinflam.kuvalich.nemesis.FinaleSettlement;
import pers.roinflam.kuvalich.nemesis.Inbox;
import pers.roinflam.kuvalich.nemesis.LichDirector;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.common.util.Constants;
import java.util.Arrays;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/** 终结的记账、落定、收件箱（C1b） */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FinaleTests {

    private static final String LEDGER = "kl_finale_ledger";
    private static final String FAULT = "kl_finale_fault";
    private static final String TABLE = "kl_finale_table";
    private static final String SETTLE_FAULT = "kl_finale_settle_fault";
    private static final String BUILD_FAULT = "kl_finale_build_fault";
    private static final String RESET = "kl_finale_reset";
    private static final String STOP = "kl_finale_stop";
    private static final String DEATH = "kl_finale_death";
    private static final String GONE = "kl_finale_gone";
    private static final String DIM = "kl_finale_dim";
    private static final String STOPPING = "kl_finale_stopping";
    private static final String DIRECT = "kl_finale_direct";

    private FinaleTests() {
    }

    private static RequiemCard card(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), IllegalStateException::new);
    }

    private static int count(EntityPlayer p, Item item) {
        int n = 0;
        for (List<ItemStack> part : Arrays.asList(p.inventory.mainInventory, p.inventory.armorInventory,
                p.inventory.offHandInventory)) {
            for (ItemStack s : part) {
                if (s.getItem() == item) {
                    n += s.getCount();
                }
            }
        }
        return n;
    }

    private static ContainerChest chest(EntityPlayerMP p) {
        ContainerChest c = new ContainerChest(p.inventory, new InventoryBasic("container.chest", false, 27), p);
        c.windowId = 99;
        return c;
    }

    /** 1.12.2：没有 performPrefixedCommand，自己建一份分发器整句执行，失败返回 0 */
    private static int run(ICommandSender sender, String input) {
        MinecraftServer server = sender.getServer();
        Commands commands = new Commands(Commands.CommandSelection.of(server.isDedicatedServer()));
        KuvaBus.post(new RegisterCommandsEvent(commands.getDispatcher(), commands.getSelection(),
                CommandBuildContext.INSTANCE));
        try {
            return commands.getDispatcher().execute(input, new CommandSourceStack(sender, server, input.split(" ")[0]));
        } catch (CommandSyntaxException | RuntimeException e) {
            return 0;
        }
    }

    /** 背包里加收件箱里一共有几个 */
    private static int owned(EntityPlayerMP p, Item item) {
        int n = count(p, item);
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static int inboxTotal(EntityPlayerMP p) {
        return PlayerLedger.getInbox(p).stream().mapToInt(ItemStack::getCount).sum();
    }

    private static Finale sample(int gen) {
        return new Finale(gen, 7L, "Vesk Arru", 3, 0, 20, "fire", "wing",
                Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 30)), Compat.listOf(new ItemStack(Items.DIAMOND, 2)),
                "minecraft:overworld", 0, 64, 0);
    }

    // ==================== 只动账本的 ====================

    @GameTest(template = "empty", batch = LEDGER)
    public static void resolveOnceOnlyAndChecksGeneration(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        card.setMinimumLevelWeapon(1);
        card.setMaximumLevelWeapon(2);
        PlayerLedger.setFinale(p, sample(5));

        h.assertTrue(FinaleSettlement.resolve(p, 4, FinaleSettlement.Choice.VANQUISH) == null && PlayerLedger.hasFinale(p),
                "代数对不上不该落定");
        h.assertTrue(FinaleSettlement.resolveNow(p, 5, FinaleSettlement.Choice.VANQUISH), "代数对上应当落定");
        int min = card.getMinimumLevelWeapon();
        int max = card.getMaximumLevelWeapon();
        h.assertTrue(!PlayerLedger.hasFinale(p) && count(p, KuvaLichItems.KUVA.get()) == 30
                        && count(p, Items.DIAMOND) == 2
                        && count(p, KuvaLichItems.EPHEMERA.get()) == 1 && !PlayerLedger.hasInbox(p),
                "落定后东西应当进背包：赤毒 30、归还的钻石 2、幻纹 1");
        h.assertTrue(min > 1 && max > 2, "武器等级上下限应当提了：" + min + " / " + max);
        ItemStack eph = ItemStack.EMPTY;
        for (ItemStack s : p.inventory.mainInventory) {
            if (s.getItem() == KuvaLichItems.EPHEMERA.get()) {
                eph = s;
            }
        }
        h.assertTrue("Vesk Arru".equals(EphemeraItem.getOrigin(eph)), "幻纹应当写着源自哪只");
        h.assertTrue(EphemeraItem.getType(eph) == pers.roinflam.kuvalich.ephemera.EphemeraType.WING
                && "fire".equals(EphemeraItem.getElement(eph)), "幻纹的款式照账、元素照武器元素");

        h.assertTrue(!FinaleSettlement.resolveNow(p, 5, FinaleSettlement.Choice.VANQUISH), "第二次落定应当什么都不做");
        h.assertTrue(count(p, KuvaLichItems.KUVA.get()) == 30 && card.getMinimumLevelWeapon() == min
                && card.getMaximumLevelWeapon() == max, "第二次不该多发、不该再提上下限");
        h.succeed();
    }

    @GameTest(template = "empty", batch = LEDGER)
    public static void creativeLastSlotLosesNothing(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.setGameType(GameType.CREATIVE);
        for (int i = 0; i < 35; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 30)));
        Inbox.deliver(p, false);
        h.assertTrue(count(p, KuvaLichItems.KUVA.get()) == 30 && !PlayerLedger.hasInbox(p),
                "创造模式只剩 1 格：30 个都该放进去");
        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 100)));
        Inbox.deliver(p, false);
        int inInv = count(p, KuvaLichItems.KUVA.get());
        h.assertTrue(inInv == 64 && inboxTotal(p) == 66, "再来 100 个：凑满那一格，其余留在收件箱：" + inInv + " + " + inboxTotal(p));
        h.succeed();
    }

    @GameTest(template = "empty", batch = LEDGER)
    public static void fullInventoryNeverDrops(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        PlayerLedger.setFinale(p, sample(2));
        h.assertTrue(FinaleSettlement.resolveNow(p, 2, FinaleSettlement.Choice.VANQUISH), "应当落定");
        AxisAlignedBB around = p.getEntityBoundingBox().grow(4.0D);
        h.assertTrue(h.getLevel().getEntitiesWithinAABB(EntityItem.class, around).isEmpty(), "背包满了也不该掉地上");
        h.assertTrue(inboxTotal(p) == 33, "全在收件箱里：" + inboxTotal(p));

        p.inventory.clear();
        p.openContainer = chest(p);
        FinaleSettlement.patrol(p, p.mcServer.getTickCounter());
        h.assertTrue(inboxTotal(p) == 33 && count(p, KuvaLichItems.KUVA.get()) == 0,
                "开着别的容器界面时不投");
        p.openContainer = p.inventoryContainer;
        FinaleSettlement.patrol(p, p.mcServer.getTickCounter());
        h.assertTrue(!PlayerLedger.hasInbox(p) && owned(p, KuvaLichItems.KUVA.get()) == 30
                && count(p, Items.DIAMOND) == 2, "关了界面、有空位，下一次巡检到手");
        h.succeed();
    }

    @GameTest(template = "empty", batch = LEDGER)
    public static void loginNoticeAfterFirstDelivery(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 12)));
        LichDirector.onLogin(p);
        h.assertTrue(!Inbox.patrol(p) && inboxTotal(p) == 12, "登录 10 秒内不投，也不提示");
        Inbox.skipLoginDelay(p);
        h.assertTrue(!Inbox.patrol(p) && !PlayerLedger.hasInbox(p), "第一次投递放得进去：直接放完，不提示");

        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 5)));
        LichDirector.onLogin(p);
        Inbox.skipLoginDelay(p);
        p.openContainer = chest(p);
        h.assertTrue(Inbox.patrol(p) && inboxTotal(p) == 5, "第一次投递放不进去：提示一次，东西留着");
        h.assertTrue(!Inbox.patrol(p), "登录提示只发一次");
        p.openContainer = p.inventoryContainer;
        h.assertTrue(!Inbox.patrol(p) && !PlayerLedger.hasInbox(p), "关了界面照常放进背包");
        h.succeed();
    }

    /** 背包满着、什么都没变时巡检不再解析整箱；腾出格子、收件箱进新东西后照常投 */
    @GameTest(template = "empty", batch = LEDGER)
    public static void fullInventorySkipsRescan(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        InventoryPlayer inv = p.inventory;
        for (int i = 0; i < inv.mainInventory.size(); i++) {
            inv.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        inv.offHandInventory.set(0, new ItemStack(Blocks.DIRT, 64));
        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 40), new ItemStack(Items.DIAMOND, 3)));

        int s = Inbox.scansForTest();
        Inbox.patrol(p);
        h.assertTrue(Inbox.scansForTest() == s + 1 && inboxTotal(p) == 43, "背包满：解析一次，东西都留着");
        Inbox.patrol(p);
        h.assertTrue(Inbox.scansForTest() == s + 1 && inboxTotal(p) == 43, "背包没变：第二次巡检不解析");

        // 直接改堆叠，和吃掉、Q 扔一样不经过 setChanged
        inv.mainInventory.get(5).shrink(64);
        Inbox.patrol(p);
        h.assertTrue(Inbox.scansForTest() == s + 2 && inv.mainInventory.get(5).getItem() == KuvaLichItems.KUVA.get()
                        && inv.mainInventory.get(5).getCount() == 40 && inboxTotal(p) == 3,
                "腾出一格：下一次巡检照常放进去，钻石没地方放留着");
        Inbox.patrol(p);
        Inbox.patrol(p);
        h.assertTrue(Inbox.scansForTest() == s + 3 && inboxTotal(p) == 3, "又满了：解析一次后跳过");

        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 10)));
        Inbox.patrol(p);
        h.assertTrue(Inbox.scansForTest() == s + 4 && inv.mainInventory.get(5).getCount() == 50 && inboxTotal(p) == 3,
                "收件箱进了能叠上的新东西：照常尝试、叠进去");
        h.assertTrue(owned(p, KuvaLichItems.KUVA.get()) == 50 && owned(p, Items.DIAMOND) == 3
                        && h.getLevel().getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D)).isEmpty(),
                "总数不变、没掉地上");
        h.succeed();
    }

    @GameTest(template = "empty", batch = LEDGER)
    public static void loginWaitAppliesToCommandToo(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        PlayerLedger.addToInbox(p, Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 12)));
        LichDirector.onLogin(p);
        FinaleSettlement.patrol(p, p.mcServer.getTickCounter());
        h.assertTrue(inboxTotal(p) == 12, "登录 10 秒内巡检不投");
        int early = run(p, "kuvalich inbox");
        h.assertTrue(early == 0 && inboxTotal(p) == 12 && count(p, KuvaLichItems.KUVA.get()) == 0,
                "登录 10 秒内 /kuvalich inbox 也不投：" + early);
        Inbox.skipLoginDelay(p);
        int rc = run(p, "kuvalich inbox");
        h.assertTrue(rc == 12 && !PlayerLedger.hasInbox(p) && count(p, KuvaLichItems.KUVA.get()) == 12,
                "等待过后普通玩家用 /kuvalich inbox 应当马上收到：" + rc);
        int denied = run(p, "kuvalich lich info " + p.getGameProfile().getName());
        h.assertTrue(denied == 0, "管理子命令对普通玩家仍然不可用");
        h.succeed();
    }

    @GameTest(template = "empty", batch = LEDGER)
    public static void unreadableFinaleItemsKeptInInbox(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        NBTTagCompound f = sample(6).save();
        NBTTagCompound ghost = new NBTTagCompound();
        ghost.setString("id", "klmissingmod:relic");
        ghost.setByte("Count", (byte) 1);
        f.getTagList("returns", Constants.NBT.TAG_COMPOUND).appendTag(ghost.copy());
        f.getTagList("drops", Constants.NBT.TAG_COMPOUND).appendTag(ghost.copy());
        PlayerLedger.putFinaleTag(p, f);

        h.assertTrue(FinaleSettlement.resolveNow(p, 6, FinaleSettlement.Choice.VANQUISH), "应当落定");
        h.assertTrue(!PlayerLedger.hasFinale(p) && count(p, KuvaLichItems.KUVA.get()) == 30
                && count(p, Items.DIAMOND) == 2, "读得出的照常到手");
        NBTTagList inbox = KuvaPlayerData.get().persistedRead(p).getCompoundTag(PlayerLedger.ROOT)
                .getTagList("inbox", Constants.NBT.TAG_COMPOUND);
        int ghosts = 0;
        for (int i = 0; i < inbox.tagCount(); i++) {
            if ("klmissingmod:relic".equals(inbox.getCompoundTagAt(i).getString("id"))) {
                ghosts++;
            }
        }
        h.assertTrue(ghosts == 2 && inbox.tagCount() == 2, "读不出来的两条原样留在收件箱：" + inbox);
        h.succeed();
    }

    // ==================== 落定中途抛异常 ====================

    @GameTest(template = "empty", batch = FAULT)
    public static void resolveFaultKeepsLedger(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        PlayerLedger.setFinale(p, sample(3));
        FinaleSettlement.faultBeforeCommit = () -> {
            throw new IllegalStateException("测试注入");
        };
        boolean threw = false;
        try {
            FinaleSettlement.resolveNow(p, 3, FinaleSettlement.Choice.VANQUISH);
        } catch (IllegalStateException e) {
            threw = true;
        } finally {
            FinaleSettlement.faultBeforeCommit = null;
        }
        h.assertTrue(threw && PlayerLedger.hasFinale(p) && !PlayerLedger.hasInbox(p)
                && count(p, KuvaLichItems.KUVA.get()) == 0, "抛在计算段：账还在、箱子没多、背包没多");
        h.assertTrue(FinaleSettlement.resolveNow(p, 3, FinaleSettlement.Choice.VANQUISH)
                && count(p, KuvaLichItems.KUVA.get()) == 30, "重试一次到手");
        h.assertTrue(!FinaleSettlement.resolveNow(p, 3, FinaleSettlement.Choice.VANQUISH)
                && count(p, KuvaLichItems.KUVA.get()) == 30, "只发一次");
        h.succeed();
    }

    /** 落定一直抛的旧账：管理命令能看到、能在修好后重跑，失败时账原样留着；普通玩家用不了 */
    @GameTest(template = "empty", batch = FAULT)
    public static void ledgerCommandsRetryStuckFinale(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        String name = p.getGameProfile().getName();
        PlayerLedger.setFinale(p, sample(8));
        MinecraftServer op = p.mcServer;
        h.assertTrue(run(p, "kuvalich ledger show " + name) == 0,
                "普通玩家用不了");
        h.assertTrue(run(op, "kuvalich ledger show " + name) == 1, "管理员能查看");
        FinaleSettlement.faultBeforeCommit = () -> {
            throw new IllegalStateException("测试注入");
        };
        int failed;
        try {
            failed = run(op, "kuvalich ledger settle " + name);
        } finally {
            FinaleSettlement.faultBeforeCommit = null;
        }
        h.assertTrue(failed == 0 && PlayerLedger.hasFinale(p) && !PlayerLedger.hasInbox(p)
                && count(p, KuvaLichItems.KUVA.get()) == 0, "落定抛了：命令报失败，账原样留着");
        h.assertTrue(run(op, "kuvalich ledger settle " + name) == 1 && !PlayerLedger.hasFinale(p)
                && count(p, KuvaLichItems.KUVA.get()) == 30, "修好后重跑：落定、东西到手");
        h.assertTrue(run(op, "kuvalich ledger settle " + name) == 0
                && count(p, KuvaLichItems.KUVA.get()) == 30, "没有账了：不做事、不多发");
        h.succeed();
    }

    @AfterBatch(batch = FAULT)
    public static void afterFault(WorldServer level) {
        FinaleSettlement.faultBeforeCommit = null;
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = LEDGER)
    public static void afterLedger(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 定案：掉落表、模拟 S1 登录补落定 ====================

    @GameTest(template = "empty", batch = TABLE, timeoutTicks = 100)
    public static void vanquishTableAndLoginResolve(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichEphemeraChance, 1.0D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.masterKuvaMinAmount, 200);
        KuvaTestKit.override(ModConfig.KUVA_LICH.masterKuvaMaxAmount, 200);
        KuvaTestKit.override(ModConfig.KUVA_LICH.masterRivenSliverMinAmount, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.masterRivenSliverMaxAmount, 3);
        KuvaTestKit.override(ModConfig.KUVA_LICH.requiemUltimatumDropChance, 100.0D);
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        MercyCoreTests.bornByProgress(p, card);
        KuvaMasterEntity lich = MercyCoreTests.summonFront(h, p);
        h.runAfterDelay(2, () -> {
            MercyCoreTests.setCards(card, 3);
            card.addConfiscatedItem(new ItemStack(Items.DIAMOND, 5));
            card.addConfiscatedItem(new ItemStack(Items.APPLE, 3));
            int gen = card.getLichGeneration();
            int weapon = card.getLichWeapon();
            int weaponLevel = card.getLichWeaponLevel();
            String weaponType = card.getLichWeaponType();
            String ephemera = card.getLichEphemera();
            int minBefore = card.getMinimumLevelWeapon();
            int maxBefore = card.getMaximumLevelWeapon();
            h.assertTrue(!ephemera.isEmpty(), "概率 1 时应当带幻纹");

            lich.computeAndApplySuccess(p, card, new BlockPos(lich));
            Finale f = PlayerLedger.getFinale(p);
            h.assertTrue(f != null && f.generation() == gen && ephemera.equals(f.ephemera()) && !card.hasLich(),
                    "定案：账写好、这一轮结束");
            h.assertTrue(card.getMinimumLevelWeapon() == minBefore && card.getMaximumLevelWeapon() == maxBefore,
                    "上下限留到落定再提");
            h.assertTrue(!card.hasConfiscatedItems() && f.returns().size() == 2, "没收的东西搬进账里");

            // 模拟 S1：定案后存了盘、没落定。存档里能看到这条账
            NBTTagCompound saved = p.writeToNBT(new NBTTagCompound());
            h.assertTrue(Services.testing().persistedInSave(saved)
                    .getCompoundTag(PlayerLedger.ROOT).hasKey("finale"), "存档里应当带着账");

            LichDirector.onLogin(p);
            h.assertTrue(!PlayerLedger.hasFinale(p), "登录时应当补落定");
            h.assertTrue(count(p, KuvaLichItems.KUVA.get()) == 0, "登录 10 秒内不投");
            LichDirector.onLogin(p);
            Inbox.skipLoginDelay(p);
            FinaleSettlement.patrol(p, p.mcServer.getTickCounter());
            h.assertTrue(!PlayerLedger.hasInbox(p), "空位够，巡检应当全部投完");

            ItemStack gotWeapon = ItemStack.EMPTY;
            int others = 0;
            List<Item> known = Compat.listOf(KuvaLichItems.LICH_RELIQUARY.get(), KuvaLichItems.RIVEN_SLIVER.get(),
                    KuvaLichItems.KUVA.get(), KuvaLichItems.REQUIEM_ULTIMATUM.get(), KuvaLichItems.EPHEMERA.get(),
                    KuvaLichItems.KUVALICH_GUIDE.get(), Items.DIAMOND, Items.APPLE);
            for (ItemStack s : p.inventory.mainInventory) {
                if (s.isEmpty()) {
                    continue;
                }
                if (KuvaArmory.index(s) >= 0) {
                    h.assertTrue(gotWeapon.isEmpty(), "只该有一把武器");
                    gotWeapon = s;
                } else if (!known.contains(s.getItem())) {
                    others += s.getCount();
                }
            }
            h.assertTrue(!gotWeapon.isEmpty() && KuvaArmory.index(gotWeapon) == weapon && KuvaWeaponUtil.getNumber(gotWeapon) == weaponLevel
                    && weaponType.equals(KuvaWeaponUtil.getType(gotWeapon)), "武器是诞生时定下的那把");
            h.assertTrue(owned(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1, "圣骸匣 1");
            h.assertTrue(owned(p, KuvaLichItems.RIVEN_SLIVER.get()) == 3, "裂罅碎片按配置 3");
            h.assertTrue(owned(p, KuvaLichItems.KUVA.get()) == 200, "赤毒 200 一个不少（拆堆存读）");
            h.assertTrue(owned(p, KuvaLichItems.REQUIEM_ULTIMATUM.get()) == 1, "概率 100 时给一张安魂通牒");
            h.assertTrue(owned(p, KuvaLichItems.EPHEMERA.get()) == 1, "幻纹 1");
            h.assertTrue(others == 1, "高级模组 1 个：" + others);
            h.assertTrue(owned(p, Items.DIAMOND) == 5 && owned(p, Items.APPLE) == 3, "没收的东西全部还回来");
            h.assertTrue(card.getMinimumLevelWeapon() > minBefore || minBefore >= ModConfig.KUVA_LICH.minimumLevel.get(),
                    "下限提了");
            h.assertTrue(card.getMaximumLevelWeapon() > maxBefore || maxBefore >= ModConfig.KUVA_LICH.maximumLevel.get(),
                    "上限提了");
            AxisAlignedBB around = lich.getEntityBoundingBox().grow(8.0D);
            h.assertTrue(h.getLevel().getEntitiesWithinAABB(EntityItem.class, around,
                    e -> e.getItem().getItem() != Item.getItemFromBlock(Blocks.DIRT)).isEmpty(), "地上不该有奖励");
            lich.setDead();
            h.succeed();
        });
    }

    @AfterBatch(batch = TABLE)
    public static void afterTable(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = SETTLE_FAULT, timeoutTicks = 100)
    public static void settleFaultTouchesNothing(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        MercyCoreTests.bornByProgress(p, card);
        KuvaMasterEntity lich = MercyCoreTests.summonFront(h, p);
        h.runAfterDelay(2, () -> {
            MercyCoreTests.setCards(card, 3);
            card.addConfiscatedItem(new ItemStack(Items.DIAMOND, 1));
            // 账上留着一条旧的，落定它时出错：这次定案应当整个不做
            PlayerLedger.setFinale(p, sample(99));
            FinaleSettlement.faultBeforeCommit = () -> {
                throw new IllegalStateException("测试注入");
            };
            boolean threw = false;
            try {
                lich.computeAndApplySuccess(p, card, new BlockPos(lich));
            } catch (IllegalStateException e) {
                threw = true;
            } finally {
                FinaleSettlement.faultBeforeCommit = null;
            }
            h.assertTrue(threw && card.hasLich() && card.hasConfiscatedItems()
                            && card.getOneCard().getItemDamage() == 0 && lich.isEntityAlive(),
                    "定案抛出：卡没扣、玄骸还在、没收的东西还在");
            Finale old = PlayerLedger.getFinale(p);
            h.assertTrue(old != null && old.generation() == 99, "旧账原样留着");

            lich.computeAndApplySuccess(p, card, new BlockPos(lich));
            Finale now = PlayerLedger.getFinale(p);
            h.assertTrue(now != null && now.generation() == card.getLichGeneration() && !card.hasLich(),
                    "再来一次：先落定旧账，再写新账");
            h.assertTrue(owned(p, KuvaLichItems.KUVA.get()) == 30, "旧账的东西到手");
            h.assertTrue(FinaleSettlement.resolveNow(p, now.generation(), FinaleSettlement.Choice.VANQUISH)
                    && owned(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1, "新账落定");
            lich.setDead();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BUILD_FAULT, timeoutTicks = 100)
    public static void finaleBuildFaultTouchesNothing(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        MercyCoreTests.bornByProgress(p, card);
        KuvaMasterEntity lich = MercyCoreTests.summonFront(h, p);
        h.runAfterDelay(2, () -> {
            MercyCoreTests.setCards(card, 3);
            card.addConfiscatedItem(new ItemStack(Items.DIAMOND, 4));
            int gen = card.getLichGeneration();
            Finale.faultOnSave = () -> {
                throw new IllegalStateException("测试注入");
            };
            boolean threw = false;
            try {
                lich.computeAndApplySuccess(p, card, new BlockPos(lich));
            } catch (IllegalStateException e) {
                threw = true;
            } finally {
                Finale.faultOnSave = null;
            }
            h.assertTrue(threw && card.hasLich() && card.getLichGeneration() == gen && card.hasConfiscatedItems()
                            && card.getOneCard().getItemDamage() == 0 && lich.isEntityAlive() && !PlayerLedger.hasFinale(p),
                    "造账抛出：这一轮没结束、卡没扣、没收的东西还在卡上、账上没有");

            lich.computeAndApplySuccess(p, card, new BlockPos(lich));
            Finale f = PlayerLedger.getFinale(p);
            h.assertTrue(f != null && f.generation() == gen && !card.hasLich() && !card.hasConfiscatedItems()
                    && f.returns().size() == 1 && f.returns().get(0).getCount() == 4, "再来一次：没收的东西进了账");
            lich.setDead();
            h.succeed();
        });
    }

    @AfterBatch(batch = BUILD_FAULT)
    public static void afterBuildFault(WorldServer level) {
        Finale.faultOnSave = null;
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = SETTLE_FAULT)
    public static void afterSettleFault(WorldServer level) {
        FinaleSettlement.faultBeforeCommit = null;
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 怜悯之击里的各种收尾 ====================

    private interface AfterSettle {
        void run(EntityPlayerMP p, KuvaMasterEntity lich);
    }

    /** 三刀全对开一场，第 20 tick（定案之后、发奖之前）做 {@code action}，再隔 {@code checkDelay} tick 核：账落定了、只发了一份 */
    private static void afterSettle(GameTestHelper h, AfterSettle action, int checkDelay, AfterSettle check) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        MercyCoreTests.bornByProgress(p, card);
        KuvaMasterEntity lich = MercyCoreTests.summonFront(h, p);
        p.setGameType(GameType.CREATIVE);
        h.runAfterDelay(2, () -> {
            MercyCoreTests.setCards(card, 3);
            lich.forceDowned(p);
            // 下面按正面直刺的定案 tick 等 20；断膝三方要到 24
            MercyServer.setNextVariant(p, MercyVariant.LICH_A);
            h.assertTrue(MercyServer.executeNow(p, lich) == null, "应当能开始处决");
            h.runAfterDelay(20, () -> {
                h.assertTrue(PlayerLedger.hasFinale(p) && !card.hasLich(), "tick 17 已定案、账上有一条");
                h.assertTrue(MercyServer.hasActiveExec(p.getUniqueID()), "处决还在走");
                action.run(p, lich);
                h.runAfterDelay(checkDelay, () -> {
                    check.run(p, lich);
                    h.succeed();
                });
            });
        });
    }

    private static void assertSettledOnce(GameTestHelper h, EntityPlayerMP p, String when) {
        h.assertTrue(!PlayerLedger.hasFinale(p), when + "：账应当落定");
        h.assertTrue(owned(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1, when + "：圣骸匣只有一个，实际 "
                + owned(p, KuvaLichItems.LICH_RELIQUARY.get()));
    }

    @GameTest(template = "empty", batch = RESET, timeoutTicks = 200)
    public static void mercyResetSettles(GameTestHelper h) {
        afterSettle(h, (p, lich) -> {
            int n = MercyServer.resetAround(h.getLevel(), lich.getPositionVector(), 4.0D);
            h.assertTrue(n == 1, "应当处理了这一只");
            assertSettledOnce(h, p, "mercy reset");
            h.assertTrue(!lich.isEntityAlive(), "已定案成功的复位就是快进到死");
            h.assertTrue(!MercyServer.isBusy(p) || !MercyServer.hasActiveExec(p.getUniqueID()), "处决结束");
        }, 160, (p, lich) -> assertSettledOnce(h, p, "等过原来发奖那一拍"));
    }

    @AfterBatch(batch = RESET)
    public static void afterReset(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = STOP, timeoutTicks = 200)
    public static void mercyStopSettles(GameTestHelper h) {
        afterSettle(h, (p, lich) -> {
            h.assertTrue(MercyServer.stop(p) == null, "定案成功后中止应当快进收尾");
            assertSettledOnce(h, p, "mercy stop");
        }, 160, (p, lich) -> assertSettledOnce(h, p, "等过原来发奖那一拍"));
    }

    @AfterBatch(batch = STOP)
    public static void afterStop(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = DEATH, timeoutTicks = 200)
    public static void executorDiesAfterSettle(GameTestHelper h) {
        List<EntityPlayerMP> respawned = new ArrayList<>();
        afterSettle(h, (p, lich) -> {
            p.setGameType(GameType.SURVIVAL);
            KuvaTestKit.killCommand(h, p);
            h.assertTrue(!p.isEntityAlive(), "处决者应当死了");
            h.assertTrue(!PlayerLedger.hasFinale(p) && owned(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1
                    && count(p, KuvaLichItems.LICH_RELIQUARY.get()) == 0, "死了：落定进收件箱、不往死人背包里放");
            EntityPlayerMP fresh = new EntityPlayerMP(p.mcServer, h.getLevel(), p.getGameProfile(), new PlayerInteractionManager(h.getLevel()));
            fresh.connection = p.connection;
            fresh.copyFrom(p, true);
            respawned.add(fresh);
            h.assertTrue(owned(fresh, KuvaLichItems.LICH_RELIQUARY.get()) == 1 && !PlayerLedger.hasFinale(fresh),
                    "重生后收件箱跟过来");
        }, 5, (p, lich) -> h.assertTrue(owned(respawned.get(0), KuvaLichItems.LICH_RELIQUARY.get()) == 1, "只有一份"));
    }

    @AfterBatch(batch = DEATH)
    public static void afterDeath(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = GONE, timeoutTicks = 200)
    public static void targetDiscardedAfterSettle(GameTestHelper h) {
        afterSettle(h, (p, lich) -> {
            lich.setDead();
            // 1.12.2：setDead 只打标记，世界下一 tick 才移走、走 onRemovedFromWorld
            h.runAfterDelay(1, () -> assertSettledOnce(h, p, "玄骸被别的模组移除"));
        }, 160, (p, lich) -> assertSettledOnce(h, p, "等过原来发奖那一拍"));
    }

    @AfterBatch(batch = GONE)
    public static void afterGone(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @GameTest(template = "empty", batch = DIM, timeoutTicks = 200)
    public static void executorChangesDimensionAfterSettle(GameTestHelper h) {
        afterSettle(h, (p, lich) -> {
            MercyServer.onExecutorGone(p, MercyServer.Gone.DIMENSION);
            assertSettledOnce(h, p, "换维度");
        }, 160, (p, lich) -> assertSettledOnce(h, p, "等过原来发奖那一拍"));
    }

    @AfterBatch(batch = DIM)
    public static void afterDim(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    /** 关服那一下的处理要单独一个 batch：它会清掉所有进行中的处决 */
    @GameTest(template = "empty", batch = STOPPING, timeoutTicks = 200)
    public static void serverStoppingSettles(GameTestHelper h) {
        afterSettle(h, (p, lich) -> {
            MercyServer.onServerStopping(new ServerStoppingEvent(p.mcServer));
            assertSettledOnce(h, p, "关服");
            h.assertTrue(!MercyServer.hasActiveExec(p.getUniqueID()), "关服后不该还有进行中的处决");
            lich.setDead();
        }, 5, (p, lich) -> assertSettledOnce(h, p, "关服之后"));
    }

    @AfterBatch(batch = STOPPING)
    public static void afterStopping(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 怜悯之击关着：直接判定当场落定 ====================

    @GameTest(template = "empty", batch = DIRECT, timeoutTicks = 100)
    public static void directSuccessSettlesAtOnce(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        MercyCoreTests.bornByProgress(p, card);
        KuvaMasterEntity lich = MercyCoreTests.summonFront(h, p);
        h.runAfterDelay(2, () -> {
            KuvaTestKit.override(ModConfig.KUVA_LICH.mercyEnabled, false);
            MercyCoreTests.setCards(card, 3);
            lich.resolveForOwner(p);
            h.assertTrue(!card.hasLich() && !PlayerLedger.hasFinale(p), "直接判定：定案后当场落定");
            h.assertTrue(owned(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1
                    && count(p, KuvaLichItems.LICH_RELIQUARY.get()) == 0, "投递等碎裂之后");
            h.runAfterDelay(14, () -> {
                h.assertTrue(count(p, KuvaLichItems.LICH_RELIQUARY.get()) == 1
                        && !PlayerLedger.hasInbox(p), "碎裂之后进背包");
                lich.setDead();
                h.succeed();
            });
        });
    }

    @AfterBatch(batch = DIRECT)
    public static void afterDirect(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
