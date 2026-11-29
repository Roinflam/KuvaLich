package pers.roinflam.kuvalich.mixin.client.world;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 重生、换维度后本地玩家换了对象（NeoForge 的 ClientPlayerNetworkEvent.Clone）。NeoForge 发在 {@code handleRespawn} 里
 * 新玩家建好、拷完旧玩家的数据之后，{@code ClientLevel#addEntity} 之前；原版这个方法里只有这一处 {@code addEntity}。
 */
@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListenerRespawn {

    @Inject(method = "handleRespawn",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;addEntity(Lnet/minecraft/world/entity/Entity;)V"))
    private void kuvalich$playerReplaced(ClientboundRespawnPacket packet, CallbackInfo ci) {
        FabricClientEvents.onRespawnPlayerReplaced();
    }
}
