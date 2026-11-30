package pers.roinflam.kuvalich.mc112.geo;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

/** 1.20.1 GeckoLib 4 {@code GeoItem}。 */
public interface GeoItem extends GeoAnimatable {

    String ID_NBT_KEY = "GeckoLibID";

    /** 同 4：没有 NBT 的堆共用一个编号，有 NBT 没写编号的共用 0。 */
    static long getId(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return Long.MAX_VALUE;
        }
        return tag.getLong(ID_NBT_KEY);
    }

    /**
     * 1.12.2：物品渲染器（{@code TileEntityItemStackRenderer} 的子类）的类全名，客户端登记模型时按名字造出来挂上。
     * 写成字符串是为了物品类本身不引用客户端类，专用服照样能加载。返回 null 表示不用 GeckoLib 渲染器。
     */
    @Nullable
    default String rendererClassName() {
        return null;
    }
}
