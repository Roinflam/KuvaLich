package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.core.Registry;
import pers.roinflam.kuvalich.mc112.registry.SimpleParticleType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.entity.EntityLiving;
import net.minecraft.inventory.Container;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import pers.roinflam.kuvalich.mc112.registry.DeferredRegister;
import pers.roinflam.kuvalich.forge.item.ForgeKuva;
import pers.roinflam.kuvalich.forge.item.ForgeRivenSliver;
import pers.roinflam.kuvalich.platform.PlatformRegistry;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 每个注册表第一次用到时建一个 {@link DeferredRegister}，返回它给的 {@code RegistryObject}。
 * 主类在全部内容声明完后调 {@link #attach}；挂上之后再声明抛异常，免得晚声明的内容静默进不了注册表。
 */
public final class ForgePlatformRegistry implements PlatformRegistry {

    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();
    private boolean attached;

    public static void attach(EventBus modEventBus) {
        ((ForgePlatformRegistry) Services.registry()).attachAll(modEventBus);
    }

    private synchronized void attachAll(EventBus modEventBus) {
        if (attached) {
            throw new IllegalStateException("注册器已经挂到模组总线上了");
        }
        attached = true;
        for (DeferredRegister<?> register : registers.values()) {
            register.register(modEventBus);
        }
    }

    @Override
    public synchronized <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String path,
                                                              Supplier<T> factory) {
        if (attached) {
            throw new IllegalStateException("注册器已经挂上模组总线，不能再声明 " + registry.location() + " / " + path);
        }
        @SuppressWarnings("unchecked")
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, Reference.MOD_ID));
        return register.register(path, factory);
    }

    @Override
    public <T extends Container> MenuType<T> menuType(PosMenuFactory<T> factory) {
        return IForgeMenuType.create((windowId, inv, data) -> factory.create(windowId, inv, data.readBlockPos()));
    }

    @Override
    public Item spawnEgg(Supplier<? extends EntityType<? extends EntityLiving>> type, int backgroundColor, int highlightColor,
                         Item.Properties properties) {
        return new ForgeSpawnEggItem(type, backgroundColor, highlightColor, properties);
    }

    @Override
    public CreativeTabs.Builder creativeTab() {
        return CreativeTabs.builder();
    }

    @Override
    public SimpleParticleType simpleParticle(boolean overrideLimiter) {
        return new SimpleParticleType(overrideLimiter);
    }

    @Override
    public Item geoItem(GeoItem kind, Item.Properties properties) {
        return switch (kind) {
            case KUVA -> new ForgeKuva(properties);
            case RIVEN_SLIVER -> new ForgeRivenSliver(properties);
        };
    }
}
