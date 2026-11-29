package pers.roinflam.kuvalich.mixin.logic.world;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

/**
 * 玩家换维度。传送门、末地门、传送指令和别的模组的跨维度 teleportTo 在 1.21.1 都走 changeDimension，挂这一处就够；
 * 漏了的话开着军械库被传走时光标上的东西会掉在原来的维度。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTravelMixin {

    // 同 NeoForge：方法开头发，同一维度里的传送（末地折跃门）也发，取消返回 null
    @Inject(method = "changeDimension(Lnet/minecraft/world/level/portal/DimensionTransition;)Lnet/minecraft/world/entity/Entity;",
            at = @At("HEAD"), cancellable = true)
    private void kuvalich$travel(DimensionTransition transition, CallbackInfoReturnable<Entity> cir) {
        if (InteractEvents.travelCanceled((ServerPlayer) (Object) this, transition.newLevel())) {
            cir.setReturnValue(null);
        }
    }
}
