package pers.roinflam.kuvalich.mixin;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;

/** 原版两种传送都经过带相对坐标标志的重载，MCP 名，由 Mixin 重映射。 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinSlamTeleport {
    @Inject(method = "setPlayerLocation(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void kuvalich$cancelPlunge(CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinSlamTeleport.cancelPlunge");
        }
        // 不用 @Shadow：这里的字段引用由出包时的重混淆一起换成 SRG 名
        EntityPlayerMP player = ((NetHandlerPlayServer) (Object) this).player;
        if (player != null && MeleeSlam.active(player)) MeleeSlam.clear(player);
    }
}
