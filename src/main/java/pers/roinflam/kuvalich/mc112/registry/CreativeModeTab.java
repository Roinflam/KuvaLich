package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;

import javax.annotation.Nonnull;
import java.util.Collection;
import java.util.function.Supplier;

// 1.20.1 CreativeModeTab 的建法（builder().title().icon().displayItems()）。
// 1.12.2 的标签页一 new 就进了全局数组，所以只能在注册阶段建；内容照旧由 displayItems 现生成。
// 1.12.2：搜索页和 JEI 按物品自己的 getCreativeTab 收物品，物品还得各自 setCreativeTab 到这一页。
public final class CreativeModeTab extends CreativeTabs {

    private final Component title;
    private final Supplier<ItemStack> icon;
    private final DisplayItemsGenerator generator;

    private CreativeModeTab(Builder b) {
        super(labelOf(b.title));
        this.title = b.title;
        this.icon = b.icon;
        this.generator = b.generator;
        if (b.backgroundSuffix != null) {
            setBackgroundImageName(b.backgroundSuffix);
        }
        if (!b.showTitle) {
            setNoTitle();
        }
        if (!b.canScroll) {
            setNoScrollbar();
        }
    }

    // 1.20.1 的标题键是 itemGroup.<名>，1.12.2 的标签名正好拼成同一个键
    private static String labelOf(Component title) {
        if (title.getContents() instanceof TranslatableContents) {
            String key = ((TranslatableContents) title.getContents()).getKey();
            return key.startsWith("itemGroup.") ? key.substring("itemGroup.".length()) : key;
        }
        return title.getString();
    }

    @Nonnull
    public static Builder builder() {
        return new Builder();
    }

    @Nonnull
    public Component getDisplayName() {
        return title;
    }

    @Nonnull
    @Override
    public String getTranslatedTabLabel() {
        if (title.getContents() instanceof TranslatableContents) {
            return ((TranslatableContents) title.getContents()).getKey();
        }
        return title.getString();
    }

    @Nonnull
    @Override
    public ItemStack getTabIconItem() {
        ItemStack stack = icon.get();
        return stack == null ? ItemStack.EMPTY : stack;
    }

    @Override
    public void displayAllRelevantItems(@Nonnull NonNullList<ItemStack> items) {
        generator.accept(new ItemDisplayParameters(), (stack, visibility) -> {
            if (visibility != TabVisibility.SEARCH_TAB_ONLY && !stack.isEmpty()) {
                items.add(stack);
            }
        });
    }

    public enum TabVisibility {
        PARENT_AND_SEARCH_TABS,
        PARENT_TAB_ONLY,
        SEARCH_TAB_ONLY
    }

    // 1.20.1 里带着已启用特性和操作员权限；本模组的生成器一个都没读
    public static final class ItemDisplayParameters {
        public boolean hasPermissions() {
            return false;
        }
    }

    @FunctionalInterface
    public interface DisplayItemsGenerator {
        void accept(ItemDisplayParameters parameters, Output output);
    }

    @FunctionalInterface
    public interface Output {
        void accept(ItemStack stack, TabVisibility visibility);

        default void accept(ItemStack stack) {
            accept(stack, TabVisibility.PARENT_AND_SEARCH_TABS);
        }

        default void accept(Item item, TabVisibility visibility) {
            accept(new ItemStack(item), visibility);
        }

        default void accept(Item item) {
            accept(new ItemStack(item), TabVisibility.PARENT_AND_SEARCH_TABS);
        }

        default void accept(Block block, TabVisibility visibility) {
            accept(new ItemStack(block), visibility);
        }

        default void accept(Block block) {
            accept(new ItemStack(block), TabVisibility.PARENT_AND_SEARCH_TABS);
        }

        default void acceptAll(Collection<ItemStack> stacks, TabVisibility visibility) {
            for (ItemStack s : stacks) {
                accept(s, visibility);
            }
        }

        default void acceptAll(Collection<ItemStack> stacks) {
            acceptAll(stacks, TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    public static final class Builder {
        private Component title = Component.empty();
        private Supplier<ItemStack> icon = () -> ItemStack.EMPTY;
        private DisplayItemsGenerator generator = (p, o) -> {
        };
        private String backgroundSuffix;
        private boolean showTitle = true;
        private boolean canScroll = true;

        private Builder() {
        }

        public Builder title(@Nonnull Component title) {
            this.title = title;
            return this;
        }

        public Builder icon(@Nonnull Supplier<ItemStack> icon) {
            this.icon = icon;
            return this;
        }

        public Builder displayItems(@Nonnull DisplayItemsGenerator generator) {
            this.generator = generator;
            return this;
        }

        public Builder backgroundSuffix(@Nonnull String suffix) {
            this.backgroundSuffix = suffix;
            return this;
        }

        public Builder hideTitle() {
            this.showTitle = false;
            return this;
        }

        public Builder noScrollBar() {
            this.canScroll = false;
            return this;
        }

        @Nonnull
        public CreativeModeTab build() {
            return new CreativeModeTab(this);
        }
    }
}
