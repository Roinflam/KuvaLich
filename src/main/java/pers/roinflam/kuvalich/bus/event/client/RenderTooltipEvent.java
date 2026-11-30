package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.util.Either;
import pers.roinflam.kuvalich.mc112.text.FormattedText;
import pers.roinflam.kuvalich.mc112.gui.TooltipComponent;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;
import java.util.List;

// Forge: RenderTooltipEvent；NeoForge 1.21.1: RenderTooltipEvent
public abstract class RenderTooltipEvent extends Event {

    public abstract ItemStack getItemStack();

    /** 物品提示框真正画之前。取消就不画。 */
    public abstract static class Pre extends RenderTooltipEvent implements ICancellableEvent {

        /** 1.12.2：Forge 事件里的行，带 § 码的字符串，没换行，只读 */
        public abstract List<String> getLines();

        /**
         * 1.12.2：后面量宽、换行、逐行画的就是这一份，改了就照改过的画。
         * 拿不到（反射不通）时为 null；传进来的本来就是只读表的，改的时候抛 {@link UnsupportedOperationException}。
         */
        @Nullable
        public abstract List<String> getEditableLines();

        /** 鼠标位置，别的模组可能在更早的监听里改过 */
        public abstract int getX();

        public abstract int getY();

        public abstract int getScreenWidth();

        public abstract int getScreenHeight();

        public abstract int getMaxWidth();
    }

    /** 1.12.2：原版提示框的字画完以后。行是换行之后的最终那份，标题行下面多空 2 像素，每行 10 像素。 */
    public abstract static class PostText extends RenderTooltipEvent {

        public abstract List<String> getLines();

        public abstract int getX();

        public abstract int getY();

        public abstract int getWidth();

        public abstract int getHeight();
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
