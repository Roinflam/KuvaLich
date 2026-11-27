package pers.roinflam.kuvalich.mixin.logic.combat;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingEvent;

@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpMixin {

    // jumpFromGround 只有一个 return（偏移 74），Forge 的 onLivingJump 在它前面，起跳速度已经设好
    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void kuvalich$livingJump(CallbackInfo ci) {
        KuvaBus.post(new LivingEvent.LivingJumpEvent((LivingEntity) (Object) this));
    }
}
