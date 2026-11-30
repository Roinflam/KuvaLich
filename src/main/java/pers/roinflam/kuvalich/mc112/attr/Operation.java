package pers.roinflam.kuvalich.mc112.attr;

import net.minecraft.entity.ai.attributes.AttributeModifier;

import javax.annotation.Nonnull;
import java.util.UUID;

// 1.20.1 的 AttributeModifier.Operation；1.12.2 的修饰符只存 0 / 1 / 2 这个编号，算法两边一样
public enum Operation {
    ADDITION(0),
    MULTIPLY_BASE(1),
    MULTIPLY_TOTAL(2);

    private static final Operation[] BY_ID = {ADDITION, MULTIPLY_BASE, MULTIPLY_TOTAL};

    private final int id;

    Operation(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public int toValue() {
        return id;
    }

    @Nonnull
    public static Operation fromValue(int id) {
        if (id < 0 || id >= BY_ID.length) {
            throw new IllegalArgumentException("未知的属性运算编号：" + id);
        }
        return BY_ID[id];
    }

    @Nonnull
    public static Operation of(@Nonnull AttributeModifier modifier) {
        return fromValue(modifier.getOperation());
    }

    @Nonnull
    public AttributeModifier modifier(@Nonnull UUID id, @Nonnull String name, double amount) {
        return new AttributeModifier(id, name, amount, this.id);
    }
}
