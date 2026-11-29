package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.platform.PlatformAttributes;

/**
 * 交互距离用 1.21.1 原版自带的两个属性（接口默认就是），这里不再自己注册。
 * 下面几个静态方法是给 mixin/logic/reach 里还在的判定用的，读的也是原版属性。
 */
public final class FabricAttributes implements PlatformAttributes {

    public static final double ENTITY_REACH_BASE = 3.0;
    public static final double BLOCK_REACH_BASE = 4.5;

    public static final Holder<Attribute> ENTITY_REACH = Attributes.ENTITY_INTERACTION_RANGE;
    public static final Holder<Attribute> BLOCK_REACH = Attributes.BLOCK_INTERACTION_RANGE;

    public static double rawValue(Player player, Holder<Attribute> attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance == null ? attribute.value().getDefaultValue() : instance.getValue();
    }

    // 原版属性里已经带着创造模式的临时加成，不再另加
    public static double entityReach(Player player) {
        return rawValue(player, ENTITY_REACH);
    }

    public static double blockReach(Player player) {
        return rawValue(player, BLOCK_REACH);
    }

    /** 服务端校验用：把属性比基值多出来的部分加到原上限上，比基值小时不收紧。 */
    public static double widenSquared(double limitSquared, double extra) {
        if (!(extra > 0) || !(limitSquared >= 0)) {
            return limitSquared;
        }
        double limit = Math.sqrt(limitSquared) + extra;
        return limit * limit;
    }

    public static double serverBlockExtra(Player player) {
        return rawValue(player, BLOCK_REACH) - BLOCK_REACH_BASE;
    }

    public static double serverEntityExtra(Player player) {
        return rawValue(player, ENTITY_REACH) - ENTITY_REACH_BASE;
    }
}
