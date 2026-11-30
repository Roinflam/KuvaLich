package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.KuvaLich;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.platform.PlatformMenus;

// 1.12.2：经 mc112.menu.KuvaGuiHandler 开，界面编号是菜单类型的整数编号。FML 会先关掉玩家开着的界面
public final class ForgePlatformMenus implements PlatformMenus {

    @Override
    public void open(EntityPlayerMP player, MenuType<?> type, BlockPos pos) {
        player.openGui(KuvaLich.instance, type.getId(), player.world, pos.getX(), pos.getY(), pos.getZ());
    }
}
