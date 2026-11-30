package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

// 1.12.2 没有粒子注册表，原版粒子是 EnumParticleTypes。本模组的粒子只在客户端直接构造，
// 这里只是给工厂登记用的身份对象，按注册名比较。
public final class SimpleParticleType {

    private final boolean overrideLimiter;
    @Nullable
    private ResourceLocation id;

    public SimpleParticleType(boolean overrideLimiter) {
        this.overrideLimiter = overrideLimiter;
    }

    public boolean getOverrideLimiter() {
        return overrideLimiter;
    }

    @Nonnull
    public SimpleParticleType getType() {
        return this;
    }

    @Nullable
    public ResourceLocation getId() {
        return id;
    }

    public void setId(@Nonnull ResourceLocation id) {
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("粒子类型已经有名字了：" + this.id);
        }
        this.id = id;
    }

    @Override
    public String toString() {
        return "SimpleParticleType{" + id + "}";
    }
}
