package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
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

    private static RequiemCard card(Player p) {
        return KuvaPlayerData.get().card(p);
    }

    private static WarframeModules modules(Player p) {
        return KuvaPlayerData.get().modules(p);
    }

    private static void fill(ServerPlayer p) {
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
        KuvaItemData.updateSub(mod, "kuvalich_modules", t -> t.putInt("ModuleLevel", 4));
        m.setOne(mod);
        m.setFive(new ItemStack(Items.BOOK));
        m.setEphemera(EphemeraItem.create(EphemeraType.ORBIT, "ice", "Vesk Arru"));
        PlayerLedger.setInbox(p, List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        CompoundTag ally = new CompoundTag();
        ally.putInt("generation", 2);
        ally.putString("name", "Hes Mira");
        PlayerLedger.setAllies(p, List.of(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        KuvaPlayerData.get().persistedForWrite(p).putBoolean(GUIDE_FLAG, true);
    }

    private static CompoundTag persisted(Player p) {
        return KuvaPlayerData.get().persistedRead(p).copy();
    }

    private static CompoundTag withoutInbox(CompoundTag persisted) {
        CompoundTag copy = persisted.copy();
        copy.getCompound(Reference.MOD_ID).remove("inbox");
        return copy;
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                n += inv.getItem(i).getCount();
            }
        }
        return n;
    }

    private static void check(GameTestHelper h, ServerPlayer p, boolean keepEverything) {
        String path = keepEverything ? "末地回来" : "死亡重生";
        fill(p);
        PlayerList list = h.getLevel().getServer().getPlayerList();
        if (!keepEverything) {
            p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(!p.isAlive(), path + "：玩家应当先死掉");
        }
        // 死亡时本模组自己的处理（关军械库等）可能动数据，所以死后再拍，只比重生这一步
        CompoundTag cardBefore = card(p).serializeNBT(h.getLevel().registryAccess());
        CompoundTag modsBefore = modules(p).serializeNBT(h.getLevel().registryAccess());
        CompoundTag persBefore = persisted(p);
        // 1.21.1 要传移除原因，照原版两处调用：末地回来 CHANGED_DIMENSION，死亡重生 KILLED
        ServerPlayer fresh = list.respawn(p, keepEverything,
                keepEverything ? Entity.RemovalReason.CHANGED_DIMENSION : Entity.RemovalReason.KILLED);
        try {
            h.assertTrue(fresh != p, path + "：应当换了新玩家对象");
            String old = "旧对象 isRemoved=" + p.isRemoved() + " reason=" + p.getRemovalReason()
                    + " card=" + (card(p) != null) + " modules=" + (modules(p) != null);
            // Curios 的 Clone 监听会对旧玩家调 revive()（连带 reviveCaps），装了它旧对象就不是移除状态、能力也还在；
            // 只有旧对象确实还是移除状态时，才要求两个能力取不到
            if (p.isRemoved()) {
                h.assertTrue(card(p) == null && modules(p) == null, path + "：旧对象上两个能力应当都取不到，" + old);
            } else {
                LogUtil.info("RespawnDataTests " + path + "：旧玩家被别的模组复活了，跳过旧对象检查（" + old + "）");
            }
            RequiemCard c = card(fresh);
            WarframeModules m = modules(fresh);
            h.assertTrue(c != null && m != null, path + "：新对象上两个能力应当都在");
            h.assertTrue(cardBefore.equals(c.serializeNBT(h.getLevel().registryAccess())),
                    path + "：安魂卡应当整份跟过来\n前 " + cardBefore + "\n后 " + c.serializeNBT(h.getLevel().registryAccess()));
            h.assertTrue(modsBefore.equals(m.serializeNBT(h.getLevel().registryAccess())),
                    path + "：战甲模组应当整份跟过来\n前 " + modsBefore + "\n后 " + m.serializeNBT(h.getLevel().registryAccess()));
            h.assertTrue(!m.getEphemera().isEmpty(), path + "：幻纹格应当还在");
            // 重生事件里会试投一次收件箱，投进背包的从收件箱里扣掉，所以收件箱不比原样，比「收件箱 + 背包」件数守恒
            CompoundTag persAfter = persisted(fresh);
            h.assertTrue(withoutInbox(persBefore).equals(withoutInbox(persAfter)),
                    path + "：PlayerPersisted 应当整份跟过来\n前 " + persBefore + "\n后 " + persAfter);
            h.assertTrue(count(fresh, Items.DIAMOND) == 3 && count(fresh, Items.EMERALD) == 70,
                    path + "：收件箱里的东西应当一件不少（收件箱或背包里），钻石 " + count(fresh, Items.DIAMOND)
                            + " 绿宝石 " + count(fresh, Items.EMERALD));
            h.assertTrue(PlayerLedger.getActiveAlly(fresh) == 2 && PlayerLedger.getAllies(fresh).size() == 1,
                    path + "：盟友应当读得到");
        } finally {
            if (list.getPlayers().contains(fresh)) {
                list.remove(fresh);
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
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
