package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.world.entity.ai.attributes.Attribute;
import pers.roinflam.kuvalich.platform.PlatformAttributes;

// 交互距离的两个属性在 Fabric 上还没有，调用方拿到 null 就不加这一条。类得在：少了它取平台实现时一起服就崩
public final class FabricAttributes implements PlatformAttributes {

    @Override
    public Attribute entityReach() {
        return null;
    }

    @Override
    public Attribute blockReach() {
        return null;
    }
}
