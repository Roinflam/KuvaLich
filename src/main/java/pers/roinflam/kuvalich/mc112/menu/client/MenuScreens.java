package pers.roinflam.kuvalich.mc112.menu.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112.menu.KuvaGuiHandler;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.20.1 MenuScreens 的同名替身：菜单类型对应哪个界面。服务端开界面后客户端按编号找到这里，
 * 照同一个坐标在客户端建一份容器，再建界面，标题是 {@link MenuType#titleKey()}。只从客户端入口引用。
 */
public final class MenuScreens {

    private static final Map<MenuType<?>, ScreenConstructor<?, ?>> SCREENS = new ConcurrentHashMap<>();

    private MenuScreens() {
    }

    @FunctionalInterface
    public interface ScreenConstructor<M extends Container, U extends GuiScreen> {
        U create(M menu, InventoryPlayer inventory, Component title);
    }

    public static <M extends Container, U extends GuiScreen> void register(MenuType<? extends M> type,
                                                                         ScreenConstructor<M, U> factory) {
        if (SCREENS.putIfAbsent(type, factory) != null) {
            throw new IllegalStateException("界面登记了两次：" + type);
        }
        KuvaGuiHandler.setClientScreens(MenuScreens::create);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static GuiScreen create(MenuType<?> type, EntityPlayer player, BlockPos pos) {
        ScreenConstructor<Container, GuiScreen> factory = (ScreenConstructor<Container, GuiScreen>) SCREENS.get(type);
        if (factory == null) {
            LogUtil.warn("菜单类型没有登记界面：" + type);
            return null;
        }
        Container menu = type.create(0, player.inventory, pos);
        return factory.create(menu, player.inventory, Component.translatable(type.titleKey()));
    }
}
