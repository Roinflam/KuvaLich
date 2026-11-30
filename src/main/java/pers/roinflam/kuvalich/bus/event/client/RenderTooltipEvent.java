package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.util.Either;
import pers.roinflam.kuvalich.mc112.text.FormattedText;
import pers.roinflam.kuvalich.mc112.gui.TooltipComponent;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import java.util.List;

// Forge: RenderTooltipEvent；NeoForge 1.21.1: RenderTooltipEvent
public abstract class RenderTooltipEvent extends Event {

    public abstract ItemStack getItemStack();

    /** 物品提示框真正画之前。取消就不画。 */
    public abstract static class Pre extends RenderTooltipEvent implements ICancellableEvent {
    }

    /**
     * 文字行和图块组件拆成客户端组件之前，可以往列表里插组件。取消就不画这个提示框。
     * 和 Forge 一样不继承 {@link RenderTooltipEvent}。
     */
    public abstract static class GatherComponents extends Event implements ICancellableEvent {

        public abstract ItemStack getItemStack();

        public abstract List<Either<FormattedText, TooltipComponent>> getTooltipElements();
    }
}
