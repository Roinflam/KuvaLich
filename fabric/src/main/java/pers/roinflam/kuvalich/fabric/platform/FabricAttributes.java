package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.platform.PlatformAttributes;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * Fabric 1.20.1 没有交互距离属性，自己注册两个，基值、范围、创造模式的加成都照 Forge 的 ENTITY_REACH / BLOCK_REACH，
 * 词条和棱镜真理按 Forge 版的数值直接挂上来就行。用到距离的几处原版判定在 mixin/logic/reach 里改。
 * <p>
 * 原版那几处判定改的都是「比原版多出来的部分」，在传进来的值上加：别的模组（Pehkui、Reach Entity Attributes 之类）
 * 在同一处改过的照样保留，两边的加成叠在一起；本模组不去读它们的属性。
 * </p>
 */
public final class FabricAttributes implements PlatformAttributes {

    public static final double ENTITY_REACH_BASE = 3.0;
    public static final double BLOCK_REACH_BASE = 4.5;

    // 只建对象，入口里再注册：玩家的默认属性表可能在入口之前就建好了，那时候注册表还轮不到模组写
    public static final Attribute ENTITY_REACH =
            new RangedAttribute("attribute.name.kuvalich.entity_reach", ENTITY_REACH_BASE, 0.0, 1024.0).setSyncable(true);
    public static final Attribute BLOCK_REACH =
            new RangedAttribute("attribute.name.kuvalich.block_reach", BLOCK_REACH_BASE, 0.0, 1024.0).setSyncable(true);

    private static boolean registered;

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        Registry.register(BuiltInRegistries.ATTRIBUTE, new ResourceLocation(Reference.MOD_ID, "entity_reach"), ENTITY_REACH);
        Registry.register(BuiltInRegistries.ATTRIBUTE, new ResourceLocation(Reference.MOD_ID, "block_reach"), BLOCK_REACH);
    }

    @Override
    public Attribute entityReach() {
        return ENTITY_REACH;
    }

    @Override
    public Attribute blockReach() {
        return BLOCK_REACH;
    }

    public static double rawValue(Player player, Attribute attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance == null ? attribute.getDefaultValue() : instance.getValue();
    }

    // 照 Forge IForgePlayer#getEntityReach / getBlockReach：创造模式分别 +3、+0.5，属性为 0 时不加（0 是关掉交互）
    public static double entityReach(Player player) {
        double range = rawValue(player, ENTITY_REACH);
        return range == 0 ? 0 : range + (player.isCreative() ? 3.0 : 0.0);
    }

    public static double blockReach(Player player) {
        double range = rawValue(player, BLOCK_REACH);
        return range == 0 ? 0 : range + (player.isCreative() ? 0.5 : 0.0);
    }

    /**
     * 服务端校验用：原版的上限是写死的 6 格，Forge 换成不带创造加成的属性值加一段余量（方块 1.5、实体 3.0），
     * 默认值下正好也是 6 格。这里把属性比基值多出来的部分加到原上限上，比基值小时不收紧。
     */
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
