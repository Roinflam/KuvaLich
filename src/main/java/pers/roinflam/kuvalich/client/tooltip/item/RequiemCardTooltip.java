package pers.roinflam.kuvalich.client.tooltip.item;

import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractRequiemCard;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.List;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class RequiemCardTooltip {

    private RequiemCardTooltip() {
    }

    @SubscribeEvent(order = 11)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();

        if (item instanceof AbstractRequiemCard) {
            List<Component> tooltip = event.getToolTip();

            // 获取物品的描述ID（1.20.1新API）
            // Get item description ID (1.20.1 new API)
            String descriptionId = item.getUnlocalizedName();

            tooltip.add(1, Component.translatable(descriptionId + ".first_tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));

            tooltip.add(2, Component.translatable(descriptionId + ".second_tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));
        }
    }
}
