package pers.roinflam.kuvalich.utils;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * 属性修饰符的构造。1.21.1 的修饰符按 {@link ResourceLocation} 认，本模组的一律是 {@code kuvalich:<key>}。
 */
public final class KuvaAttrs {

    public static final AttributeModifier.Operation ADD = AttributeModifier.Operation.ADD_VALUE;
    public static final AttributeModifier.Operation MULTIPLY_BASE = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    public static final AttributeModifier.Operation MULTIPLY_TOTAL = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;

    /** {@code WarframeEffects} 固定生命上限修饰符在 1.20.1 用的 UUID */
    public static final UUID LEGACY_FIXED_HEALTH = UUID.fromString("a1b2c3d4-1111-2222-3333-444444444444");
    /** {@code WarframeEffects} 固定护甲上限修饰符在 1.20.1 用的 UUID */
    public static final UUID LEGACY_FIXED_ARMOR = UUID.fromString("a1b2c3d4-5555-6666-7777-888888888888");

    private KuvaAttrs() {
    }

    /** key 只能是小写字母、数字和 {@code _-./}，不合规照 {@link KuvaIds#of} 抛异常 */
    public static ResourceLocation id(String key) {
        return KuvaIds.of(Reference.MOD_ID, key);
    }

    public static AttributeModifier modifier(String key, double amount, AttributeModifier.Operation operation) {
        return new AttributeModifier(id(key), amount, operation);
    }

    // 下面几个是存档迁移用的，不能删：1.20.1 的修饰符按 UUID 存，原版的修复器把认不出的 UUID 换成
    // minecraft:<小写 uuid>，按新 id 摘不掉旧的那份，会和新加的叠成两份。只有推得出旧 UUID 才清得掉。

    /** 1.20.1 存下的修饰符升到 1.21.1 之后的 id */
    public static ResourceLocation legacyId(UUID uuid) {
        return KuvaIds.of("minecraft", uuid.toString().toLowerCase(Locale.ROOT));
    }

    /**
     * 动态属性挂的修饰符在 1.20.1 的 id。推法照 1.20.1 的 {@code DynamicAttributeManager.getModifierUUID}：
     * {@code nameUUIDFromBytes("kuvalich:dynamic_attribute:" + 动态属性名 + ":" + 目标属性的 descriptionId)}
     */
    public static ResourceLocation legacyId(String dynamicAttributeName, Holder<Attribute> target) {
        return legacyId(legacyDynamicUuid(dynamicAttributeName, target.value().getDescriptionId()));
    }

    public static UUID legacyDynamicUuid(String dynamicAttributeName, String targetDescriptionId) {
        String name = "kuvalich:dynamic_attribute:" + dynamicAttributeName + ":" + targetDescriptionId;
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
