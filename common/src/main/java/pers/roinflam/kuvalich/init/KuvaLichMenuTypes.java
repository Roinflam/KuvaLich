package pers.roinflam.kuvalich.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import pers.roinflam.kuvalich.platform.PlatformRegistry;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.world.inventory.*;

import java.util.function.Supplier;

/**
 * MenuType注册器（1.20.1新系统）
 * MenuType Registry (1.20.1 new system)
 *
 * 替代1.12.2的IGuiHandler
 * Replaces 1.12.2's IGuiHandler
 */
public class KuvaLichMenuTypes {

    private static <T extends AbstractContainerMenu> Supplier<MenuType<T>> register(
            String name, PlatformRegistry.PosMenuFactory<T> factory) {
        return Services.registry().register(Registries.MENU, name, () -> Services.registry().menuType(factory));
    }

    public static void init() {
    }

    /**
     * 灭骸之扉菜单
     * Requiem Gate Menu
     */
    public static final Supplier<MenuType<RequiemGateMenu>> REQUIEM_GATE = register("requiem_gate",
            (windowId, inv, pos) -> new RequiemGateMenu(windowId, inv, inv.player.level(), pos));

    /**
     * 安魂之铸菜单
     * Requiem Recast Menu
     */
    public static final Supplier<MenuType<RequiemRecastMenu>> REQUIEM_RECAST = register("requiem_recast",
            (windowId, inv, pos) -> new RequiemRecastMenu(windowId, inv, inv.player.level(), pos));

    /**
     * 安魂之融菜单
     * Requiem Evolve Menu
     */
    public static final Supplier<MenuType<RequiemEvolveMenu>> REQUIEM_EVOLVE = register("requiem_evolve",
            (windowId, inv, pos) -> new RequiemEvolveMenu(windowId, inv, inv.player.level(), pos));

    /**
     * 武器军械库菜单
     * Weapon Table Menu
     */
    public static final Supplier<MenuType<RequiemWeaponTableMenu>> REQUIEM_WEAPON_TABLE = register("requiem_weapon_table",
            (windowId, inv, pos) -> new RequiemWeaponTableMenu(windowId, inv, inv.player.level(), pos));

    /**
     * 战甲军械库菜单
     * Warframe Table Menu
     */
    public static final Supplier<MenuType<RequiemWarframeTableMenu>> REQUIEM_WARFRAME_TABLE = register("requiem_warframe_table",
            (windowId, inv, pos) -> new RequiemWarframeTableMenu(windowId, inv, inv.player.level(), pos));
}