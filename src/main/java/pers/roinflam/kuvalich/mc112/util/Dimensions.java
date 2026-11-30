package pers.roinflam.kuvalich.mc112.util;

import net.minecraft.world.DimensionType;
import net.minecraft.world.World;

import javax.annotation.Nonnull;

public final class Dimensions {

    private Dimensions() {
    }

    // 1.12.2 没有维度键：原版三个维度照 1.20.1 写成 minecraft:overworld 这样（配置里的维度名单按这个写），
    // 别的模组的维度用维度类型的名字
    @Nonnull
    public static String key(@Nonnull World world) {
        DimensionType type = world.provider.getDimensionType();
        if (type == DimensionType.OVERWORLD || type == DimensionType.NETHER || type == DimensionType.THE_END) {
            return "minecraft:" + type.getName();
        }
        return type.getName();
    }
}
