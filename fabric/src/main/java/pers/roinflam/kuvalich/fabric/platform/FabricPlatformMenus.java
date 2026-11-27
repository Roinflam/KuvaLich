package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.platform.PlatformMenus;

/** 额外数据只写一个坐标，和 {@code FabricPlatformRegistry#menuType} 那边读的一一对应。 */
public final class FabricPlatformMenus implements PlatformMenus {

    @Override
    public void open(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        BlockPos at = pos.immutable();
        player.openMenu(new ExtendedScreenHandlerFactory() {
            @Override
            public void writeScreenOpeningData(ServerPlayer target, FriendlyByteBuf buf) {
                buf.writeBlockPos(at);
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
