package pers.roinflam.kuvalich.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * 游戏内容的注册，和几样要由平台造的注册对象。
 * <p>
 * Forge 只能先声明、等注册事件再真正建对象（返回的是 {@code RegistryObject}，注册事件之前 {@code get()} 会抛异常）；
 * Fabric 当场注册。所以返回值只保证「注册阶段结束后可用」，声明时不要去取值。
 * 同一注册表内的先后就是调 {@link #register} 的先后（声音、粒子的原始 id 会进网络包，别打乱）。
 * </p>
 */
public interface PlatformRegistry {

    /**
     * 声明一项内容。
     *
     * @param registry 注册表键，如 {@code Registries.BLOCK}
     * @param path     本模组命名空间下的路径
     * @param factory  建对象的方法，由平台在注册时调一次
     */
    <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String path, Supplier<T> factory);

    /** 打开时额外带一个方块坐标的菜单类型（本模组 5 个界面都是这样）。打开走 {@link PlatformMenus#open}。 */
    <T extends AbstractContainerMenu> MenuType<T> menuType(PosMenuFactory<T> factory);

    /** 刷怪蛋。实体类型按供应器取：Forge 上物品可能先于实体建出来。 */
    Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, int backgroundColor, int highlightColor,
                  Item.Properties properties);

    /** 不分行列的创造栏构造器（原版的要给行列，加载器各自排位）。 */
    CreativeModeTab.Builder creativeTab();

    /** 原版的构造器不公开。 */
    SimpleParticleType simpleParticle(boolean overrideLimiter);

    /** 两个 GeckoLib 物品：物品渲染的接法两个加载器不一样，由平台建各自的子类。 */
    Item geoItem(GeoItem kind, Item.Properties properties);

    enum GeoItem {
        KUVA,
        RIVEN_SLIVER
    }

    @FunctionalInterface
    interface PosMenuFactory<T extends AbstractContainerMenu> {
        T create(int windowId, Inventory inventory, BlockPos pos);
    }
}
