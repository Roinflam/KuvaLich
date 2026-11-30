package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Supplier;

public final class RegistryObject<T> implements Supplier<T> {

    private final ResourceLocation id;
    @Nullable
    private volatile T value;

    RegistryObject(@Nonnull ResourceLocation id) {
        this.id = id;
    }

    @Nonnull
    @Override
    public T get() {
        T v = value;
        if (v == null) {
            throw new IllegalStateException("注册项还没注册：" + id);
        }
        return v;
    }

    @Nonnull
    public ResourceLocation getId() {
        return id;
    }

    public boolean isPresent() {
        return value != null;
    }

    void set(@Nonnull T value) {
        this.value = value;
    }

    @Override
    public String toString() {
        return "RegistryObject{" + id + "}";
    }
}
