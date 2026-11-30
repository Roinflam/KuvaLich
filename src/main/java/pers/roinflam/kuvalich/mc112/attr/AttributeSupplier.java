package pers.roinflam.kuvalich.mc112.attr;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// 1.20.1 AttributeSupplier 的形状：实体的默认属性表。1.12.2 在 applyEntityAttributes 里调 applyTo 落到实体上。
public final class AttributeSupplier {

    private final Map<IAttribute, Double> values;

    private AttributeSupplier(Map<IAttribute, Double> values) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    @Nonnull
    public static Builder builder() {
        return new Builder();
    }

    @Nonnull
    public Map<IAttribute, Double> values() {
        return values;
    }

    public boolean hasAttribute(@Nonnull IAttribute attribute) {
        return values.containsKey(attribute);
    }

    public double getBaseValue(@Nonnull IAttribute attribute) {
        Double v = values.get(attribute);
        if (v == null) {
            throw new IllegalArgumentException("没有这个属性：" + attribute.getName());
        }
        return v;
    }

    // 原版已经挂上的只改基础值，没挂的先挂再改
    public void applyTo(@Nonnull EntityLivingBase entity) {
        AbstractAttributeMap map = entity.getAttributeMap();
        for (Map.Entry<IAttribute, Double> e : values.entrySet()) {
            IAttributeInstance inst = map.getAttributeInstance(e.getKey());
            if (inst == null) {
                inst = map.registerAttribute(e.getKey());
            }
            inst.setBaseValue(e.getValue());
        }
    }

    public static final class Builder {
        private final Map<IAttribute, Double> values = new LinkedHashMap<>();

        private Builder() {
        }

        @Nonnull
        public Builder add(@Nonnull IAttribute attribute) {
            values.put(attribute, attribute.getDefaultValue());
            return this;
        }

        @Nonnull
        public Builder add(@Nonnull IAttribute attribute, double value) {
            values.put(attribute, value);
            return this;
        }

        @Nonnull
        public AttributeSupplier build() {
            return new AttributeSupplier(values);
        }
    }
}
