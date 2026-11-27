package pers.roinflam.kuvalich.mixin.client.world;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 重生、换维度后本地玩家换了对象（Forge 的 ClientPlayerNetworkEvent.Clone）。Forge 发在 {@code handleRespawn} 里
 * 新玩家建好、拷完旧玩家的数据之后，{@code ClientLevel#addPlayer} 之前；原版这个方法里只有这一处 {@code addPlayer}。
 */
@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListenerRespawn {

    @Inject(method = "handleRespawn",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;addPlayer(ILnet/minecraft/client/player/AbstractClientPlayer;)V"))
    private void kuvalich$playerReplaced(ClientboundRespawnPacket packet, CallbackInfo ci) {
        FabricClientEvents.onRespawnPlayerReplaced();
    }
}
