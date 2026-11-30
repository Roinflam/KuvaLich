package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;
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
import pers.roinflam.kuvalich.mc112.jdk.Compat;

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
        if (!(event.getEntity() instanceof EntityPlayerMP player) || !isRequiemMenu(player.openContainer)) {
            return;
        }
        returnCarriedAndClose(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void closeArmoryBeforeDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof EntityPlayerMP player
                && player.openContainer instanceof RequiemWarframeTableMenu) {
            // 这时血量已经是 0，giveOrDrop 会当死人直接扔地上；背包还没掉落，直接放进去
            ItemStack carried = player.inventory.getItemStack();
            if (!carried.isEmpty()) {
                player.inventory.setItemStack(ItemStack.EMPTY);
                player.inventory.placeItemBackInInventory(player.world, carried);
            }
            player.closeScreen();
        }
    }

    // 名字沿用以前只管战甲军械库时的，现在五个界面都管。之后被更后面的监听取消也不要紧：
    // 东西已经回了背包，界面关了就不会再退第二次
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void closeArmoryBeforeTravel(EntityTravelToDimensionEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof EntityPlayerMP player
                && isRequiemMenu(player.openContainer)) {
            ItemStack carried = player.inventory.getItemStack();
            if (!carried.isEmpty()) {
                player.inventory.setItemStack(ItemStack.EMPTY);
                InventoryUtil.giveOrDrop(player, carried);
            }
            player.closeScreen();
        }
    }

    // 关服时原版先存全部玩家、再逐个断线，断线要等下一次网络 tick 才处理，可关服时已经没有下一次了：
    // 下线事件不发，开着的界面里和光标上的东西都不在存档里。趁玩家还在，照下线那样先收好
    @SubscribeEvent(order = 4)
    public static void closeRequiemMenusOnStop(ServerStoppingEvent event) {
        for (EntityPlayerMP player : new ArrayList<>(event.getServer().getPlayerList().getPlayers())) {
            if (!isRequiemMenu(player.openContainer)) {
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
    public static void beforeRemove(EntityPlayerMP player) {
        if (isRequiemMenu(player.openContainer)) {
            returnCarriedAndClose(player);
        }
    }

    /**
     * 下线关界面期间的玩家。界面 removed() 里经 {@link InventoryUtil#giveOrDrop} 退回的槽位物品
     * 对这个人改走 {@link #stowOrInbox}，各界面自己决定退什么（预览格不退之类）的逻辑不用在这里重抄一遍。只在服务端主线程上用
     */
    @Nullable
    private static EntityPlayerMP closingOnLogout;
    private static boolean inboxedOnLogout;

    /** 正在下线关界面、东西已经按背包 + 待领取放好时返回 true，调用方不要再扔 */
    public static boolean stowIfClosingOnLogout(EntityPlayer player, ItemStack stack) {
        if (closingOnLogout == null || player != closingOnLogout) {
            return false;
        }
        stowOrInbox(closingOnLogout, stack);
        return true;
    }

    private static void returnCarriedAndClose(EntityPlayerMP player) {
        boolean alive = player.isEntityAlive();
        // 关界面途中别的模组可能当场让另一个人下线，两个标记都要能嵌套
        EntityPlayerMP outer = closingOnLogout;
        boolean outerInboxed = inboxedOnLogout;
        inboxedOnLogout = false;
        try {
            ItemStack carried = player.inventory.getItemStack();
            if (!carried.isEmpty()) {
                if (!alive) {
                    player.inventory.setItemStack(ItemStack.EMPTY);
                    InventoryUtil.giveOrDrop(player, carried);
                } else if (stowOrInbox(player, carried)) {
                    // 安置好了才清光标：没安置成的留在光标上，后面关界面时还会扔出来，不至于凭空没了
                    player.inventory.setItemStack(ItemStack.EMPTY);
                }
            }
            closingOnLogout = alive ? player : null;
            player.closeContainer();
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
    private static boolean stowOrInbox(EntityPlayerMP player, ItemStack stack) {
        InventoryPlayer inv = player.inventory;
        try {
            while (!stack.isEmpty()) {
                int slot = inv.storeItemStack(stack);
                if (slot < 0) {
                    slot = inv.getFirstEmptyStack();
                }
                if (slot < 0) {
                    break;
                }
                ItemStack there = inv.getStackInSlot(slot);
                int room = there.isEmpty() ? Math.min(stack.getMaxStackSize(), inv.getInventoryStackLimit())
                        : Math.min(there.getMaxStackSize(), inv.getInventoryStackLimit()) - there.getCount();
                if (room <= 0) {
                    break;
                }
                // 自己放，不走 Inventory.add：创造模式下它会把放不进的抹掉。放进去之后才从 stack 里扣
                int n = Math.min(room, stack.getCount());
                if (there.isEmpty()) {
                    ItemStack part = stack.copy();
                    part.setCount(n);
                    inv.setInventorySlotContents(slot, part);
                } else {
                    there.grow(n);
                }
                stack.shrink(n);
            }
        } catch (RuntimeException e) {
            LogUtil.error("下线时把 " + player.getGameProfile().getName() + " 的 " + stack + " 放回背包出错，剩下的进待领取", e);
        }
        inv.markDirty();
        if (stack.isEmpty()) {
            return true;
        }
        // 序列化会跑到物品自己的代码，可能抛；先做完再写待领取，写进去之后就不会再走扔地上那条，不会两边各一份
        NBTTagList tags;
        try {
            tags = PlayerLedger.writeItems(Compat.listOf(stack));
        } catch (RuntimeException | LinkageError e) {
            LogUtil.error("下线时 " + player.getGameProfile().getName() + " 的物品写不进待领取，改为扔在原地", e);
            try {
                // 扔原件：序列化都抛了，拷一份多半也抛
                player.dropItem(stack, false);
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

    static boolean isRequiemMenu(Container menu) {
        return menu instanceof RequiemGateMenu
                || menu instanceof RequiemWeaponTableMenu
                || menu instanceof RequiemWarframeTableMenu
                || menu instanceof RequiemRecastMenu
                || menu instanceof RequiemEvolveMenu;
    }
}
