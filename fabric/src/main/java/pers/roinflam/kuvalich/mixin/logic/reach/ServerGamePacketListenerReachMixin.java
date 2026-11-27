package pers.roinflam.kuvalich.mixin.logic.reach;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;

/**
 * 服务端对交互距离的校验，原版写死 6 格，Forge 都换成了按属性算。不放宽的话够得更远的方块、实体会被服务端拦回去。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerReachMixin {

    @Shadow
    public ServerPlayer player;

    // 眼睛到方块中心的距离平方和 MAX_INTERACTION_DISTANCE 比，方法里只读这一次
    @ModifyExpressionValue(method = "handleUseItemOn",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
    private double kuvalich$useItemOnReach(double limitSquared) {
        return FabricAttributes.widenSquared(limitSquared, FabricAttributes.serverBlockExtra(player));
    }

    // 后面还有一道脚下到方块中心 8 格（平方 64）的判定，Forge 整条删了；这里跟着同样放宽，默认值下不变
    @ModifyExpressionValue(method = "handleUseItemOn", at = @At(value = "CONSTANT", args = "doubleValue=64.0"))
    private double kuvalich$useItemOnFeetReach(double limitSquared) {
        return FabricAttributes.widenSquared(limitSquared, FabricAttributes.serverBlockExtra(player));
    }

    // 目标碰撞箱到眼睛的距离平方，同样只读一次 MAX_INTERACTION_DISTANCE；攻击和右键实体都走这里
    @ModifyExpressionValue(method = "handleInteract",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
    private double kuvalich$interactReach(double limitSquared) {
        return FabricAttributes.widenSquared(limitSquared, FabricAttributes.serverEntityExtra(player));
    }
}
