package pers.roinflam.kuvalich.platform;

import net.minecraft.world.entity.ai.attributes.Attribute;

import javax.annotation.Nullable;

/**
 * 交互距离的两个属性。Forge 上必须是 Forge 自己那两个（别的模组、饰品的距离加成都叠在上面）。
 * 返回 null 表示这个平台上没有，调用方跳过这一条加成。
 */
public interface PlatformAttributes {

    @Nullable
    Attribute entityReach();

    @Nullable
    Attribute blockReach();
}
