package pers.roinflam.kuvalich.mc112.menu;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nullable;

/**
 * 本模组的界面都经这里开：界面编号就是 {@link MenuType#getId()}，坐标是方块位置。
 * 服务端按编号建容器；客户端的界面由客户端入口经 {@link #setClientScreens} 接上（见 {@code mc112.menu.client.MenuScreens}），
 * 这个类本身不碰客户端类，专用服上照样加载。
 */
public final class KuvaGuiHandler implements IGuiHandler {

    @FunctionalInterface
    public interface ClientScreens {
        @Nullable
        Object create(MenuType<?> type, EntityPlayer player, BlockPos pos);
    }

    @Nullable
    private static volatile ClientScreens clientScreens;

    private KuvaGuiHandler() {
    }

    /** 主类 preInit 里调一次，两端都要登记。 */
    public static void register(Object mod) {
        NetworkRegistry.INSTANCE.registerGuiHandler(mod, new KuvaGuiHandler());
    }

    public static void setClientScreens(ClientScreens screens) {
        clientScreens = screens;
    }

    @Override
    @Nullable
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        MenuType<?> type = MenuType.byId(id);
        if (type == null) {
            LogUtil.error("没有编号为 " + id + " 的界面");
            return null;
        }
        return type.create(0, player.inventory, new BlockPos(x, y, z));
    }

    @Override
    @Nullable
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        MenuType<?> type = MenuType.byId(id);
        ClientScreens screens = clientScreens;
        if (type == null || screens == null) {
            LogUtil.error("客户端打不开编号为 " + id + " 的界面");
            return null;
        }
        return screens.create(type, player, new BlockPos(x, y, z));
    }
}
