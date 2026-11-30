package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerList;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 走真的 {@code PlayerList.respawn}（死亡重生、从末地回来两条路）：安魂卡、战甲模组（含幻纹格）、
 * 收件箱 / 盟友 / 指南标记都跟到新玩家对象上。
 *
 * <p>以前的克隆测试是自己 new 新玩家再 {@code restoreFrom}，旧玩家没先从世界移除，
 * 抓不到「复制时旧玩家已经是移除状态」这种接法上的毛病。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RespawnDataTests {

    private static final String BATCH = "kl_respawn_data";
    private static final String GUIDE_FLAG = Reference.MOD_ID + ":guidebook_v2_given";

    private RespawnDataTests() {
    }

    private static RequiemCard card(EntityPlayer p) {
        return KuvaPlayerData.get().card(p);
    }

    private static WarframeModules modules(EntityPlayer p) {
        return KuvaPlayerData.get().modules(p);
    }

    private static void fill(EntityPlayerMP p) {
        RequiemCard c = card(p);
        c.setKuvaLevel(7);
        c.setDecryptionProgress(3);
        c.setOneAnswer(2);
        c.setTwoAnswer(5);
        c.setOneRiddle(1);
        c.setOneCard(new ItemStack(Items.PAPER));
        c.setMinimumLevelWeapon(10);
        c.setMaximumLevelWeapon(40);
        WarframeModules m = modules(p);
        ItemStack mod = new ItemStack(Items.PAPER);
        KuvaItemData.updateSub(mod, "kuvalich_modules", t -> t.setInteger("ModuleLevel", 4));
        m.setOne(mod);
        m.setFive(new ItemStack(Items.BOOK));
        m.setEphemera(EphemeraItem.create(EphemeraType.ORBIT, "ice", "Vesk Arru"));
        PlayerLedger.setInbox(p, Compat.listOf(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        NBTTagCompound ally = new NBTTagCompound();
        ally.setInteger("generation", 2);
        ally.setString("name", "Hes Mira");
        PlayerLedger.setAllies(p, Compat.listOf(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        KuvaPlayerData.get().persistedForWrite(p).setBoolean(GUIDE_FLAG, true);
    }

    private static NBTTagCompound persisted(EntityPlayer p) {
        return KuvaPlayerData.get().persistedRead(p).copy();
    }

    private static NBTTagCompound withoutInbox(NBTTagCompound persisted) {
        NBTTagCompound copy = persisted.copy();
        copy.getCompoundTag(Reference.MOD_ID).removeTag("inbox");
        return copy;
    }

    private static int count(EntityPlayerMP p, Item item) {
        int n = 0;
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        InventoryPlayer inv = p.inventory;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            if (inv.getStackInSlot(i).getItem() == item) {
                n += inv.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    private static void check(GameTestHelper h, EntityPlayerMP p, boolean keepEverything) {
        String path = keepEverything ? "末地回来" : "死亡重生";
        fill(p);
        PlayerList list = h.getLevel().getMinecraftServer().getPlayerList();
        if (!keepEverything) {
            p.attackEntityFrom(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
            h.assertTrue(!p.isEntityAlive(), path + "：玩家应当先死掉");
        }
        // 死亡时本模组自己的处理（关军械库等）可能动数据，所以死后再拍，只比重生这一步
        NBTTagCompound cardBefore = card(p).serializeNBT();
        NBTTagCompound modsBefore = modules(p).serializeNBT();
        NBTTagCompound persBefore = persisted(p);
        EntityPlayerMP fresh = list.recreatePlayerEntity(p, p.dimension, keepEverything);
        try {
            h.assertTrue(fresh != p, path + "：应当换了新玩家对象");
            String old = "旧对象 isRemoved=" + p.isDead + " addedToWorld=" + p.isAddedToWorld()
                    + " card=" + (card(p) != null) + " modules=" + (modules(p) != null);
            // Curios 的 Clone 监听会对旧玩家调 revive()（连带 reviveCaps），装了它旧对象就不是移除状态、能力也还在；
            // 只有旧对象确实还是移除状态时，才要求两个能力取不到
            if (p.isDead) {
                h.assertTrue(card(p) == null && modules(p) == null, path + "：旧对象上两个能力应当都取不到，" + old);
            } else {
                LogUtil.info("RespawnDataTests " + path + "：旧玩家被别的模组复活了，跳过旧对象检查（" + old + "）");
            }
            RequiemCard c = card(fresh);
            WarframeModules m = modules(fresh);
            h.assertTrue(c != null && m != null, path + "：新对象上两个能力应当都在");
            h.assertTrue(cardBefore.equals(c.serializeNBT()),
                    path + "：安魂卡应当整份跟过来\n前 " + cardBefore + "\n后 " + c.serializeNBT());
            h.assertTrue(modsBefore.equals(m.serializeNBT()),
                    path + "：战甲模组应当整份跟过来\n前 " + modsBefore + "\n后 " + m.serializeNBT());
            h.assertTrue(!m.getEphemera().isEmpty(), path + "：幻纹格应当还在");
            // 重生事件里会试投一次收件箱，投进背包的从收件箱里扣掉，所以收件箱不比原样，比「收件箱 + 背包」件数守恒
            NBTTagCompound persAfter = persisted(fresh);
            h.assertTrue(withoutInbox(persBefore).equals(withoutInbox(persAfter)),
                    path + "：PlayerPersisted 应当整份跟过来\n前 " + persBefore + "\n后 " + persAfter);
            h.assertTrue(count(fresh, Items.DIAMOND) == 3 && count(fresh, Items.EMERALD) == 70,
                    path + "：收件箱里的东西应当一件不少（收件箱或背包里），钻石 " + count(fresh, Items.DIAMOND)
                            + " 绿宝石 " + count(fresh, Items.EMERALD));
            h.assertTrue(PlayerLedger.getActiveAlly(fresh) == 2 && PlayerLedger.getAllies(fresh).size() == 1,
                    path + "：盟友应当读得到");
        } finally {
            MockPlayers.leaveServer(fresh);
            if (p != fresh) {
                MockPlayers.leaveServer(p);
            }
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void deathRespawnKeepsData(GameTestHelper h) {
        check(h, KuvaTestKit.player(h), false);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void endReturnKeepsData(GameTestHelper h) {
        check(h, KuvaTestKit.player(h), true);
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
