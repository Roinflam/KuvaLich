package pers.roinflam.kuvalich.bus.event.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.Event;

import javax.annotation.Nullable;
import java.util.List;

// Forge: ItemTooltipEvent；NeoForge 1.21.1: ItemTooltipEvent
// Forge 的包名不在 client 下，但只在客户端发，所以放这里
public abstract class ItemTooltipEvent extends Event {

    public abstract ItemStack getItemStack();

    /** 提示框的行，可以直接改。 */
    public abstract List<Component> getToolTip();

    /** 搜索树建索引这类没有玩家的场合是 null。 */
    @Nullable
    public abstract Player getEntity();
}
