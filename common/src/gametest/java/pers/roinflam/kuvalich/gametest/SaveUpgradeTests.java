package pers.roinflam.kuvalich.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.KuvaWeaponAttributes;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.data.KuvaPlayerStore;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.network.packet.CodexInstallModulePacket;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 1.20.1 存的玩家档升上来以后的整套走查，给存档升级验收用。服务端目录下有 {@code kuvalich-x2-in/*.dat} 才跑，
 * 不然直接过：每份档照真登录那样放进 {@code playerdata/}、走 {@code placeNewPlayer} 读进来，
 * 待 80 tick 下线，再登录一次、下线，第三次登录后死亡重生、再走一次末地回来。每一步的逻辑值和存下来的档写进
 * {@code kuvalich-x2-out/}，比对在外面做。
 *
 * <p>{@code kuvalich-x2-in/weapon_old.dat}（根上 {@code item}，1.20.1 格式的满卡武器）另走一遍军械库和射速路径；
 * {@code weapon_bad.dat} 是带一张读不出、一张缺附魔的卡的那把，只走军械库。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SaveUpgradeTests {

    private static final String SAVES = "kl_x2_saves";
    private static final String WEAPON = "kl_x2_weapon";
    private static final UUID SAVE_UUID = UUID.fromString("41fda1a6-b5f0-3173-9d6b-276e0c189d97");
    private static final String SAVE_NAME = "klsave";
    private static final int STAY = 80;

    private SaveUpgradeTests() {
    }

    private static Path in(MinecraftServer server) {
        return server.getServerDirectory().resolve("kuvalich-x2-in");
    }

    private static Path out(MinecraftServer server) {
        Path p = server.getServerDirectory().resolve("kuvalich-x2-out");
        try {
            Files.createDirectories(p);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return p;
    }

    private static void write(MinecraftServer server, String file, String text) {
        try {
            Files.writeString(out(server).resolve(file), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    private static ServerPlayer login(MinecraftServer server) {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        GameProfile profile = new GameProfile(SAVE_UUID, SAVE_NAME);
        ServerPlayer p = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(connection, p, CommonListenerCookie.createInitial(profile, false));
        return p;
    }

    /** 不进玩家列表，只照读档那样 load 一遍 */
    private static ServerPlayer detached(MinecraftServer server, CompoundTag tag) {
        ServerPlayer p = new ServerPlayer(server, server.overworld(), new GameProfile(SAVE_UUID, SAVE_NAME),
                ClientInformation.createDefault());
        p.load(tag);
        return p;
    }

    private static Path playerFile(MinecraftServer server) {
        return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(SAVE_UUID + ".dat");
    }

    /** 本模组的数据、背包，加上 legacy / legacy_raw */
    static String export(ServerPlayer p) {
        LogicText t = new LogicText("x").alias(p.getUUID(), "玩家");
        LogicGoldenTests.exportPlayer(t, "玩家", p);
        KuvaPlayerStore store = (KuvaPlayerStore) p;
        t.line("== 玩家 legacy");
        CompoundTag legacy = new CompoundTag();
        legacy.put("legacy", store.kuvalich$legacy().copy());
        t.tree("", legacy);
        t.line("== 玩家 legacy_raw");
        t.kv("legacy_raw", store.kuvalich$legacyRaw() == null ? "-" : store.kuvalich$legacyRaw().toString());
        return t.text();
    }

    static String attributes(ServerPlayer p) {
        StringBuilder sb = new StringBuilder();
        sb.append("maxHealth = ").append(p.getAttributeValue(Attributes.MAX_HEALTH)).append('\n');
        sb.append("armor = ").append(p.getAttributeValue(Attributes.ARMOR)).append('\n');
        ListTag all = p.getAttributes().save();
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            CompoundTag a = all.getCompound(i);
            ListTag mods = a.getList("modifiers", Tag.TAG_COMPOUND);
            for (int k = 0; k < mods.size(); k++) {
                CompoundTag m = mods.getCompound(k);
                rows.add(a.getString("id") + " " + m.getString("id") + " " + m.getDouble("amount") + " " + m.getString("operation"));
            }
            rows.add(a.getString("id") + " base " + a.getDouble("base"));
        }
        rows.sort(String::compareTo);
        rows.forEach(r -> sb.append(r).append('\n'));
        return sb.toString();
    }

    private static void copySaved(MinecraftServer server, String to) {
        try {
            Files.copy(playerFile(server), out(server).resolve(to), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("拷不了玩家档", e);
        }
    }

    private static final class Steps {
        final GameTestHelper h;
        final List<String> errors = new ArrayList<>();
        long at = 1;

        Steps(GameTestHelper h) {
            this.h = h;
        }

        void then(long delay, String what, Runnable r) {
            at += delay;
            h.runAfterDelay(at, () -> {
                try {
                    r.run();
                } catch (Throwable e) {
                    LogUtil.error("存档升级走查 " + what + " 出错", e);
                    errors.add(what + "：" + e);
                }
            });
        }

        void finish() {
            at += 1;
            h.runAfterDelay(at, () -> {
                write(h.getLevel().getServer(), "errors.txt", String.join("\n", errors));
                h.assertTrue(errors.isEmpty(), "存档升级走查出错：" + errors);
                h.succeed();
            });
        }
    }

    @GameTest(template = "empty", batch = SAVES, timeoutTicks = 12000)
    public static void upgradeSaves(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Path dir = in(server);
        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(f -> f.getFileName().toString().endsWith(".dat") && !f.getFileName().toString().startsWith("weapon_"))
                        .sorted().forEach(files::add);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        if (files.isEmpty()) {
            h.succeed();
            return;
        }
        PlayerList list = server.getPlayerList();
        Steps st = new Steps(h);
        ServerPlayer[] cur = new ServerPlayer[1];
        // 测试玩家的连接不在服务器的连接表里，没人替它 tick；在线这段照连接那样每 tick 推一次（本模组的属性加成、收件箱都挂在玩家 tick 上）
        h.onEachTick(() -> {
            if (cur[0] != null && list.getPlayers().contains(cur[0])) {
                cur[0].doTick();
            }
        });
        for (Path f : files) {
            String name = f.getFileName().toString().replaceAll("\\.dat$", "");
            st.then(1, name + " 只读一遍", () -> {
                CompoundTag tag;
                try {
                    tag = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                int version = NbtUtils.getDataVersion(tag, -1);
                ServerPlayer first = detached(server, DataFixTypes.PLAYER.updateToCurrentVersion(DataFixers.getDataFixer(), tag, version));
                write(server, name + ".load.txt", export(first));
                ServerPlayer second = detached(server, first.saveWithoutId(new CompoundTag()));
                write(server, name + ".load2.txt", export(second));
            });
            st.then(1, name + " 放进 playerdata、第一次登录", () -> {
                try {
                    Files.createDirectories(playerFile(server).getParent());
                    Files.deleteIfExists(playerFile(server).resolveSibling(SAVE_UUID + ".dat_old"));
                    Files.copy(f, playerFile(server), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                LogUtil.info("存档升级走查 " + name + " 开始");
                cur[0] = login(server);
                write(server, name + ".l1a.txt", export(cur[0]));
            });
            st.then(STAY, name + " 第一次下线", () -> {
                write(server, name + ".l1b.txt", export(cur[0]));
                write(server, name + ".attr.txt", attributes(cur[0]));
                list.remove(cur[0]);
                cur[0] = null;
                copySaved(server, name + ".after1.dat");
            });
            st.then(2, name + " 第二次登录", () -> {
                cur[0] = login(server);
                write(server, name + ".l2a.txt", export(cur[0]));
            });
            st.then(STAY, name + " 第二次下线", () -> {
                write(server, name + ".l2b.txt", export(cur[0]));
                write(server, name + ".attr2.txt", attributes(cur[0]));
                list.remove(cur[0]);
                cur[0] = null;
                copySaved(server, name + ".after2.dat");
            });
            st.then(2, name + " 第三次登录、死亡重生、末地回来", () -> {
                ServerPlayer p = login(server);
                skipInboxDelay(p);
                p.getInventory().clearContent();
                write(server, name + ".l3a.txt", export(p));
                p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
                ServerPlayer dead = list.respawn(p, false, Entity.RemovalReason.KILLED);
                write(server, name + ".l3death.txt", export(dead));
                ServerPlayer back = list.respawn(dead, true, Entity.RemovalReason.CHANGED_DIMENSION);
                write(server, name + ".l3end.txt", export(back));
                write(server, name + ".attr3.txt", attributes(back));
                list.remove(back);
                copySaved(server, name + ".after3.dat");
                LogUtil.info("存档升级走查 " + name + " 结束");
            });
        }
        st.finish();
    }

    // 收件箱登录后要等一阵才投；死亡重生这一步只比数据有没有跟过去，投不投进背包都算
    private static void skipInboxDelay(ServerPlayer p) {
        pers.roinflam.kuvalich.nemesis.Inbox.skipLoginDelay(p);
    }

    private static ItemStack oldWeapon(MinecraftServer server, String file) {
        Path f = in(server).resolve(file);
        try {
            CompoundTag root = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
            KuvaStackIO.Loaded r = KuvaStackIO.load(root.getCompound("item"), server.registryAccess());
            if (r.unreadable() || r.stack().isEmpty()) {
                throw new IllegalStateException("旧武器读不出：" + root);
            }
            return r.stack();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String moduleAttributes(ItemStack weapon, MinecraftServer server) {
        StringBuilder sb = new StringBuilder();
        for (ItemStack m : WeaponModuleHandler.getModules(weapon, server.registryAccess())) {
            sb.append(AbstractModule.getAttributes(m)).append(';');
        }
        return sb.toString();
    }

    private static ListTag cards(ItemStack weapon) {
        return KuvaItemData.getListCopy(weapon, "kuvalich_weaponModules", "modules", Tag.TAG_COMPOUND);
    }

    private static RequiemWeaponTableMenu openTable(ServerPlayer p) {
        RequiemWeaponTableMenu menu = new RequiemWeaponTableMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = menu;
        return menu;
    }

    private static int invSlot(int inventoryIndex) {
        // 武器军械库里 9 起先是快捷栏，再是背包，和背包下标同序
        return 9 + inventoryIndex;
    }

    /** 武器从背包第 0 格放进武器格；edit 在关界面前对着菜单做事 */
    private static ItemStack throughTable(ServerPlayer p, ItemStack weapon, java.util.function.Consumer<RequiemWeaponTableMenu> edit) {
        p.getInventory().clearContent();
        p.getInventory().setItem(0, weapon.copy());
        RequiemWeaponTableMenu menu = openTable(p);
        menu.clicked(invSlot(0), 0, ClickType.PICKUP, p);
        menu.clicked(8, 0, ClickType.PICKUP, p);
        edit.accept(menu);
        menu.clicked(8, 0, ClickType.PICKUP, p);
        menu.clicked(invSlot(0), 0, ClickType.PICKUP, p);
        p.doCloseContainer();
        ItemStack back = p.getInventory().getItem(0);
        return back.copy();
    }

    @GameTest(template = "empty", batch = WEAPON, timeoutTicks = 400)
    public static void oldWeapon(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        if (!Files.exists(in(server).resolve("weapon_old.dat"))) {
            h.succeed();
            return;
        }
        KuvaTestKit.override(ModConfig.KUVA_LICH.enableModuleLevelSystem, true);
        KuvaTestKit.override(ModConfig.KUVA_LICH.moduleMaxLevel, 10);
        ItemStack old = oldWeapon(server, "weapon_old.dat");
        ItemStack fresh = LogicGoldenTests.fullWeapon();
        StringBuilder sb = new StringBuilder();
        sb.append("旧 = ").append(LogicText.item(old)).append('\n');
        sb.append("新 = ").append(LogicText.item(fresh)).append('\n');
        sb.append("旧 属性 = ").append(KuvaWeaponAttributes.compute(old)).append('\n');
        sb.append("新 属性 = ").append(KuvaWeaponAttributes.compute(fresh)).append('\n');

        ServerPlayer p = KuvaTestKit.player(h);
        // 放进去不动、拿出来
        ItemStack same = throughTable(p, old, m -> {
        });
        sb.append("不动 = ").append(LogicText.item(same)).append('\n');
        // 放进去把第 0 格的卡拿到背包第 5 格，再拿出来
        ItemStack[] taken = new ItemStack[1];
        ItemStack one = throughTable(p, old, m -> {
            m.clicked(0, 0, ClickType.PICKUP, p);
            m.clicked(invSlot(5), 0, ClickType.PICKUP, p);
        });
        taken[0] = p.getInventory().getItem(5).copy();
        sb.append("拿走第 0 格 = ").append(LogicText.item(one)).append('\n');
        sb.append("拿出来的卡 = ").append(LogicText.item(taken[0])).append('\n');
        // 拿走第 0 格以后用图鉴一键装配补一张
        p.setGameMode(GameType.CREATIVE);
        ItemStack codex = throughTable(p, one, m -> CodexInstallModulePacket.handle(
                new CodexInstallModulePacket("pressure_point", true, 0), p));
        p.setGameMode(GameType.SURVIVAL);
        sb.append("一键装配后 = ").append(LogicText.item(codex)).append('\n');
        sb.append("一键装配后 属性 = ").append(KuvaWeaponAttributes.compute(codex)).append('\n');
        sb.append("一键装配后 卡表 = ").append(cards(codex)).append('\n');
        // 存档里那把：第 6 张带没注册的附魔、第 7 张是读不出的 id，开军械库挪走第 0 格以后这两张要原样留在武器上、各一份
        if (Files.exists(in(server).resolve("weapon_bad.dat"))) {
            ItemStack bad = oldWeapon(server, "weapon_bad.dat");
            ListTag before = cards(bad);
            ItemStack after = throughTable(p, bad, m -> {
                m.clicked(0, 0, ClickType.PICKUP, p);
                m.clicked(invSlot(6), 0, ClickType.PICKUP, p);
            });
            ListTag got = cards(after);
            for (int i : new int[]{6, 7}) {
                int copies = 0;
                for (int k = 0; k < got.size(); k++) {
                    copies += got.getCompound(k).equals(before.getCompound(i)) ? 1 : 0;
                }
                sb.append("坏卡武器 第 ").append(i).append(" 格原样 = ").append(got.getCompound(i).equals(before.getCompound(i)))
                        .append(" 份数 = ").append(copies).append('\n');
            }
            sb.append("坏卡武器 前 = ").append(LogicText.item(bad)).append('\n');
            sb.append("坏卡武器 后 = ").append(LogicText.item(after)).append('\n');
            sb.append("坏卡武器 拿出来的卡 = ").append(LogicText.item(p.getInventory().getItem(6))).append('\n');
        }
        write(server, "weapon.txt", sb.toString());

        // 旧格式的武器不进军械库直接拿在手上，跑 200 tick
        p.getInventory().clearContent();
        p.getInventory().setItem(0, old.copy());
        p.getInventory().selected = 0;
        LogUtil.info("存档升级走查 射速路径 开始");
        StringBuilder ticks = new StringBuilder();
        ticks.append("旧 卡属性 = ").append(moduleAttributes(old, server)).append('\n');
        ticks.append("新 卡属性 = ").append(moduleAttributes(fresh, server)).append('\n');
        String first = moduleAttributes(old, server);
        int[] drift = new int[1];
        for (int t = 1; t <= 200; t++) {
            int at = t;
            h.runAfterDelay(at, () -> {
                // 测试玩家的连接不在服务器的连接表里，没人替它 tick，这里照连接那样每 tick 推一次
                p.doTick();
                if (!moduleAttributes(p.getMainHandItem(), server).equals(first)) {
                    drift[0]++;
                }
                if (at % 50 == 0) {
                    ticks.append(at).append(" 攻速=").append(p.getAttributeValue(Attributes.ATTACK_SPEED))
                            .append(" 攻击=").append(p.getAttributeValue(Attributes.ATTACK_DAMAGE))
                            .append(" 手上=").append(LogicText.item(p.getMainHandItem())).append('\n');
                }
            });
        }
        h.runAfterDelay(203, () -> {
            LogUtil.info("存档升级走查 射速路径 结束");
            ItemStack held = p.getMainHandItem();
            ticks.append("手上属性 = ").append(KuvaWeaponAttributes.compute(held)).append('\n');
            ticks.append("200 tick 里卡属性和第一次不同的次数 = ").append(drift[0]).append('\n');
            write(server, "weapon_ticks.txt", ticks.toString());

            // 堆叠：经访问器写过又清掉数据的和没碰过的同种物品能合堆，名字或附魔不同的不合
            StringBuilder st = new StringBuilder();
            ItemStack touched = new ItemStack(KuvaLichItems.KUVA.get(), 3);
            KuvaItemData.update(touched, t -> t.putInt("x2", 1));
            KuvaItemData.remove(touched, "x2");
            ItemStack plain = new ItemStack(KuvaLichItems.KUVA.get(), 5);
            st.append("清过数据的 和 没碰过的 = ").append(ItemStack.isSameItemSameComponents(touched, plain))
                    .append(" components=").append(touched.getComponentsPatch()).append('\n');
            ItemStack named = plain.copy();
            named.set(DataComponents.CUSTOM_NAME, Component.literal("x2"));
            st.append("改了名的 和 没改的 = ").append(ItemStack.isSameItemSameComponents(named, plain)).append('\n');
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            ItemStack enchanted = KuvaTestKit.enchant(sword.copy(), Enchantments.SHARPNESS, 1);
            st.append("附魔的 和 没附魔的 = ").append(ItemStack.isSameItemSameComponents(enchanted, sword)).append('\n');
            ItemStack tagged = new ItemStack(Items.IRON_SWORD);
            KuvaItemData.update(tagged, t -> t.putInt("a", 1));
            ItemStack tagged2 = new ItemStack(Items.IRON_SWORD);
            KuvaItemData.update(tagged2, t -> t.putInt("a", 2));
            st.append("自定义数据不同的两件 = ").append(ItemStack.isSameItemSameComponents(tagged, tagged2)).append('\n');
            // 空槽：安魂卡、战甲全空时存读
            ServerPlayer empty = KuvaTestKit.player(h);
            CompoundTag saved = empty.saveWithoutId(new CompoundTag());
            ServerPlayer again = new ServerPlayer(server, h.getLevel(), new GameProfile(UUID.randomUUID(), "kl_x2_empty"),
                    ClientInformation.createDefault());
            again.load(saved);
            st.append("全空存读 = ").append(KuvaPlayerData.get().card(again).serializeNBT(server.registryAccess())
                    .equals(KuvaPlayerData.get().card(empty).serializeNBT(server.registryAccess()))).append('\n');
            write(server, "stacking.txt", st.toString());
            h.succeed();
        });
    }

    @AfterBatch(batch = WEAPON)
    public static void afterWeapon(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
