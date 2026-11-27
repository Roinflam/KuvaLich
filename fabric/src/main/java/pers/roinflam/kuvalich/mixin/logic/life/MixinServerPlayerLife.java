// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的玩家事件接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.fabric.event.logic.FabricLogicEvents;

/** {@code ServerPlayer} 上的死亡、换维度。 */
@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayerLife {

    /*
     * ServerPlayer.die 不调 super；Forge 在 gameEvent(ENTITY_DIE) 之后发（偏移 4），这时背包还没掉，
     * 死前关军械库的监听靠这一点。取消看五档跑完后的状态。
     */
    @Inject(method = "die",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;gameEvent(Lnet/minecraft/world/level/gameevent/GameEvent;)V",
                    ordinal = 0, shift = At.Shift.AFTER),
            cancellable = true)
    private void kuvalich$serverPlayerDeath(DamageSource source, CallbackInfo ci) {
        if (KuvaBus.post(new LivingDeathEvent((ServerPlayer) (Object) this, source)).isCanceled()) {
            ci.cancel();
        }
    }

    /*
     * changeDimension 和跨世界 teleportTo 两处都调它，TAIL 都盖住。比 Forge 早一小段（Forge 在发完效果包之后），
     * 这时玩家已在新世界；现有监听只清内存表、结束遭遇，不受影响。
     */
    @Inject(method = "triggerDimensionChangeTriggers", at = @At("TAIL"))
    private void kuvalich$changedDimension(ServerLevel origin, CallbackInfo ci) {
        FabricLogicEvents.changedDimension((ServerPlayer) (Object) this, origin);
    }
}
