package pers.roinflam.kuvalich.mixin.logic.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

/**
 * 玩家换维度的两条路都要发：传送门、末地门走 changeDimension，传送指令和别的模组的跨维度传送走 teleportTo。
 * 漏了后一条，开着军械库被传走时光标上的东西会掉在原来的维度。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTravelMixin {

    // Forge 在开头、置 isChangingDimension 之前发，取消返回 null
    @Inject(method = "changeDimension(Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/world/entity/Entity;",
            at = @At("HEAD"), cancellable = true)
    private void kuvalich$travel(ServerLevel destination, CallbackInfoReturnable<Entity> cir) {
        if (InteractEvents.travelCanceled((ServerPlayer) (Object) this, destination)) {
            cir.setReturnValue(null);
        }
    }

    // 跨维度分支的第一句是 serverLevel()，同维度那支不调它。Forge 在同一个位置发（已经 setCamera、stopRiding 过）
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;serverLevel()Lnet/minecraft/server/level/ServerLevel;",
                    ordinal = 0),
            cancellable = true)
    private void kuvalich$teleport(ServerLevel destination, double x, double y, double z, float yRot, float xRot,
                                   CallbackInfo ci) {
        if (InteractEvents.travelCanceled((ServerPlayer) (Object) this, destination)) {
            ci.cancel();
        }
    }
}
