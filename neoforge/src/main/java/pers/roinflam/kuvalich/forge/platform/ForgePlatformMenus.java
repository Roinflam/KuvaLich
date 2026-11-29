package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;
import pers.roinflam.kuvalich.platform.PlatformMenus;

public final class ForgePlatformMenus implements PlatformMenus {

    @Override
    public void open(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        NetworkHooks.openScreen(player, provider, pos);
    }
}
