package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.nemesis.FinaleSettlement;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.InventoryUtil;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 下线时先关掉安魂系列的界面，再让原版存档
 *
 * <p>原版 {@code PlayerList#remove} 先 {@code save(player)}，之后移除实体时才 {@code doCloseContainer}。
 * 这几个界面关闭时把槽位里的东西交还玩家（军械库、铸、融退回背包，灭骸之扉写进安魂卡数据），
 * 落在存档之后就白写了：开着界面下线或退出单人世界，放在里面的武器、卡就没了。
 * {@code PlayerLoggedOutEvent} 在 remove 一开头、存档之前发，这里先关一次，关闭时交还的东西就进了存档；
 * 之后原版看到界面已经关了，不会再关第二次。</p>
 *
 * <p>手上拿着（光标上）的东西原版下线时扔在地上（它那时已经认为玩家断线了），这里先放回背包，
 * 放不下的进待领取、当场存盘，重登后再往背包里放。关界面时槽位里退回的东西（武器、模组卡等）同样处理。
 * 死亡、跨维度、平常关界面时人还在场，放不下照旧扔在脚下。</p>
 *
 * <p>下线这一步还要从 {@code PlayerList.remove} 一开头调一次（{@code MixinPlayerListRemove}）：
 * 部分混合端服务端在发登出事件之前就把开着的界面的光标放回背包、放不下的扔在脚下，等到事件里光标已经空了。</p>
 *
 * <p>开着战甲军械库时死亡、开着任一个界面跨维度同理：原版先把玩家标成已移除再关界面，关界面时看到玩家不在世界里就把光标上的
 * 和槽位退回的东西扔出去，跨维度时扔在离开的那个维度，死在岩浆、虚空里幻纹就没了。这两条路在事件里先放回背包再关界面；死亡时放回背包以后跟着背包走
 * （死亡不掉落、墓碑类模组照常接手）。这时能力数据可能已经失效，关界面那次写回不一定生效，
 * 幻纹格不丢东西靠的是每次操作当场写回。</p>
 */
@EventBusSubscriber
public final class RequiemMenuLogoutGuard {

    private RequiemMenuLogoutGuard() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, order = 1)
    public static void closeRequiemMenuBeforeSave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isRequiemMenu(player.containerMenu)) {
            return;
        }
        returnCarriedAndClose(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void closeArmoryBeforeDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player
                && player.containerMenu instanceof RequiemWarframeTableMenu) {
            // 这时血量已经是 0，giveOrDrop 会当死人直接扔地上；背包还没掉落，直接放进去
            ItemStack carried = player.containerMenu.getCarried();
            if (!carried.isEmpty()) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(carried);
            }
            player.closeContainer();
        }
    }

    // 名字沿用以前只管战甲军械库时的，现在五个界面都管。之后被更后面的监听取消也不要紧：
    // 东西已经回了背包，界面关了就不会再退第二次
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void closeArmoryBeforeTravel(EntityTravelToDimensionEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player
                && isRequiemMenu(player.containerMenu)) {
            ItemStack carried = player.containerMenu.getCarried();
            if (!carried.isEmpty()) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
                InventoryUtil.giveOrDrop(player, carried);
            }
            player.closeContainer();
        }
    }

    // 关服时原版先存全部玩家再逐个断线，断线要等发包完成后才处理，关服时已经等不到了：
    // remove 不走、下线事件不发，开着的界面里和光标上的东西都不在存档里。趁玩家还在，照下线那样先收好
    @SubscribeEvent(order = 4)
    public static void closeRequiemMenusOnStop(ServerStoppingEvent event) {
        // Fabric 起服失败也发关服事件，那时还没有玩家列表
        PlayerList list = event.getServer().getPlayerList();
        if (list == null) {
            return;
        }
        for (ServerPlayer player : new ArrayList<>(list.getPlayers())) {
            if (!isRequiemMenu(player.containerMenu)) {
                continue;
            }
            try {
                returnCarriedAndClose(player);
            } catch (RuntimeException | LinkageError e) {
                LogUtil.error("关服前关闭 " + player.getGameProfile().getName() + " 的安魂界面出错", e);
            }
        }
    }

    /** {@code PlayerList.remove} 一开头调（{@code MixinPlayerListRemove}），见类注释 */
    public static void beforeRemove(ServerPlayer player) {
        if (isRequiemMenu(player.containerMenu)) {
            returnCarriedAndClose(player);
        }
    }

    /**
     * 下线关界面期间的玩家。界面 removed() 里经 {@link InventoryUtil#giveOrDrop} 退回的槽位物品
     * 对这个人改走 {@link #stowOrInbox}，各界面自己决定退什么（预览格不退之类）的逻辑不用在这里重抄一遍。只在服务端主线程上用
     */
    @Nullable
    private static ServerPlayer closingOnLogout;
    private static boolean inboxedOnLogout;

    /** 正在下线关界面、东西已经按背包 + 待领取放好时返回 true，调用方不要再扔 */
    public static boolean stowIfClosingOnLogout(Player player, ItemStack stack) {
        if (closingOnLogout == null || player != closingOnLogout) {
            return false;
        }
        stowOrInbox(closingOnLogout, stack);
        return true;
    }

    private static void returnCarriedAndClose(ServerPlayer player) {
        boolean alive = player.isAlive();
        // 关界面途中别的模组可能当场让另一个人下线，两个标记都要能嵌套
        ServerPlayer outer = closingOnLogout;
        boolean outerInboxed = inboxedOnLogout;
        inboxedOnLogout = false;
        try {
            ItemStack carried = player.containerMenu.getCarried();
            if (!carried.isEmpty()) {
                if (!alive) {
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                    InventoryUtil.giveOrDrop(player, carried);
                } else if (stowOrInbox(player, carried)) {
                    // 安置好了才清光标：没安置成的留在光标上，后面关界面时还会扔出来，不至于凭空没了
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                }
            }
            closingOnLogout = alive ? player : null;
            player.doCloseContainer();
        } finally {
            boolean inboxed = inboxedOnLogout;
            closingOnLogout = outer;
            inboxedOnLogout = outerInboxed;
            if (inboxed) {
                FinaleSettlement.saveNow(player);
            }
        }
    }

    /**
     * 先叠同种、再放空格，剩下的进待领取：人已经走了，扔在地上没人捡，过几分钟就消失。
     *
     * @return 东西有了去处（背包、待领取或地上）；false 是连扔都扔不出去，还在 {@code stack} 里
     */
    private static boolean stowOrInbox(ServerPlayer player, ItemStack stack) {
        Inventory inv = player.getInventory();
        try {
            while (!stack.isEmpty()) {
                int slot = inv.getSlotWithRemainingSpace(stack);
                if (slot < 0) {
                    slot = inv.getFreeSlot();
                }
                if (slot < 0) {
                    break;
                }
                ItemStack there = inv.getItem(slot);
                int room = there.isEmpty() ? Math.min(stack.getMaxStackSize(), inv.getMaxStackSize())
                        : Math.min(there.getMaxStackSize(), inv.getMaxStackSize()) - there.getCount();
                if (room <= 0) {
                    break;
                }
                // 自己放，不走 Inventory.add：创造模式下它会把放不进的抹掉。放进去之后才从 stack 里扣
                int n = Math.min(room, stack.getCount());
                if (there.isEmpty()) {
                    inv.setItem(slot, stack.copyWithCount(n));
                } else {
                    there.grow(n);
                }
                stack.shrink(n);
            }
        } catch (RuntimeException e) {
            LogUtil.error("下线时把 " + player.getGameProfile().getName() + " 的 " + stack + " 放回背包出错，剩下的进待领取", e);
        }
        inv.setChanged();
        if (stack.isEmpty()) {
            return true;
        }
        // 序列化会跑到物品自己的代码，可能抛；先做完再写待领取，写进去之后就不会再走扔地上那条，不会两边各一份
        ListTag tags;
        try {
            tags = PlayerLedger.writeItems(List.of(stack), player.level().registryAccess());
        } catch (RuntimeException | LinkageError e) {
            LogUtil.error("下线时 " + player.getGameProfile().getName() + " 的物品写不进待领取，改为扔在原地", e);
            try {
                // 扔原件：序列化都抛了，拷一份多半也抛
                player.drop(stack, false);
                return true;
            } catch (RuntimeException | LinkageError e2) {
                LogUtil.error("下线时 " + player.getGameProfile().getName() + " 的物品也扔不出去", e2);
                return false;
            }
        }
        PlayerLedger.appendToInbox(player, tags);
        stack.setCount(0);
        inboxedOnLogout = true;
        return true;
    }

    static boolean isRequiemMenu(AbstractContainerMenu menu) {
        return menu instanceof RequiemGateMenu
                || menu instanceof RequiemWeaponTableMenu
                || menu instanceof RequiemWarframeTableMenu
                || menu instanceof RequiemRecastMenu
                || menu instanceof RequiemEvolveMenu;
    }
}
