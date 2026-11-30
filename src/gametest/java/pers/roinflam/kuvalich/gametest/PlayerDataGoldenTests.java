package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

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

    private static RequiemCard card(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), IllegalStateException::new);
    }

    private static WarframeModules modules(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().modules(p), IllegalStateException::new);
    }

    private static void fill(EntityPlayerMP p) {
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
            KuvaItemData.updateSub(mods[i], "kuvalich_modules", t -> t.setInteger("ModuleLevel", level));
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
        PlayerLedger.setInbox(p, Compat.listOf(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        NBTTagCompound finale = new NBTTagCompound();
        finale.setInteger("generation", 3);
        finale.setBoolean("convert", false);
        PlayerLedger.putFinaleTag(p, finale);
        NBTTagCompound ally = new NBTTagCompound();
        ally.setInteger("generation", 2);
        ally.setString("name", "Hes Mira");
        PlayerLedger.setAllies(p, Compat.listOf(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        NBTTagCompound data = p.getEntityData();
        NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setBoolean(GUIDE_FLAG, true);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static void onlyRead(EntityPlayerMP p) {
        RequiemGateMenu menu = new RequiemGateMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = menu;
        p.closeContainer();
        PlayerLedger.getFinale(p);
        PlayerLedger.hasFinale(p);
        PlayerLedger.getInbox(p);
        PlayerLedger.inboxCount(p);
        PlayerLedger.getAllies(p);
        PlayerLedger.getActiveAlly(p);
        PlayerLedger.getAllyCooldownUntil(p);
    }

    private static void dump(GoldenText out, String who, NBTTagCompound saved) {
        NBTTagCompound caps = saved.getCompoundTag("ForgeCaps");
        out.line("== " + who + " ForgeCaps");
        for (String k : caps.getKeySet().stream().sorted().collect(Compat.toList())) {
            out.line(k + " = " + caps.getTag(k));
        }
        out.line("== " + who + " ForgeData" + (saved.hasKey("ForgeData") ? "" : "（没有）"));
        NBTTagCompound fd = saved.getCompoundTag("ForgeData");
        for (String k : fd.getKeySet().stream().sorted().collect(Compat.toList())) {
            out.line(k + " = " + fd.getTag(k));
        }
    }

    private static NBTTagCompound saveWithoutId(EntityPlayerMP p) {
        return p.writeToNBT(new NBTTagCompound());
    }

    private static Path dir(MinecraftServer server, String name) {
        return server.getDataDirectory().toPath().resolve(name);
    }

    private static void writeSnbt(MinecraftServer server, String file, NBTTagCompound tag) {
        try {
            Path d = dir(server, "kuvalich-golden");
            Files.createDirectories(d);
            Compat.writeString(d.resolve(file), tag.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void playerDataGolden(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        EntityPlayerMP full = KuvaTestKit.player(h);
        EntityPlayerMP empty = KuvaTestKit.player(h);
        fill(full);
        onlyRead(empty);
        NBTTagCompound fullTag = saveWithoutId(full);
        NBTTagCompound emptyTag = saveWithoutId(empty);

        GoldenText out = new GoldenText("PlayerDataGolden")
                .alias(full.getUniqueID(), "玩家满")
                .alias(empty.getUniqueID(), "玩家空");
        dump(out, "满", fullTag);
        dump(out, "空", emptyTag);
        out.write(server);
        writeSnbt(server, "PlayerDataGolden_full.snbt", fullTag);
        writeSnbt(server, "PlayerDataGolden_empty.snbt", emptyTag);

        // 同一版本里存完再读回来，两棵子树一字不差
        for (NBTTagCompound saved : new NBTTagCompound[]{fullTag, emptyTag}) {
            EntityPlayerMP back = new EntityPlayerMP(server, h.getLevel(), full.getGameProfile(), new PlayerInteractionManager(h.getLevel()));
            back.readFromNBT(saved);
            NBTTagCompound again = saveWithoutId(back);
            h.assertTrue(same(saved, again, "ForgeCaps") && same(saved, again, "ForgeData"),
                    "存档读回再存，两棵子树应当不变\n前 " + saved.getTag("ForgeCaps") + " " + saved.getTag("ForgeData")
                            + "\n后 " + again.getTag("ForgeCaps") + " " + again.getTag("ForgeData"));
        }

        Path base = dir(server, "kuvalich-golden-base");
        for (String f : new String[]{"PlayerDataGolden_full.snbt", "PlayerDataGolden_empty.snbt"}) {
            Path old = base.resolve(f);
            if (!Files.exists(old)) {
                continue;
            }
            NBTTagCompound oldTag;
            try {
                oldTag = JsonToNBT.getTagFromJson(Compat.readString(old, StandardCharsets.UTF_8));
            } catch (IOException | NBTException e) {
                h.fail("读不了基准存档 " + f + "：" + e);
                return;
            }
            EntityPlayerMP back = new EntityPlayerMP(server, h.getLevel(), full.getGameProfile(), new PlayerInteractionManager(h.getLevel()));
            back.readFromNBT(oldTag);
            NBTTagCompound again = saveWithoutId(back);
            h.assertTrue(same(oldTag, again, "ForgeCaps") && same(oldTag, again, "ForgeData"),
                    "基准存档 " + f + " 读回再存丢了东西\n旧 " + oldTag.getTag("ForgeCaps") + " " + oldTag.getTag("ForgeData")
                            + "\n新 " + again.getTag("ForgeCaps") + " " + again.getTag("ForgeData"));
            LogUtil.info("PlayerDataGoldenTests 基准存档 " + f + " 读回再存一致");
        }
        h.succeed();
    }

    private static boolean same(NBTTagCompound a, NBTTagCompound b, String key) {
        NBTBase x = a.getTag(key);
        NBTBase y = b.getTag(key);
        return x == null ? y == null : x.equals(y);
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
