package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import pers.roinflam.kuvalich.item.Kuva;
import pers.roinflam.kuvalich.item.RivenSliver;
import pers.roinflam.kuvalich.platform.PlatformRegistry;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 当场建对象、当场写进原版注册表，声明的先后就是注册的先后。必须在主入口里声明完，注册表冻结后再注册原版会直接抛。
 */
public final class FabricPlatformRegistry implements PlatformRegistry {

    @Override
    public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String path,
                                                 Supplier<T> factory) {
        T value = Registry.register(lookup(registry), new ResourceLocation(Reference.MOD_ID, path), factory.get());
        return () -> value;
    }

    @SuppressWarnings("unchecked")
    private static <R> Registry<R> lookup(ResourceKey<? extends Registry<R>> key) {
        Registry<R> registry = (Registry<R>) BuiltInRegistries.REGISTRY.get(key.location());
        if (registry == null) {
            throw new IllegalArgumentException("不是内置注册表：" + key.location());
        }
        return registry;
    }

    // 打开时额外数据只有一个方块坐标，打开那边写进去的也必须正好是这一个
    @Override
    public <T extends AbstractContainerMenu> MenuType<T> menuType(PosMenuFactory<T> factory) {
        return new ExtendedScreenHandlerType<>((windowId, inv, buf) -> factory.create(windowId, inv, buf.readBlockPos()));
    }

    // 原版刷怪蛋构造时就要实体类型；实体在这之前已经注册（取供应器会先把实体那一类加载完）
    @Override
    public Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, int backgroundColor, int highlightColor,
                         Item.Properties properties) {
        return new SpawnEggItem(type.get(), backgroundColor, highlightColor, properties);
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return FabricItemGroup.builder();
    }

    @Override
    public SimpleParticleType simpleParticle(boolean overrideLimiter) {
        return FabricParticleTypes.simple(overrideLimiter);
    }

    // 先给不带渲染器的子类，物品照常注册、服务端照常能用；GeckoLib 的渲染器由客户端那边的 Fabric 子类换上
    @Override
    public Item geoItem(GeoItem kind, Item.Properties properties) {
        return switch (kind) {
            case KUVA -> new Kuva(properties) {
                private final Supplier<Object> renderProvider = software.bernie.geckolib.animatable.GeoItem.makeRenderer(this);

                @Override
                public void createRenderer(Consumer<Object> consumer) {
                }

                @Override
                public Supplier<Object> getRenderProvider() {
                    return renderProvider;
                }
            };
            case RIVEN_SLIVER -> new RivenSliver(properties) {
                private final Supplier<Object> renderProvider = software.bernie.geckolib.animatable.GeoItem.makeRenderer(this);

                @Override
                public void createRenderer(Consumer<Object> consumer) {
                }

                @Override
                public Supplier<Object> getRenderProvider() {
                    return renderProvider;
                }
            };
        };
    }
}
