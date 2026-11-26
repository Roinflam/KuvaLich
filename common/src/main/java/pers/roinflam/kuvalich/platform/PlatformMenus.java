package pers.roinflam.kuvalich.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;

/** 开本模组的菜单，客户端那边按 {@link PlatformRegistry#menuType} 的工厂拿到同一个坐标。 */
public interface PlatformMenus {

    void open(ServerPlayer player, MenuProvider provider, BlockPos pos);
}
