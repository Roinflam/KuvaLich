// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的玩家事件接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.fabric.event.logic.FabricCrit;

/** {@code Player} 上的 tick 开头、死亡、暴击。tick 末尾和攻击开头不在这个类里。 */
@Mixin(Player.class)
public abstract class MixinPlayerLife {

    // 两端都发，客户端只有本地玩家走到
    @Inject(method = "tick", at = @At("HEAD"))
    private void kuvalich$playerTickPre(CallbackInfo ci) {
        KuvaBus.post(new PlayerTickEvent.Pre((Player) (Object) this));
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void kuvalich$playerDeath(DamageSource source, CallbackInfo ci) {
        if (KuvaBus.post(new LivingDeathEvent((Player) (Object) this, source)).isCanceled()) {
            ci.cancel();
        }
    }

    /*
     * 暴击布尔在槽 8、存两次：先存「蓄力满 + 下落 + 不在地上…」（偏移 250），再 && !isSprinting()（偏移 269）。
     * 第二次才是 Forge 发 CriticalHitEvent 时拿到的值，按槽号选。布尔原样返回（本模组的事件改不了结果），
     * 倍率经 @Share 交给下面换 1.5F 的处理器，嵌套出手互不串。
     */
    @ModifyVariable(method = "attack", at = @At(value = "STORE", ordinal = 1), index = 8)
    private boolean kuvalich$criticalHit(boolean vanillaCritical,
                                         @Local(argsOnly = true) Entity target,
                                         @Share("kuvalich$critMultiplier") LocalFloatRef multiplier) {
        multiplier.set(FabricCrit.criticalHit((Player) (Object) this, target, vanillaCritical,
                vanillaCritical ? 1.5F : 1.0F));
        return vanillaCritical;
    }

    // 方法里只有这一个 1.5F（偏移 277），只在暴击分支里读
    @ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "floatValue=1.5F"))
    private float kuvalich$criticalMultiplier(float vanilla,
                                              @Share("kuvalich$critMultiplier") LocalFloatRef multiplier) {
        return multiplier.get();
    }
}
