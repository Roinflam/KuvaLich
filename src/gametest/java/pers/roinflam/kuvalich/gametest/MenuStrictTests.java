package pers.roinflam.kuvalich.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketClickWindow;
import net.minecraft.network.play.client.CPacketClientStatus;
import net.minecraft.network.play.client.CPacketCloseWindow;
import net.minecraft.network.play.client.CPacketConfirmTransaction;
import net.minecraft.network.play.server.SPacketWindowProperty;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemEvolveMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemRecastMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * 安魂界面的物品去向，按「不丢、不翻倍」查：点击一律做成客户端发来的包（{@code processClickWindow}），
 * 预测的物品故意填错，走 1.12.2「对不上」那条路；下线、被踢、死亡、关服都走服务端真的入口，结论看存回盘里的玩家数据。
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MenuStrictTests {

    private static final String BATCH = "kl_x2_strict";
    // 用到下线、重读玩家文件，单独一组
    private static final String BATCH_LIFE = "kl_x2_life";
    // 发关服事件会波及同一时间所有开着安魂界面的人，单独一组
    private static final String BATCH_STOP = "kl_x2_stop";
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final int WEAPON_SLOT = 8;
    private static final Item DIRT = Item.getItemFromBlock(Blocks.DIRT);
    private static final Item STONE = Item.getItemFromBlock(Blocks.STONE);
    private static final ItemStack WRONG_GUESS = new ItemStack(Items.APPLE);

    private MenuStrictTests() {
    }

    // ==================== 客户端发来的包 ====================

    // 客户端那几个构造器在专用服上被剥掉了，按线上格式写进缓冲区再读出来
    private static <T extends Packet<?>> T decode(T packet, PacketBuffer buf) {
        try {
            packet.readPacketData(buf);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return packet;
    }

    private static short action;

    /** 一次点击，返回这次的事务号；预测物品填错，服务端判「对不上」 */
    static short click(EntityPlayerMP p, int slot, int button, ClickType type) {
        short id = ++action;
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeByte(p.openContainer.windowId);
        b.writeShort(slot);
        b.writeByte(button);
        b.writeShort(id);
        b.writeEnumValue(type);
        b.writeItemStack(WRONG_GUESS);
        p.connection.processClickWindow(decode(new CPacketClickWindow(), b));
        return id;
    }

    static void confirm(EntityPlayerMP p, short id) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeByte(p.openContainer.windowId);
        b.writeShort(id);
        b.writeByte(1);
        p.connection.processConfirmTransaction(decode(new CPacketConfirmTransaction(), b));
    }

    static void closeFromClient(EntityPlayerMP p) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeByte(p.openContainer.windowId);
        p.connection.processCloseWindow(decode(new CPacketCloseWindow(), b));
    }

    static void respawnFromClient(EntityPlayerMP p) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeEnumValue(CPacketClientStatus.State.PERFORM_RESPAWN);
        p.connection.processClientStatus(decode(new CPacketClientStatus(), b));
    }

    /** 照 FMLNetworkHandler.openGui 在服务端做的那几步开界面（内存连接收不了 FML 的开界面包） */
    static <T extends Container> T open(EntityPlayerMP p, T menu) {
        if (p.openContainer != p.inventoryContainer) {
            p.closeScreen();
        }
        p.getNextWindowId();
        menu.windowId = p.currentWindowId;
        p.openContainer = menu;
        menu.addListener(p);
        return menu;
    }

    // ==================== 五个界面 ====================

    /** 每个界面摆什么、光标上拿什么；expect 是关掉后应当回到玩家手里的东西（按物品数件数） */
    enum Kind {
        GATE, RECAST, EVOLVE, WEAPON, WARFRAME;

        Container stuff(EntityPlayerMP p, Map<Item, Integer> expect) {
            BlockPos at = new BlockPos(p);
            switch (this) {
                case GATE: {
                    RequiemGateMenu m = open(p, new RequiemGateMenu(0, p.inventory, p.world, at));
                    // 卡格里的直接写进玩家数据，不退
                    m.getSlot(0).putStack(card(0));
                    p.inventory.setItemStack(card(4));
                    expect.merge(card(4).getItem(), 1, Integer::sum);
                    return m;
                }
                case RECAST: {
                    RequiemRecastMenu m = open(p, new RequiemRecastMenu(0, p.inventory, p.world, at));
                    m.getSlot(0).putStack(card(0));
                    m.getSlot(1).putStack(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point"));
                    p.inventory.setItemStack(card(1));
                    expect.merge(card(0).getItem(), 1, Integer::sum);
                    expect.merge(KuvaLichItems.ITEM_COMMON_MODULE.get(), 1, Integer::sum);
                    expect.merge(card(1).getItem(), 1, Integer::sum);
                    return m;
                }
                case EVOLVE: {
                    RequiemEvolveMenu m = open(p, new RequiemEvolveMenu(0, p.inventory, p.world, at));
                    m.getSlot(0).putStack(new ItemStack(Items.DIAMOND_SWORD));
                    m.getSlot(1).putStack(new ItemStack(KuvaLichItems.KUVA.get(), 12));
                    p.inventory.setItemStack(new ItemStack(KuvaLichItems.ENDO.get(), 5));
                    expect.merge(Items.DIAMOND_SWORD, 1, Integer::sum);
                    expect.merge(KuvaLichItems.KUVA.get(), 12, Integer::sum);
                    expect.merge(KuvaLichItems.ENDO.get(), 5, Integer::sum);
                    return m;
                }
                case WEAPON: {
                    RequiemWeaponTableMenu m = open(p, new RequiemWeaponTableMenu(0, p.inventory, p.world, at));
                    m.getSlot(WEAPON_SLOT).putStack(baseWeapon());
                    m.getSlot(0).putStack(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point"));
                    p.inventory.setItemStack(new ItemStack(DIRT, 7));
                    expect.merge(Items.IRON_SWORD, 1, Integer::sum);
                    expect.merge(DIRT, 7, Integer::sum);
                    return m;
                }
                default: {
                    RequiemWarframeTableMenu m = open(p, new RequiemWarframeTableMenu(0, p.inventory, p.world, at));
                    p.inventory.setItemStack(new ItemStack(DIRT, 5));
                    expect.merge(DIRT, 5, Integer::sum);
                    return m;
                }
            }
        }
    }

    // ==================== 第 1、4 项：下线、被踢、关服，背包满 / 有空 ====================

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void logoutFullInventoryGoesToInbox(GameTestHelper h) {
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            fill(p);
            Map<Item, Integer> expect = new HashMap<>();
            k.stuff(p, expect);
            p.getServer().getPlayerList().playerLoggedOut(p);
            h.assertTrue(p.openContainer == p.inventoryContainer, k + "：下线后界面应当已经关了");
            assertSame(h, k + " 下线（内存里）", expect, owned(p));
            assertSame(h, k + " 下线（重读玩家文件）", expect, owned(reload(p)));
            h.assertTrue(onGround(p) == 0, k + "：地上不该有东西，实际 " + onGround(p));
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void logoutWithRoomGoesToInventory(GameTestHelper h) {
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            p.inventory.clear();
            Map<Item, Integer> expect = new HashMap<>();
            k.stuff(p, expect);
            p.getServer().getPlayerList().playerLoggedOut(p);
            EntityPlayerMP back = reload(p);
            assertSame(h, k + " 下线（重读）", expect, owned(back));
            h.assertTrue(PlayerLedger.getInbox(back).isEmpty(), k + "：背包放得下就不该进待领取");
            h.assertTrue(onGround(p) == 0, k + "：地上不该有东西");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void kickedReturnsEveryMenu(GameTestHelper h) {
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            fill(p);
            Map<Item, Integer> expect = new HashMap<>();
            k.stuff(p, expect);
            // 和 /kick 同一个入口；内存连接是同步关的，当场就走到下线
            p.connection.disconnect(new TextComponentString("x2"));
            h.assertTrue(!p.getServer().getPlayerList().getPlayers().contains(p), k + "：踢出后应当已经下线");
            assertSame(h, k + " 被踢（重读）", expect, owned(reload(p)));
            h.assertTrue(onGround(p) == 0, k + "：地上不该有东西");
        }
        h.succeed();
    }

    /**
     * 关服照 MinecraftServer.stopServer 的顺序：先发关服事件，再存全部玩家，再逐个断线。真连接上断线要等下一次网络 tick 才处理，
     * 关服时等不到（真客户端那次验收量过），所以存全部玩家那一刻的存档就是最后留下的。内存连接断线是当场处理的，再查一遍不多出来
     */
    @GameTest(template = "empty", batch = BATCH_STOP, timeoutTicks = 60)
    public static void shutdownOrderReturnsEveryMenu(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        for (Kind k : Kind.values()) {
            for (boolean full : new boolean[]{false, true}) {
                EntityPlayerMP p = KuvaTestKit.player(h);
                if (full) {
                    fill(p);
                } else {
                    p.inventory.clear();
                }
                String what = k + (full ? "（背包满）" : "");
                Map<Item, Integer> expect = new HashMap<>();
                k.stuff(p, expect);
                KuvaBus.post(new ServerStoppingEvent(server));
                server.getPlayerList().saveAllPlayerData();
                assertSame(h, what + " 关服存档那一刻（重读）", expect, owned(reload(p)));
                p.connection.disconnect(new TextComponentTranslation("multiplayer.disconnect.server_shutdown"));
                assertSame(h, what + " 关服断线后（重读）", expect, owned(reload(p)));
                h.assertTrue(onGround(p) == 0, what + "：地上不该有东西");
            }
        }
        h.succeed();
    }

    // ==================== 第 1 项：死亡（真的发重生包） ====================

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void deathThenRespawnKeepsEverything(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            p.inventory.clear();
            p.inventory.setInventorySlotContents(3, new ItemStack(Items.GOLD_INGOT, 9));
            Map<Item, Integer> expect = new HashMap<>();
            expect.put(Items.GOLD_INGOT, 9);
            k.stuff(p, expect);
            clearGround(p);
            p.attackEntityFrom(net.minecraft.util.DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
            h.assertTrue(p.getHealth() <= 0.0F, k + "：应当死了");
            // 1.12.2 重生时会把旧玩家实体挪走，死亡处按死的那一刻记
            AxisAlignedBB deathBox = around(p);
            respawnFromClient(p);
            EntityPlayerMP now = server.getPlayerList().getPlayerByUUID(p.getUniqueID());
            h.assertTrue(now != null && now != p, k + "：重生后应当是新的玩家实体");
            Map<Item, Integer> got = owned(now);
            for (EntityItem e : p.getServerWorld().getEntitiesWithinAABB(EntityItem.class, deathBox)) {
                if (!e.isDead) {
                    add(got, e.getItem());
                }
                e.setDead();
            }
            assertSame(h, k + " 死亡重生（背包 + 死亡处地上）", expect, got);
        }
        h.succeed();
    }

    // ==================== 第 4 项：待领取没有上限（照 2.9.0） ====================

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void largeInboxSurvivesLogout(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        fill(p);
        List<ItemStack> many = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            many.add(new ItemStack(Items.GOLD_NUGGET, 1 + i % 64));
        }
        PlayerLedger.addToInbox(p, many);
        int want = 0;
        for (ItemStack s : many) {
            want += s.getCount();
        }
        Map<Item, Integer> expect = new HashMap<>();
        expect.put(Items.GOLD_NUGGET, want);
        Kind.WEAPON.stuff(p, expect);
        p.getServer().getPlayerList().playerLoggedOut(p);
        assertSame(h, "待领取 300 条后再下线（重读）", expect, owned(reload(p)));
        h.succeed();
    }

    // ==================== 第 5 项：改过的客户端连发 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void recastTakeInputThenPreview(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        clearGround(p);
        RequiemRecastMenu m = open(p, new RequiemRecastMenu(0, p.inventory, p.world, new BlockPos(p)));
        m.getSlot(0).putStack(module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach"));
        m.detectAndSendChanges();
        h.assertTrue(m.getSlot(3).getStack().getItem() == KuvaLichItems.ENDO.get(), "前提：放一张模组应当出分解预览");
        // 同一 tick：Shift 拿走输入 → 确认事务 → 拿产物
        short a = click(p, 0, 0, ClickType.QUICK_MOVE);
        confirm(p, a);
        click(p, 3, 0, ClickType.PICKUP);
        closeFromClient(p);
        int cards = count(p, KuvaLichItems.ITEM_UNCOMMON_MODULE.get());
        int endo = count(p, KuvaLichItems.ENDO.get());
        h.assertTrue(cards + (endo > 0 ? 1 : 0) == 1, "模组卡和分解出的内融核心只能有一样，实际卡 " + cards + "、内融核心 " + endo);
        h.assertTrue(onGround(p) == 0, "地上不该有东西");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void evolveTakeInputThenResult(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        clearGround(p);
        RequiemEvolveMenu m = open(p, new RequiemEvolveMenu(0, p.inventory, p.world, new BlockPos(p)));
        m.getSlot(0).putStack(KuvaWeaponUtil.getItem(Items.DIAMOND_SWORD, "fire", 20));
        m.getSlot(1).putStack(KuvaWeaponUtil.getItem(Items.DIAMOND_SWORD, "ice", 30));
        m.detectAndSendChanges();
        h.assertTrue(m.getSlot(2).getHasStack(), "前提：两把赤毒武器应当出融合预览");
        short a = click(p, 1, 0, ClickType.QUICK_MOVE);
        confirm(p, a);
        click(p, 2, 0, ClickType.QUICK_MOVE);
        closeFromClient(p);
        int swords = count(p, Items.DIAMOND_SWORD);
        h.assertTrue(swords == 2, "拿走材料后预览应当作废，两把原样回来，实际 " + swords + " 把");
        h.assertTrue(onGround(p) == 0, "地上不该有东西");
        h.succeed();
    }

    /** 武器格装满 8 张，左键、右键、Q、Ctrl+Q、数字键各把武器拿走一次 */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void weaponSlotEveryWayOut(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        String[] ways = {"左键", "右键", "Q", "Ctrl+Q", "数字键"};
        for (int w = 0; w < ways.length; w++) {
            p.inventory.clear();
            p.inventory.setItemStack(ItemStack.EMPTY);
            clearGround(p);
            RequiemWeaponTableMenu m = open(p, new RequiemWeaponTableMenu(0, p.inventory, p.world, new BlockPos(p)));
            m.getSlot(WEAPON_SLOT).putStack(baseWeapon());
            for (int i = 0; i < 8; i++) {
                m.getSlot(i).putStack(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "x2_" + i));
            }
            h.assertTrue(cards(p, m) == 8, ways[w] + "：前提应当是 8 张，实际 " + cards(p, m));
            switch (w) {
                case 0 -> click(p, WEAPON_SLOT, 0, ClickType.PICKUP);
                case 1 -> click(p, WEAPON_SLOT, 1, ClickType.PICKUP);
                case 2 -> click(p, WEAPON_SLOT, 0, ClickType.THROW);
                case 3 -> click(p, WEAPON_SLOT, 1, ClickType.THROW);
                default -> click(p, WEAPON_SLOT, 0, ClickType.SWAP);
            }
            h.assertTrue(!m.getSlot(WEAPON_SLOT).getHasStack(), ways[w] + "：武器应当被拿走了");
            h.assertTrue(cards(p, m) == 8, ways[w] + "：拿走后总数应当还是 8，实际 " + cards(p, m));
            for (int i = 0; i < 8; i++) {
                h.assertTrue(!m.getSlot(i).getHasStack(), ways[w] + "：武器拿走后模组格 " + i + " 应当空着");
            }
            closeFromClient(p);
            h.assertTrue(cards(p, null) == 8, ways[w] + "：关界面后总数应当还是 8，实际 " + cards(p, null));
        }
        clearGround(p);
        h.succeed();
    }

    // ==================== 第 2 项：读不出的卡，走点击包 ====================

    @GameTest(template = "empty", batch = BATCH_LIFE, timeoutTicks = 60)
    public static void unreadableCardSurvivesClicksAndRelog(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        ItemStack weapon = baseWeapon();
        NBTTagList list = new NBTTagList();
        list.appendTag(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point").writeToNBT(new NBTTagCompound()));
        list.appendTag(ghost());
        while (list.tagCount() < 8) {
            list.appendTag(ItemStack.EMPTY.writeToNBT(new NBTTagCompound()));
        }
        weapon.getTagCompound().getCompoundTag(WEAPON_MODULES).setTag("modules", list);
        p.inventory.setInventorySlotContents(0, weapon);
        p.inventory.setInventorySlotContents(1, module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach"));

        RequiemWeaponTableMenu m = open(p, new RequiemWeaponTableMenu(0, p.inventory, p.world, new BlockPos(p)));
        int inv0 = 9; // 快捷栏 0 在菜单里的格号
        click(p, inv0, 0, ClickType.QUICK_MOVE);
        h.assertTrue(m.getSlot(WEAPON_SLOT).getHasStack() && m.isSlotUnreadable(1), "武器 Shift 进去后第 2 格锁着");
        h.assertTrue(!m.getSlot(1).getHasStack(), "锁着的格子显示为空");
        // 被判对不上之后要先确认事务，后面的点击才处理
        confirm(p, action);
        short a = click(p, 0, 0, ClickType.QUICK_MOVE);
        confirm(p, a);
        a = click(p, inv0 + 1, 0, ClickType.QUICK_MOVE);
        confirm(p, a);
        closeFromClient(p);
        p.getServer().getPlayerList().playerLoggedOut(p);
        EntityPlayerMP back = reload(p);
        ItemStack w = ItemStack.EMPTY;
        for (int i = 0; i < back.inventory.getSizeInventory(); i++) {
            if (back.inventory.getStackInSlot(i).getItem() == Items.IRON_SWORD) {
                w = back.inventory.getStackInSlot(i);
            }
        }
        h.assertTrue(!w.isEmpty(), "武器应当在背包里");
        NBTTagList mods = w.getTagCompound().getCompoundTag(WEAPON_MODULES).getTagList("modules", 10);
        int ghosts = 0;
        for (int i = 0; i < mods.tagCount(); i++) {
            if (mods.getCompoundTagAt(i).equals(ghost())) {
                ghosts++;
            }
        }
        h.assertTrue(ghosts == 1 && mods.getCompoundTagAt(1).equals(ghost()), "读不出的卡应当原样在第 2 格、只有一份：" + mods);
        h.assertTrue(w.getTagCompound().getCompoundTag(WEAPON_MODULES).getDouble("damage") == 1.0D, "基础词条还在");
        int loose = count(back, KuvaLichItems.ITEM_COMMON_MODULE.get()) + count(back, KuvaLichItems.ITEM_UNCOMMON_MODULE.get());
        int onWeapon = 0;
        for (var s : KuvaItemData.readStacks(w, WEAPON_MODULES, "modules")) {
            if (!s.stack().isEmpty()) {
                onWeapon++;
            }
        }
        h.assertTrue(loose + onWeapon == 2, "两张读得出的卡在背包和武器上一共 2 张，实际背包 " + loose + "、武器 " + onWeapon);
        h.succeed();
    }

    // ==================== 第 3 项：窗口属性只有 16 位 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void windowPropertyBounds(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = KuvaTestKit.require(KuvaPlayerData.get().card(p), () -> new IllegalStateException("没有安魂卡能力"));
        int[] riddles = {-1, 0, 8};
        int[] levels = {0, 3};
        int[] progress = {0, 59, 119, 32767, 32768, 65535, 65536, -1, Integer.MAX_VALUE};
        RequiemGateMenu m = open(p, new RequiemGateMenu(0, p.inventory, p.world, new BlockPos(p)));
        Wire wire = new Wire();
        m.addListener(wire);
        RequiemGateMenu client = new RequiemGateMenu(0, p.inventory, p.world, new BlockPos(p));
        int cases = Math.max(riddles.length, Math.max(levels.length, progress.length));
        for (int i = 0; i < cases; i++) {
            int r = riddles[i % riddles.length], l = levels[i % levels.length], s = progress[i % progress.length];
            card.setOneRiddle(r);
            card.setThreeRiddle(r);
            card.setUnlockedCardStatus(l);
            card.setDecryptionProgress(s);
            // 扉在 super 之后才从玩家数据取值，第二次才发出去
            m.detectAndSendChanges();
            m.detectAndSendChanges();
            for (int[] pv : wire.take()) {
                client.setData(pv[0], pv[1]);
            }
            h.assertTrue(client.getOneRiddle() == r && client.getThreeRiddle() == r, "谜语 " + r + " 到客户端是 " + client.getOneRiddle());
            h.assertTrue(client.getLevel() == l, "解密等级 " + l + " 到客户端是 " + client.getLevel());
            // 1.20.1 的 ClientboundContainerSetDataPacket 同样按 short 写读，截法相同
            h.assertTrue(client.getSchedule() == (short) s, "解密进度 " + s + " 到客户端应当是 " + (short) s + "，实际 " + client.getSchedule());
            h.assertTrue(card.getDecryptionProgress() == s && m.getSchedule() == s, "服务端的值不受截断影响");
        }
        p.closeScreen();

        RequiemEvolveMenu ev = new RequiemEvolveMenu(0, p.inventory, p.world, new BlockPos(p));
        open(p, ev);
        Wire w2 = new Wire();
        ev.addListener(w2);
        List<int[]> sent = w2.take();
        h.assertTrue(sent.size() == 1 && sent.get(0)[1] == 0, "安魂之融只有预览标记一个属性，刚开时为 0");
        p.closeScreen();
        h.succeed();
    }

    /** 记下发出去的窗口属性，按 SPacketWindowProperty 的线上格式过一遍 */
    private static final class Wire implements IContainerListener {
        private final List<int[]> out = new ArrayList<>();

        @Override
        public void sendAllContents(Container c, NonNullList<ItemStack> items) {
        }

        @Override
        public void sendSlotContents(Container c, int slot, ItemStack stack) {
        }

        @Override
        public void sendWindowProperty(Container c, int id, int value) {
            PacketBuffer b = new PacketBuffer(Unpooled.buffer());
            try {
                new SPacketWindowProperty(c.windowId, id, value).writePacketData(b);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            b.readUnsignedByte();
            out.add(new int[]{b.readShort(), b.readShort()});
        }

        @Override
        public void sendAllWindowProperties(Container c, IInventory inv) {
        }

        List<int[]> take() {
            List<int[]> r = new ArrayList<>(out);
            out.clear();
            return r;
        }
    }

    // ==================== 第 6 项：关界面、处决锁定 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void closeWithCarriedEveryMenu(GameTestHelper h) {
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            p.inventory.clear();
            clearGround(p);
            Map<Item, Integer> expect = new HashMap<>();
            k.stuff(p, expect);
            closeFromClient(p);
            h.assertTrue(p.openContainer == p.inventoryContainer && p.inventory.getItemStack().isEmpty(), k + "：界面关了、光标空了");
            assertSame(h, k + " 关界面", expect, owned(p));
            h.assertTrue(onGround(p) == 0, k + "：地上不该有东西，实际 " + onGround(p));
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void mercyLockClosesOpenMenu(GameTestHelper h) {
        for (Kind k : Kind.values()) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            p.inventory.clear();
            clearGround(p);
            KuvaSlaveEntity thrall = new KuvaSlaveEntity(h.getLevel());
            thrall.setLocationAndAngles(p.posX + 1.0D, p.posY, p.posZ + 1.5D, 0.0F, 0.0F);
            thrall.setNoAI(true);
            h.assertTrue(h.getLevel().spawnEntity(thrall), "奴仆应当加得进世界");
            thrall.forceDowned(p);
            Map<Item, Integer> expect = new HashMap<>();
            k.stuff(p, expect);
            try {
                h.assertTrue(MercyServer.executeNow(p, thrall) == null && MercyServer.isBusy(p), k + "：应当进入处决锁定");
                h.assertTrue(p.openContainer == p.inventoryContainer, k + "：锁定开始时界面应当被关掉");
                assertSame(h, k + " 锁定关界面", expect, owned(p));
                h.assertTrue(onGround(p) == 0, k + "：地上不该有东西，实际 " + onGround(p));
            } finally {
                MercyServer.onExecutorGone(p, MercyServer.Gone.LOGOUT);
                thrall.setDead();
            }
        }
        h.succeed();
    }

    // ==================== 工具 ====================

    private static ItemStack card(int id) {
        return new ItemStack(KuvaLichItems.getRequiemCard(id));
    }

    private static ItemStack module(Item item, String type) {
        ItemStack s = new ItemStack(item);
        AbstractModule.setType(s, type);
        AbstractModule.addAttributes(s, "meleeDamage", 1.2D);
        return s;
    }

    private static ItemStack baseWeapon() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.setTag(WEAPON_MODULES, base));
        return s;
    }

    private static NBTTagCompound ghost() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", "klmissingmod:relic");
        tag.setByte("Count", (byte) 1);
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("Power", 9);
        tag.setTag("tag", data);
        return tag;
    }

    private static void fill(EntityPlayerMP p) {
        p.inventory.clear();
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(STONE, 64));
        }
        p.inventory.setInventorySlotContents(40, new ItemStack(STONE, 64));
    }

    /** 下线后从盘里重读一份同一个人的玩家数据 */
    private static EntityPlayerMP reload(EntityPlayerMP p) {
        WorldServer w = p.getServerWorld();
        EntityPlayerMP again = new EntityPlayerMP(p.getServer(), w, p.getGameProfile(), new PlayerInteractionManager(w));
        p.getServer().getPlayerList().readPlayerDataFromFile(again);
        return again;
    }

    /** 背包 + 光标 + 待领取，按物品数件数（石头是填背包用的，冒险指南是进服发的，都不算） */
    private static Map<Item, Integer> owned(EntityPlayerMP p) {
        Map<Item, Integer> m = new HashMap<>();
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            add(m, p.inventory.getStackInSlot(i));
        }
        add(m, p.inventory.getItemStack());
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            add(m, s);
        }
        return m;
    }

    private static void add(Map<Item, Integer> m, ItemStack s) {
        if (!s.isEmpty() && s.getItem() != STONE && s.getItem() != KuvaLichItems.KUVALICH_GUIDE.get()) {
            m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
    }

    private static void assertSame(GameTestHelper h, String what, Map<Item, Integer> want, Map<Item, Integer> got) {
        h.assertTrue(new HashMap<>(want).equals(got), what + "：件数应当是 " + want + "，实际 " + got);
    }

    private static int count(EntityPlayerMP p, Item item) {
        Map<Item, Integer> m = owned(p);
        return m.getOrDefault(item, 0) + groundItems(p).getOrDefault(item, 0);
    }

    private static AxisAlignedBB around(EntityPlayerMP p) {
        return p.getEntityBoundingBox().grow(8.0D);
    }

    private static List<EntityItem> ground(EntityPlayerMP p) {
        List<EntityItem> out = new ArrayList<>();
        for (EntityItem e : p.getServerWorld().getEntitiesWithinAABB(EntityItem.class, around(p))) {
            if (!e.isDead && e.getItem().getItem() != STONE) {
                out.add(e);
            }
        }
        return out;
    }

    private static Map<Item, Integer> groundItems(EntityPlayerMP p) {
        Map<Item, Integer> m = new HashMap<>();
        for (EntityItem e : ground(p)) {
            add(m, e.getItem());
        }
        return m;
    }

    private static int onGround(EntityPlayerMP p) {
        int n = 0;
        for (EntityItem e : ground(p)) {
            n += e.getItem().getCount();
        }
        return n;
    }

    private static void clearGround(EntityPlayerMP p) {
        for (EntityItem e : p.getServerWorld().getEntitiesWithinAABB(EntityItem.class, around(p))) {
            e.setDead();
        }
    }

    /**
     * 武器卡总数：武器在台上时数模组格，不在台上时数武器 NBT 里的；再加散落在背包、光标、地上的卡
     */
    private static int cards(EntityPlayerMP p, RequiemWeaponTableMenu open) {
        int n = 0;
        boolean onTable = open != null && open.getSlot(WEAPON_SLOT).getHasStack();
        if (onTable) {
            for (int i = 0; i < 8; i++) {
                n += open.getSlot(i).getHasStack() ? 1 : 0;
            }
        }
        List<ItemStack> loose = new ArrayList<>();
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            loose.add(p.inventory.getStackInSlot(i));
        }
        loose.add(p.inventory.getItemStack());
        for (EntityItem e : ground(p)) {
            loose.add(e.getItem());
        }
        Function<ItemStack, Integer> onWeapon = w -> {
            int c = 0;
            for (var s : KuvaItemData.readStacks(w, WEAPON_MODULES, "modules")) {
                c += s.stack().isEmpty() ? 0 : 1;
            }
            return c;
        };
        for (ItemStack s : loose) {
            if (s.getItem() == KuvaLichItems.ITEM_COMMON_MODULE.get()) {
                n += s.getCount();
            } else if (s.getItem() == Items.IRON_SWORD) {
                n += onWeapon.apply(s) * s.getCount();
            }
        }
        return n;
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_STOP)
    public static void afterStop(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_LIFE)
    public static void afterLife(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
