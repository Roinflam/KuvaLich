package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;
import pers.roinflam.kuvalich.platform.PlatformMenus;

public final class ForgePlatformMenus implements PlatformMenus {

    @Override
    public void open(EntityPlayerMP player, MenuProvider provider, BlockPos pos) {
        NetworkHooks.openScreen(player, provider, pos);
    }
}
