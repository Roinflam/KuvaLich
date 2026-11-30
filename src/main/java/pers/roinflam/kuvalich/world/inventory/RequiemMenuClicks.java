package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.utils.InventoryUtil;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 五个安魂界面共用的点击、关闭处理，补 1.12.2 和 1.20.1 不一样的地方。
 */
final class RequiemMenuClicks {

    private RequiemMenuClicks() {
    }

    /**
     * 1.12.2 的 processClickWindow 不看 canInteractWith，界面失效了照样处理点击，要到下一 tick 才关；
     * 1.20.1 失效的界面直接不处理。返回 true 时调用方别再调 super.slotClick
     */
    static boolean refuse(Container menu, EntityPlayer player) {
        return !player.world.isRemote && !menu.canInteractWith(player);
    }

    /**
     * 1.12.2 只有点击结果和客户端对上了才 detectAndSendChanges，对不上只重发格子；
     * 铸、融的预览靠它重算，不补的话连发几个包就能拿到旧预览
     */
    static void afterClick(Container menu, EntityPlayer player) {
        if (!player.world.isRemote) {
            menu.detectAndSendChanges();
        }
    }

    /** 1.12.2 原版关界面时把光标上的东西扔在地上，1.20.1 是放回背包 */
    static void returnCarried(EntityPlayer player) {
        if (player.world.isRemote) {
            return;
        }
        ItemStack carried = player.inventory.getItemStack();
        if (!carried.isEmpty()) {
            player.inventory.setItemStack(ItemStack.EMPTY);
            try {
                InventoryUtil.giveOrDrop(player, carried);
            } catch (RuntimeException e) {
                // 没放完的挂回光标，接着由原版关界面扔在脚下，不至于凭空没了
                LogUtil.error("关界面时把 " + player.getName() + " 光标上的 " + carried + " 放回背包出错", e);
                if (!carried.isEmpty()) {
                    player.inventory.setItemStack(carried);
                }
            }
        }
    }
}
