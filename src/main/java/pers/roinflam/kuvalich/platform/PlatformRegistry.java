package pers.roinflam.kuvalich.platform;

import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraftforge.fml.common.registry.EntityEntry;
import pers.roinflam.kuvalich.mc112.registry.CreativeModeTab;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112.registry.Registries;
import pers.roinflam.kuvalich.mc112.registry.SimpleParticleType;

import java.util.function.Supplier;

/**
 * 游戏内容的注册，和几样要由平台造的注册对象。
 * <p>
 * 先声明、等注册事件再真正建对象，注册阶段结束前 {@code get()} 会抛异常，声明时不要去取值。
 * 同一注册表内的先后就是调 {@link #register} 的先后（声音、粒子、菜单的编号会进网络包，别打乱）。
 * 1.12.2：菜单、粒子、创造栏没有注册表，在 {@code attach} 时按声明顺序当场建好。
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
    <R, T extends R> Supplier<T> register(Registries.Key<R> registry, String path, Supplier<T> factory);

    /** 打开时额外带一个方块坐标的菜单类型（本模组 5 个界面都是这样）。打开走 {@link PlatformMenus#open}。 */
    <T extends Container> MenuType<T> menuType(PosMenuFactory<T> factory);

    /** 刷怪蛋。实体按供应器取：物品先于实体建出来。1.12.2：底色、斑点色由客户端的物品着色取 {@code getColor}。 */
    Item spawnEgg(Supplier<? extends EntityEntry> type, int backgroundColor, int highlightColor);

    CreativeModeTab.Builder creativeTab();

    SimpleParticleType simpleParticle(boolean overrideLimiter);

    /** 两个 GeckoLib 物品：物品渲染的接法跟加载器走，由平台建各自的子类。 */
    Item geoItem(GeoItem kind);

    enum GeoItem {
        KUVA,
        RIVEN_SLIVER
    }

    @FunctionalInterface
    interface PosMenuFactory<T extends Container> extends MenuType.Factory<T> {
    }
}
