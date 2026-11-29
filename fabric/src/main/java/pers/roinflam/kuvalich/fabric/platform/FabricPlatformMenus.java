package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.platform.PlatformMenus;

/** 开屏数据只给一个坐标，和 {@code FabricPlatformRegistry#menuType} 登记的编解码一一对应。 */
public final class FabricPlatformMenus implements PlatformMenus {

    @Override
    public void open(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        BlockPos at = pos.immutable();
        player.openMenu(new ExtendedScreenHandlerFactory<BlockPos>() {
            @Override
            public BlockPos getScreenOpeningData(ServerPlayer target) {
                return at;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Nullable
            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory inventory, Player opener) {
                return provider.createMenu(windowId, inventory, opener);
            }
        });
    }
}
