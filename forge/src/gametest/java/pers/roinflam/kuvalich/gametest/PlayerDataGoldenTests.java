package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 玩家存档里本模组那两棵子树（{@code ForgeCaps}、{@code ForgeData}）写成文本，外加整份存档的 SNBT。
 *
 * <p>两个玩家：一个数据填满；一个什么都没写过、只读过（进服、开关一次灭骸之扉、查一次账），
 * 读操作不能在存档里留下空的 {@code PlayerPersisted}。服务端目录下有 {@code kuvalich-golden-base/}
 * （从基准版本拷来的那次输出）时，再把那份旧存档读回来、重存一遍，两棵子树不能丢东西。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlayerDataGoldenTests {

    private static final String BATCH = "kl_player_data_golden";
    private static final String GUIDE_FLAG = Reference.MOD_ID + ":guidebook_v2_given";

    private PlayerDataGoldenTests() {
    }

    private static RequiemCard card(Player p) {
        return p.getCapability(CapabilityRegistryHandler.REQUIEM_CARD).orElseThrow(IllegalStateException::new);
    }

    private static WarframeModules modules(Player p) {
        return p.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).orElseThrow(IllegalStateException::new);
    }

    private static void fill(ServerPlayer p) {
        RequiemCard c = card(p);
        c.setKuvaLevel(9);
        c.setUnlockedCardStatus(2);
        c.setDecryptionProgress(4);
        c.setOneAnswer(1);
        c.setTwoAnswer(3);
        c.setThreeAnswer(6);
        c.setOneRiddle(2);
        c.setTwoRiddle(4);
        c.setOneCard(new ItemStack(Items.PAPER));
        c.setTwoCard(new ItemStack(Items.MAP));
        c.setMinimumLevelWeapon(20);
        c.setMaximumLevelWeapon(60);
        WarframeModules m = modules(p);
        ItemStack[] mods = new ItemStack[8];
        for (int i = 0; i < mods.length; i++) {
            mods[i] = new ItemStack(Items.PAPER);
            int level = i + 1;
            KuvaItemData.updateSub(mods[i], "kuvalich_modules", t -> t.putInt("ModuleLevel", level));
        }
        m.setOne(mods[0]);
        m.setTwo(mods[1]);
        m.setThree(mods[2]);
        m.setFour(mods[3]);
        m.setFive(mods[4]);
        m.setSix(mods[5]);
        m.setSeven(mods[6]);
        m.setEight(mods[7]);
        ItemStack eph = EphemeraItem.create(EphemeraType.COIL, "poison", "Vesk Arru");
        EphemeraItem.setColors(eph, 0x123456, 0x654321);
        m.setEphemera(eph);
        PlayerLedger.setInbox(p, List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        CompoundTag finale = new CompoundTag();
        finale.putInt("generation", 3);
        finale.putBoolean("convert", false);
        PlayerLedger.putFinaleTag(p, finale);
        CompoundTag ally = new CompoundTag();
        ally.putInt("generation", 2);
        ally.putString("name", "Hes Mira");
        PlayerLedger.setAllies(p, List.of(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        CompoundTag data = p.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(GUIDE_FLAG, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static void onlyRead(ServerPlayer p) {
        RequiemGateMenu menu = new RequiemGateMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = menu;
        p.doCloseContainer();
        PlayerLedger.getFinale(p);
        PlayerLedger.hasFinale(p);
        PlayerLedger.getInbox(p);
        PlayerLedger.inboxCount(p);
        PlayerLedger.getAllies(p);
        PlayerLedger.getActiveAlly(p);
        PlayerLedger.getAllyCooldownUntil(p);
    }

    private static void dump(GoldenText out, String who, CompoundTag saved) {
        CompoundTag caps = saved.getCompound("ForgeCaps");
        out.line("== " + who + " ForgeCaps");
        for (String k : caps.getAllKeys().stream().sorted().toList()) {
            out.line(k + " = " + caps.get(k));
        }
        out.line("== " + who + " ForgeData" + (saved.contains("ForgeData") ? "" : "（没有）"));
        CompoundTag fd = saved.getCompound("ForgeData");
        for (String k : fd.getAllKeys().stream().sorted().toList()) {
            out.line(k + " = " + fd.get(k));
        }
    }

    private static Path dir(MinecraftServer server, String name) {
        return server.getServerDirectory().toPath().resolve(name);
    }

    private static void writeSnbt(MinecraftServer server, String file, CompoundTag tag) {
        try {
            Path d = dir(server, "kuvalich-golden");
            Files.createDirectories(d);
            Files.writeString(d.resolve(file), NbtUtils.structureToSnbt(tag), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void playerDataGolden(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer full = KuvaTestKit.player(h);
        ServerPlayer empty = KuvaTestKit.player(h);
        fill(full);
        onlyRead(empty);
        CompoundTag fullTag = full.saveWithoutId(new CompoundTag());
        CompoundTag emptyTag = empty.saveWithoutId(new CompoundTag());

        GoldenText out = new GoldenText("PlayerDataGolden")
                .alias(full.getUUID(), "玩家满")
                .alias(empty.getUUID(), "玩家空");
        dump(out, "满", fullTag);
        dump(out, "空", emptyTag);
        out.write(server);
        writeSnbt(server, "PlayerDataGolden_full.snbt", fullTag);
        writeSnbt(server, "PlayerDataGolden_empty.snbt", emptyTag);

        // 同一版本里存完再读回来，两棵子树一字不差
        for (CompoundTag saved : new CompoundTag[]{fullTag, emptyTag}) {
            ServerPlayer back = new ServerPlayer(server, h.getLevel(), full.getGameProfile());
            back.load(saved);
            CompoundTag again = back.saveWithoutId(new CompoundTag());
            h.assertTrue(same(saved, again, "ForgeCaps") && same(saved, again, "ForgeData"),
                    "存档读回再存，两棵子树应当不变\n前 " + saved.get("ForgeCaps") + " " + saved.get("ForgeData")
                            + "\n后 " + again.get("ForgeCaps") + " " + again.get("ForgeData"));
        }

        Path base = dir(server, "kuvalich-golden-base");
        for (String f : new String[]{"PlayerDataGolden_full.snbt", "PlayerDataGolden_empty.snbt"}) {
            Path old = base.resolve(f);
            if (!Files.exists(old)) {
                continue;
            }
            CompoundTag oldTag;
            try {
                oldTag = NbtUtils.snbtToStructure(Files.readString(old, StandardCharsets.UTF_8));
            } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                h.fail("读不了基准存档 " + f + "：" + e);
                return;
            }
            ServerPlayer back = new ServerPlayer(server, h.getLevel(), full.getGameProfile());
            back.load(oldTag);
            CompoundTag again = back.saveWithoutId(new CompoundTag());
            h.assertTrue(same(oldTag, again, "ForgeCaps") && same(oldTag, again, "ForgeData"),
                    "基准存档 " + f + " 读回再存丢了东西\n旧 " + oldTag.get("ForgeCaps") + " " + oldTag.get("ForgeData")
                            + "\n新 " + again.get("ForgeCaps") + " " + again.get("ForgeData"));
            LogUtil.info("PlayerDataGoldenTests 基准存档 " + f + " 读回再存一致");
        }
        h.succeed();
    }

    private static boolean same(CompoundTag a, CompoundTag b, String key) {
        Tag x = a.get(key);
        Tag y = b.get(key);
        return x == null ? y == null : x.equals(y);
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
