package pers.roinflam.kuvalich.platform;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.MenuProvider;

/** 开本模组的菜单，客户端那边按 {@link PlatformRegistry#menuType} 的工厂拿到同一个坐标。 */
public interface PlatformMenus {

    void open(EntityPlayerMP player, MenuProvider provider, BlockPos pos);
}
