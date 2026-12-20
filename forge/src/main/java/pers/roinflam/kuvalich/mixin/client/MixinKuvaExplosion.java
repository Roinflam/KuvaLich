package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.client.fx.script.KuvaEnergyFx;

@Mixin(Explosion.class)
public abstract class MixinKuvaExplosion {
    @Shadow @Final private Level level;

    // 原版方法与字段随映射重命名。只换已画过沙皇主爆的粒子，声音由独立的客户端事件处理。
    @ModifyVariable(method = "finalizeExplosion(Z)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private boolean kuvalich$drawSmoke(boolean particles) {
        return particles && !(level.isClientSide
                && KuvaEnergyFx.takeFlash(level, ((Explosion) (Object) this).getPosition()));
    }
}
