package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.client.mercy.MercyCamera;

/**
 * 处决机位。目标是原版方法，写 MCP 名、不带 remap = false，由 refmap 换成 SRG。
 *
 * <p>1.12.2 的镜头不是对象，{@code orientCamera} 直接往 GL 视图矩阵里乘：开头记下矩阵（受伤、走路晃动已经乘进去了），
 * 末尾把平移换成机位。朝向不在这里换，在它中间发的 CameraSetup 里由 {@link MercyCamera} 换，震动、滚转也是那时叠上去的，
 * 所以末尾只动平移、保留转角度那一截，晃动不会被冲掉。</p>
 *
 * <p>放在可以落空的那份配置里：OptiFine 之类改了这个方法时打不上，处决镜头只转不移，不崩。</p>
 */
@Mixin(EntityRenderer.class)
public abstract class MixinCameraMercy {

    @Inject(method = "orientCamera", at = @At("HEAD"), require = 0)
    private void kuvalich$mercyViewBegin(float partialTicks, CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinCameraMercy.mercyViewBegin");
        }
        MercyCamera.orientBegin();
    }

    @Inject(method = "orientCamera", at = @At("TAIL"), require = 0)
    private void kuvalich$mercyShot(float partialTicks, CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinCameraMercy.mercyShot");
        }
        MercyCamera.orientEnd();
    }
}
