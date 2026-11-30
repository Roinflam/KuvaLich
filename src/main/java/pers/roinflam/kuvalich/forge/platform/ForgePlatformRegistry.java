package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.registries.IForgeRegistryEntry;
import pers.roinflam.kuvalich.forge.item.ForgeKuva;
import pers.roinflam.kuvalich.forge.item.ForgeRivenSliver;
import pers.roinflam.kuvalich.mc112.registry.CreativeModeTab;
import pers.roinflam.kuvalich.mc112.registry.DeferredRegister;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112.registry.Registries;
import pers.roinflam.kuvalich.mc112.registry.SimpleParticleType;
import pers.roinflam.kuvalich.platform.PlatformRegistry;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ForgePlatformRegistry implements PlatformRegistry {

    private final Map<Class<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();
    private final List<Eager<?>> eager = new ArrayList<>();
    private boolean attached;

    /** 主类在 preInit 里调；菜单、粒子、创造栏当场建好，其余等 Forge 的注册事件。 */
    public static void attach(EventBus bus) {
        ((ForgePlatformRegistry) Services.registry()).attachAll(bus);
    }

    private synchronized void attachAll(EventBus bus) {
        if (attached) {
            throw new IllegalStateException("注册器已经挂上总线了");
        }
        attached = true;
        for (DeferredRegister<?> register : registers.values()) {
            register.register(bus);
        }
        for (Eager<?> e : eager) {
            e.build();
        }
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public synchronized <R, T extends R> Supplier<T> register(Registries.Key<R> registry, String path,
                                                              Supplier<T> factory) {
        if (attached) {
            throw new IllegalStateException("注册器已经挂上总线，不能再声明 " + registry.name() + " / " + path);
        }
        ResourceLocation id = new ResourceLocation(Reference.MOD_ID, path);
        Class<? extends IForgeRegistryEntry<?>> type = registry.forgeType();
        if (type == null) {
            Eager<T> e = new Eager<>(id, factory);
            eager.add(e);
            return e;
        }
        DeferredRegister register = registers.computeIfAbsent(type,
                key -> DeferredRegister.create((Class) key, Reference.MOD_ID));
        return (Supplier<T>) register.register(path, (Supplier) factory);
    }

    @Override
    public <T extends Container> MenuType<T> menuType(PosMenuFactory<T> factory) {
        return new MenuType<>(factory);
    }

    @Override
    public Item spawnEgg(Supplier<? extends EntityEntry> type, int backgroundColor, int highlightColor) {
        return new KuvaSpawnEggItem(type, backgroundColor, highlightColor);
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public SimpleParticleType simpleParticle(boolean overrideLimiter) {
        return new SimpleParticleType(overrideLimiter);
    }

    @Override
    public Item geoItem(GeoItem kind) {
        switch (kind) {
            case KUVA:
                return new ForgeKuva();
            case RIVEN_SLIVER:
                return new ForgeRivenSliver();
            default:
                throw new IllegalArgumentException(String.valueOf(kind));
        }
    }

    // 没有 Forge 注册表的几样：按声明顺序建，菜单和粒子顺手记上自己的名字
    private static final class Eager<T> implements Supplier<T> {
        private final ResourceLocation id;
        private final Supplier<T> factory;
        private volatile T value;

        Eager(ResourceLocation id, Supplier<T> factory) {
            this.id = id;
            this.factory = factory;
        }

        void build() {
            T v = factory.get();
            if (v instanceof MenuType) {
                ((MenuType<?>) v).setName(id);
            } else if (v instanceof SimpleParticleType) {
                ((SimpleParticleType) v).setId(id);
            }
            value = v;
        }

        @Override
        public T get() {
            T v = value;
            if (v == null) {
                throw new IllegalStateException("还没建：" + id);
            }
            return v;
        }
    }
}
