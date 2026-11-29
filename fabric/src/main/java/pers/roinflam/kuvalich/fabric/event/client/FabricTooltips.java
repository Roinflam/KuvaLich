package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.datafixers.util.Either;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderTooltipEvent;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 物品提示框那几种事件在 Fabric 上的落点，由 {@code mixin/client/tooltip} 调过来。只在渲染线程用。
 * <p>
 * Forge 在 {@code GuiGraphics} 上记着「正在画哪件物品的提示」（{@code tooltipStack}），原版没有，
 * 这里在两个带物品的入口（容器界面的悬停格子、{@code renderTooltip(Font, ItemStack, int, int)}）调进去时记下。
 * </p>
 */
public final class FabricTooltips {

    private static ItemStack stack = ItemStack.EMPTY;

    private FabricTooltips() {
    }

    public static void init() {
        KuvaBus.provide(
                ItemTooltipEvent.class,
                RenderTooltipEvent.GatherComponents.class,
                RenderTooltipEvent.Pre.class);

        ItemTooltipCallback.EVENT.register((s, context, flag, lines) -> {
            if (KuvaBus.hasListeners(ItemTooltip.class)) {
                KuvaBus.post(new ItemTooltip(s, lines, Minecraft.getInstance().player));
            }
        });
    }

    /** 画这件物品的提示期间 {@link #currentStack()} 是它；客户端平台带物品画提示的那个方法也走这里。 */
    public static void withStack(ItemStack s, Runnable render) {
        ItemStack prev = stack;
        stack = s;
        try {
            render.run();
        } finally {
            stack = prev;
        }
    }

    public static ItemStack currentStack() {
        return stack;
    }

    /**
     * 同 Forge 的 {@code gatherTooltipComponents}：文字行和物品自带的图块（下标 1）交给监听改，再拆成客户端组件。
     * 监听没动过列表就用原版拆好的那份。返回 null 表示被取消、整个提示框不画。
     */
    @Nullable
    public static List<ClientTooltipComponent> gather(List<ClientTooltipComponent> vanilla, List<Component> lines,
                                                      Optional<TooltipComponent> image) {
        if (!KuvaBus.hasListeners(Gather.class)) {
            return vanilla;
        }
        List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>(lines.size() + 1);
        for (Component line : lines) {
            elements.add(Either.left(line));
        }
        image.ifPresent(c -> elements.add(1, Either.right(c)));
        Object[] before = elements.toArray();

        Gather e = KuvaBus.post(new Gather(stack, elements));
        if (e.isCanceled()) {
            return null;
        }
        List<Either<FormattedText, TooltipComponent>> after = e.getTooltipElements();
        if (same(before, after)) {
            return vanilla;
        }
        List<ClientTooltipComponent> out = new ArrayList<>(after.size());
        for (Either<FormattedText, TooltipComponent> el : after) {
            out.add(el.map(
                    text -> ClientTooltipComponent.create(text instanceof Component c
                            ? c.getVisualOrderText() : Language.getInstance().getVisualOrder(text)),
                    ClientTooltipComponent::create));
        }
        return out;
    }

    private static boolean same(Object[] before, List<?> after) {
        if (before.length != after.size()) {
            return false;
        }
        for (int i = 0; i < before.length; i++) {
            if (before[i] != after.get(i)) {
                return false;
            }
        }
        return true;
    }

    /** 拆好组件、真正画之前（Forge 的 {@code RenderTooltipEvent.Pre}）。返回 true 时不画。 */
    public static boolean preCanceled() {
        return KuvaBus.hasListeners(Pre.class) && KuvaBus.post(new Pre(stack)).isCanceled();
    }

    // ==================== 事件 ====================

    static final class ItemTooltip extends ItemTooltipEvent {
        private final ItemStack stack;
        private final List<Component> lines;
        @Nullable
        private final Player player;

        ItemTooltip(ItemStack stack, List<Component> lines, @Nullable Player player) {
            this.stack = stack;
            this.lines = lines;
            this.player = player;
        }

        @Override
        public ItemStack getItemStack() {
            return stack;
        }

        @Override
        public List<Component> getToolTip() {
            return lines;
        }

        @Nullable
        @Override
        public Player getEntity() {
            return player;
        }
    }

    static final class Gather extends RenderTooltipEvent.GatherComponents {
        private final ItemStack stack;
        private final List<Either<FormattedText, TooltipComponent>> elements;

        Gather(ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements) {
            this.stack = stack;
            this.elements = elements;
        }

        @Override
        public ItemStack getItemStack() {
            return stack;
        }

        @Override
        public List<Either<FormattedText, TooltipComponent>> getTooltipElements() {
            return elements;
        }
    }

    static final class Pre extends RenderTooltipEvent.Pre {
        private final ItemStack stack;

        Pre(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public ItemStack getItemStack() {
            return stack;
        }
    }
}
