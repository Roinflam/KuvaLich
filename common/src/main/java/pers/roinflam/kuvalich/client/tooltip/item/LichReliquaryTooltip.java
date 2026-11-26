package pers.roinflam.kuvalich.client.tooltip.item;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.item.LichReliquary;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.List;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class LichReliquaryTooltip {

    private LichReliquaryTooltip() {
    }

    @SubscribeEvent(order = 5)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();

        if (item instanceof LichReliquary) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.translatable(item.getDescriptionId() + ".tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));
        }
    }
}
