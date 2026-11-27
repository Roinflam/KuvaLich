package pers.roinflam.kuvalich.mixin.logic.reach;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeReachMixin {

    @Shadow
    @Final
    protected ServerPlayer player;

    // 挖掘开头的「too far」判定：眼睛到方块中心的距离平方和 MAX_INTERACTION_DISTANCE 比，方法里只这一处
    @ModifyExpressionValue(method = "handleBlockBreakAction",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
    private double kuvalich$breakReach(double limitSquared) {
        return FabricAttributes.widenSquared(limitSquared, FabricAttributes.serverBlockExtra(player));
    }
}
