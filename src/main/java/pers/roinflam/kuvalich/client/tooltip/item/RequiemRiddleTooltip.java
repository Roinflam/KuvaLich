package pers.roinflam.kuvalich.client.tooltip.item;

import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.item.RequiemRiddle;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.List;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class RequiemRiddleTooltip {

    private RequiemRiddleTooltip() {
    }

    @SubscribeEvent(order = 3)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();

        if (item instanceof RequiemRiddle) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.translatable(item.getUnlocalizedName() + ".tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));
        }
    }
}
