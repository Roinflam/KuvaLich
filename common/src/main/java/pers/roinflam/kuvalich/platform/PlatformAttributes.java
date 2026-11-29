package pers.roinflam.kuvalich.platform;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 交互距离的两个属性。1.21.1 原版自带，两个平台都用原版的（别的模组、饰品的距离加成也都叠在这两个上），
 * 平台实现不用再覆写。
 */
public interface PlatformAttributes {

    default Holder<Attribute> entityReach() {
        return Attributes.ENTITY_INTERACTION_RANGE;
    }

    default Holder<Attribute> blockReach() {
        return Attributes.BLOCK_INTERACTION_RANGE;
    }
}
