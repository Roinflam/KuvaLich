package pers.roinflam.kuvalich.mc112.geo;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;

/** 1.20.1 GeckoLib 4 {@code DataTickets} 里本模组用得到的几个；物品视角那个是客户端类型，1.12.2 不放。 */
public final class DataTickets {

    public static final DataTicket<Double> TICK = new DataTicket<>("tick", Double.class);
    public static final DataTicket<Entity> ENTITY = new DataTicket<>("entity", Entity.class);
    public static final DataTicket<ItemStack> ITEMSTACK = new DataTicket<>("itemstack", ItemStack.class);
    public static final DataTicket<EntityModelData> ENTITY_MODEL_DATA = new DataTicket<>("entity_model_data", EntityModelData.class);

    private DataTickets() {
    }
}
