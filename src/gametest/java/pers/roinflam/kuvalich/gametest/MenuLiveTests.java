package pers.roinflam.kuvalich.gametest;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ITeleporter;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.init.KuvaLichMenuTypes;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * 真客户端连进来以后在服务端驱动的几条：死亡、换维度、被踢、断线下线、关服。客户端不发任何按键，
 * 开界面、摆东西、点格子都在服务端做，结论写进工作目录的 x2-live-result.txt（关服那条要等进程退出后读玩家文件）。
 *
 * <p>平常跑测试时工作目录里没有 x2-live.txt，这条直接算过。手动跑法：放上 x2-live.txt，只跑 kl_x2_live，
 * 日志出现「[X2LIVE] 等客户端」后起开发客户端连本服；每出现一次「换客户端」就关掉旧的、再起一个；
 * 出现「关掉客户端进程」时把客户端进程结束掉。关服那条之后测试服不会自己退出，要手动结束进程。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MenuLiveTests {

    private static final String BATCH = "kl_x2_live";
    private static final File FLAG = new File("x2-live.txt");
    private static final File RESULT = new File("x2-live-result.txt");
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final Item DIRT = Item.getItemFromBlock(Blocks.DIRT);
    private static final Item STONE = Item.getItemFromBlock(Blocks.STONE);
    // 客户端进世界后先等一会儿，界面包、区块都到了再动手
    private static final int SETTLE = 200;

    private MenuLiveTests() {
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 20 * 60 * 30)
    public static void liveSession(GameTestHelper h) {
        if (!FLAG.exists()) {
            h.succeed();
            return;
        }
        RESULT.delete();
        String mode = "";
        try {
            mode = new String(Files.readAllBytes(FLAG.toPath()), StandardCharsets.UTF_8).trim();
        } catch (IOException ignored) {
        }
        // 写 stop 只跑关服那一条
        new Live(h).waitForClient("stop".equals(mode) ? 3 : 1);
    }

    private static final class Live {
        final GameTestHelper h;
        final MinecraftServer server;
        final List<String> failures = new ArrayList<>();

        Live(GameTestHelper h) {
            this.h = h;
            this.server = h.getLevel().getMinecraftServer();
        }

        void log(String line) {
            System.out.println("[X2LIVE] " + line);
            try {
                Files.write(RESULT.toPath(), Collections.singletonList(line), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) {
            }
        }

        void check(String what, Map<Item, Integer> want, Map<Item, Integer> got) {
            boolean ok = new HashMap<>(want).equals(got);
            log((ok ? "PASS " : "FAIL ") + what + "：应当 " + names(want) + "，实际 " + names(got));
            if (!ok) {
                failures.add(what);
            }
        }

        void when(BooleanSupplier cond, int limit, Runnable then, String what) {
            if (cond.getAsBoolean()) {
                then.run();
            } else if (limit <= 0) {
                log("FAIL 等不到：" + what);
                failures.add(what);
                finish();
            } else {
                h.runAfterDelay(1, () -> when(cond, limit - 1, then, what));
            }
        }

        EntityPlayerMP real() {
            for (EntityPlayerMP p : server.getPlayerList().getPlayers()) {
                if (!p.getName().startsWith("kl_")) {
                    return p;
                }
            }
            return null;
        }

        void waitForClient(int session) {
            log("等客户端（第 " + session + " 次连接）");
            when(() -> real() != null, 20 * 60 * 8, () -> {
                EntityPlayerMP p = real();
                log("客户端进来了：" + p.getName());
                h.runAfterDelay(SETTLE, () -> {
                    switch (session) {
                        case 1 -> death(real());
                        case 2 -> logout(real());
                        default -> shutdown(real());
                    }
                });
            }, "第 " + session + " 次连接");
        }

        Container openReal(EntityPlayerMP p, MenuType<?> type) {
            Services.menus().open(p, type, new BlockPos(p));
            return p.openContainer;
        }

        void syncCursor(EntityPlayerMP p) {
            p.openContainer.detectAndSendChanges();
            p.updateHeldItem();
        }

        // ---------- 第 1 次连接：死亡 → 换维度 → 被踢 ----------

        void death(EntityPlayerMP p) {
            p.setGameType(GameType.SURVIVAL);
            p.inventory.clear();
            p.inventory.setInventorySlotContents(3, new ItemStack(Items.GOLD_INGOT, 9));
            Container m = openReal(p, KuvaLichMenuTypes.REQUIEM_WEAPON_TABLE.get());
            m.getSlot(8).putStack(baseWeapon());
            m.getSlot(0).putStack(module("pressure_point"));
            p.inventory.setItemStack(new ItemStack(DIRT, 7));
            syncCursor(p);
            Map<Item, Integer> want = map(Items.GOLD_INGOT, 9, Items.IRON_SWORD, 1, DIRT, 7);
            Vec3d at = p.getPositionVector();
            clearGround(p.getServerWorld(), at);
            h.runAfterDelay(20, () -> {
                p.attackEntityFrom(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
                log("死亡：血量 " + p.getHealth() + "，死后界面 " + p.openContainer.getClass().getSimpleName());
                h.runAfterDelay(40, () -> {
                    log("死亡 40 tick 后界面 " + p.openContainer.getClass().getSimpleName() + "（客户端没按重生）");
                    MenuStrictTests.respawnFromClient(p);
                    h.runAfterDelay(40, () -> {
                        EntityPlayerMP now = server.getPlayerList().getPlayerByUUID(p.getUniqueID());
                        Map<Item, Integer> got = owned(now);
                        merge(got, ground(p.getServerWorld(), at));
                        check("死亡（武器军械库，重生后背包 + 死亡处地上）", want, got);
                        log("武器上的卡 " + moduleCount(find(now, p.getServerWorld(), at)));
                        clearGround(p.getServerWorld(), at);
                        travel(now);
                    });
                });
            });
        }

        void travel(EntityPlayerMP p) {
            p.inventory.clear();
            Container m = openReal(p, KuvaLichMenuTypes.REQUIEM_EVOLVE.get());
            m.getSlot(0).putStack(new ItemStack(Items.DIAMOND_SWORD));
            m.getSlot(1).putStack(new ItemStack(KuvaLichItems.KUVA.get(), 12));
            p.inventory.setItemStack(new ItemStack(KuvaLichItems.ENDO.get(), 5));
            syncCursor(p);
            Map<Item, Integer> want = map(Items.DIAMOND_SWORD, 1, KuvaLichItems.KUVA.get(), 12, KuvaLichItems.ENDO.get(), 5);
            Vec3d from = p.getPositionVector();
            clearGround(p.getServerWorld(), from);
            h.runAfterDelay(20, () -> {
                WorldServer nether = server.getWorld(-1);
                nether.getChunkFromChunkCoords(0, 0);
                ITeleporter tp = (world, entity, yaw) -> entity.setLocationAndAngles(0.5D, 100.0D, 0.5D, 0.0F, 0.0F);
                EntityPlayerMP moved = (EntityPlayerMP) p.changeDimension(-1, tp);
                h.runAfterDelay(60, () -> {
                    EntityPlayerMP now = server.getPlayerList().getPlayerByUUID(p.getUniqueID());
                    log("换维度后在维度 " + now.dimension + "，界面 " + now.openContainer.getClass().getSimpleName());
                    Map<Item, Integer> got = owned(now);
                    merge(got, ground(h.getLevel(), from));
                    merge(got, ground(nether, new Vec3d(0.5D, 100.0D, 0.5D)));
                    check("换维度（安魂之融，背包 + 两边地上）", want, got);
                    ITeleporter back = (world, entity, yaw) -> entity.setLocationAndAngles(from.x, from.y, from.z, 0.0F, 0.0F);
                    now.changeDimension(0, back);
                    h.runAfterDelay(60, () -> kick(server.getPlayerList().getPlayerByUUID(p.getUniqueID())));
                });
            });
        }

        void kick(EntityPlayerMP p) {
            fill(p);
            Container m = openReal(p, KuvaLichMenuTypes.REQUIEM_RECAST.get());
            m.getSlot(0).putStack(card(0));
            m.getSlot(1).putStack(module("pressure_point"));
            p.inventory.setItemStack(card(1));
            syncCursor(p);
            Map<Item, Integer> want = map(card(0).getItem(), 1, KuvaLichItems.ITEM_COMMON_MODULE.get(), 1, card(1).getItem(), 1);
            Vec3d at = p.getPositionVector();
            clearGround(p.getServerWorld(), at);
            h.runAfterDelay(20, () -> {
                p.connection.disconnect(new TextComponentString("x2 kick"));
                log("踢出当下仍在玩家列表：" + server.getPlayerList().getPlayers().contains(p));
                when(() -> !server.getPlayerList().getPlayers().contains(p), 400, () -> {
                    Map<Item, Integer> got = owned(reload(p));
                    merge(got, ground(p.getServerWorld(), at));
                    check("被踢（安魂之铸，背包满，重读玩家文件 + 地上）", want, got);
                    log("换客户端");
                    waitForClient(2);
                }, "踢出后下线");
            });
        }

        // ---------- 第 2 次连接：客户端进程被关掉 ----------

        void logout(EntityPlayerMP p) {
            p.setGameType(GameType.SURVIVAL);
            fill(p);
            Container m = openReal(p, KuvaLichMenuTypes.REQUIEM_WEAPON_TABLE.get());
            m.getSlot(8).putStack(baseWeapon());
            m.getSlot(0).putStack(module("pressure_point"));
            p.inventory.setItemStack(new ItemStack(DIRT, 7));
            syncCursor(p);
            Map<Item, Integer> want = map(Items.IRON_SWORD, 1, DIRT, 7);
            Vec3d at = p.getPositionVector();
            clearGround(p.getServerWorld(), at);
            log("关掉客户端进程");
            when(() -> !server.getPlayerList().getPlayers().contains(p), 20 * 120, () -> {
                EntityPlayerMP back = reload(p);
                Map<Item, Integer> got = owned(back);
                merge(got, ground(p.getServerWorld(), at));
                check("断线下线（武器军械库，背包满，重读玩家文件 + 地上）", want, got);
                log("武器上的卡 " + moduleCount(find(back, p.getServerWorld(), at)));
                log("换客户端");
                waitForClient(3);
            }, "断线后下线");
        }

        // ---------- 第 3 次连接：关服 ----------

        void shutdown(EntityPlayerMP p) {
            p.setGameType(GameType.SURVIVAL);
            p.inventory.clear();
            Container m = openReal(p, KuvaLichMenuTypes.REQUIEM_WEAPON_TABLE.get());
            m.getSlot(8).putStack(baseWeapon());
            m.getSlot(0).putStack(module("pressure_point"));
            p.inventory.setItemStack(new ItemStack(DIRT, 7));
            syncCursor(p);
            log("关服前：武器军械库开着，武器格一把铁剑带 1 张卡，光标 7 泥土；关服后读 playerdata/" + p.getUniqueID() + ".dat");
            log(failures.isEmpty() ? "前面几条全过" : "前面没过的：" + failures);
            h.runAfterDelay(20, server::initiateShutdown);
        }

        void finish() {
            if (failures.isEmpty()) {
                h.succeed();
            } else {
                h.fail("真客户端没过：" + failures);
            }
        }
    }

    // ==================== 工具 ====================

    private static Map<Item, Integer> map(Object... kv) {
        Map<Item, Integer> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.merge((Item) kv[i], (Integer) kv[i + 1], Integer::sum);
        }
        return m;
    }

    private static String names(Map<Item, Integer> m) {
        Map<String, Integer> out = new java.util.TreeMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k.getRegistryName()), v));
        return out.toString();
    }

    private static void merge(Map<Item, Integer> into, Map<Item, Integer> add) {
        add.forEach((k, v) -> into.merge(k, v, Integer::sum));
    }

    private static ItemStack card(int id) {
        return new ItemStack(KuvaLichItems.getRequiemCard(id));
    }

    private static ItemStack module(String type) {
        ItemStack s = new ItemStack(KuvaLichItems.ITEM_COMMON_MODULE.get());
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

    private static int moduleCount(ItemStack weapon) {
        int n = 0;
        if (!weapon.isEmpty()) {
            for (var s : KuvaItemData.readStacks(weapon, WEAPON_MODULES, "modules")) {
                n += s.stack().isEmpty() ? 0 : 1;
            }
        }
        return n;
    }

    private static ItemStack find(EntityPlayerMP p, WorldServer w, Vec3d at) {
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            if (p.inventory.getStackInSlot(i).getItem() == Items.IRON_SWORD) {
                return p.inventory.getStackInSlot(i);
            }
        }
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.getItem() == Items.IRON_SWORD) {
                return s;
            }
        }
        for (EntityItem e : w.getEntitiesWithinAABB(EntityItem.class, box(at))) {
            if (!e.isDead && e.getItem().getItem() == Items.IRON_SWORD) {
                return e.getItem();
            }
        }
        return ItemStack.EMPTY;
    }

    private static void fill(EntityPlayerMP p) {
        p.inventory.clear();
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(STONE, 64));
        }
        p.inventory.setInventorySlotContents(40, new ItemStack(STONE, 64));
    }

    private static EntityPlayerMP reload(EntityPlayerMP p) {
        WorldServer w = p.getServerWorld();
        EntityPlayerMP again = new EntityPlayerMP(p.getServer(), w, p.getGameProfile(), new PlayerInteractionManager(w));
        p.getServer().getPlayerList().readPlayerDataFromFile(again);
        return again;
    }

    private static Map<Item, Integer> owned(EntityPlayerMP p) {
        Map<Item, Integer> m = new HashMap<>();
        if (p == null) {
            return m;
        }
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

    private static AxisAlignedBB box(Vec3d at) {
        return new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(16.0D);
    }

    private static Map<Item, Integer> ground(WorldServer w, Vec3d at) {
        Map<Item, Integer> m = new HashMap<>();
        for (EntityItem e : w.getEntitiesWithinAABB(EntityItem.class, box(at))) {
            if (!e.isDead) {
                add(m, e.getItem());
            }
        }
        return m;
    }

    private static void clearGround(WorldServer w, Vec3d at) {
        for (EntityItem e : w.getEntitiesWithinAABB(EntityItem.class, box(at))) {
            e.setDead();
        }
    }
}
