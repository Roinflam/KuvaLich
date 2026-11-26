package pers.roinflam.kuvalich.item;

import net.minecraft.network.chat.Component;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * 安魂宝石
 * Requiem Gem
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public class RequiemGem extends Item {

    public RequiemGem(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @SubscribeEvent(order = 4)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();

        if (item instanceof RequiemGem) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.translatable(item.getDescriptionId() + ".tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));
        }
    }

    @Override
    public @NotNull Rarity getRarity(@NotNull ItemStack stack) {
        return Rarity.EPIC;
    }
}