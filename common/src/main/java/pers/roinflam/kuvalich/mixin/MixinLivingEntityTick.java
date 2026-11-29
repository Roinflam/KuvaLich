package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;

/**
 * 生物 tick 开头发 {@link EntityTickEvent.Pre}，两端共用。Mojmap 名，由 Mixin 重映射
 * <p>
 * 1.20.1 Forge 的 LivingTickEvent 就发在 {@code LivingEntity.tick()} 第一行，只对生物；NeoForge 1.21.1 的
 * EntityTickEvent.Pre 挪到了世界的实体循环里、对所有实体发，玩家的还排到了玩家 tick 之前。照旧位置自己发，
 * 所以 NeoForge 那边的 EntityTickEvent 不能再转发进来，否则一 tick 发两次。取消则整个 tick 跳过，同 Forge。
 * </p>
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityTick {

    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$livingTick(CallbackInfo ci) {
        if (KuvaBus.post(new EntityTickEvent.Pre((LivingEntity) (Object) this)).isCanceled()) {
            ci.cancel();
        }
    }
}
