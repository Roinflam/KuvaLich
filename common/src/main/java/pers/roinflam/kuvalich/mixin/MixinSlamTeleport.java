package pers.roinflam.kuvalich.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;

/** 原版两种传送都经过带相对坐标标志的重载，Mojmap 名由 Loom 重映射。 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinSlamTeleport {
    @Shadow public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void kuvalich$cancelPlunge(CallbackInfo ci) {
        if (player != null && MeleeSlam.active(player)) MeleeSlam.clear(player);
    }
}
