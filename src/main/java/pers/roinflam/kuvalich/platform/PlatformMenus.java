package pers.roinflam.kuvalich.platform;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112.registry.MenuType;

/**
 * 开本模组的菜单，两端按 {@link PlatformRegistry#menuType} 的工厂拿同一个坐标建容器。
 * 1.12.2：没有 MenuProvider，标题取 {@link MenuType#titleKey()}。
 */
public interface PlatformMenus {

    void open(EntityPlayerMP player, MenuType<?> type, BlockPos pos);
}
