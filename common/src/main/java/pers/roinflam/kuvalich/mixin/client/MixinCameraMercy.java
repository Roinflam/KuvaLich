package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.mercy.MercyCamera;

/**
 * 处决时接管相机。目标是原版类，写 Mojmap 名，不带 remap = false。
 *
 * <p>在 {@code Camera#setup} 末尾把位置和朝向整个换成处决机位：原版第三人称那段（往后拉、防穿墙）已经跑完，
 * 这里直接覆盖，渲染用的视图矩阵、视锥剔除、声音监听位置都跟着走。只换主相机，别的模组自建的相机不碰。
 * {@code setPosition} 有 (double, double, double) 和 (Vec3) 两个重载，这里用前一个，描述符写全。</p>
 *
 * <p>滚转（构图和晃动）由相机角度事件写进 {@code rotation}，两参 {@code setRotation} 会把它冲掉。三参版只有 NeoForge
 * 补了，原版（Fabric）没有，这个 mixin 两端共用不能 shadow 它；所以换朝向前先从旧四元数里拆出滚转那一截，换完再乘回去。
 * 原版没有滚转时拆出来是单位四元数，等于什么都不做。</p>
 */
@Mixin(Camera.class)
public abstract class MixinCameraMercy {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            at = @At("HEAD"))
    private void kuvalich$mercySetupBegin(BlockGetter level, Entity entity, boolean detached, boolean mirrored,
                                          float partialTick, CallbackInfo ci) {
        MercyCamera.cameraSetupBegin();
    }

    @Inject(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            at = @At("TAIL"))
    private void kuvalich$mercyShot(BlockGetter level, Entity entity, boolean detached, boolean mirrored,
                                    float partialTick, CallbackInfo ci) {
        MercyCamera.cameraSetupEnd();
        Camera self = (Camera) (Object) this;
        if (MercyCamera.override(self)) {
            Quaternionf roll = new Quaternionf()
                    .rotationYXZ(Mth.PI - self.getYRot() * Mth.DEG_TO_RAD, -self.getXRot() * Mth.DEG_TO_RAD, 0.0F)
                    .conjugate()
                    .mul(self.rotation());
            // NeoForge 的角度事件已经在 setup 里跑过，它加的晃动要补回来（Fabric 这里两个值都是 0）
            this.setRotation(MercyCamera.yaw() + MercyCamera.setupShakeYaw(),
                    MercyCamera.pitch() + MercyCamera.setupShakePitch());
            if (Math.abs(roll.z) > 1.0E-6F) {
                Quaternionf q = self.rotation().mul(roll);
                self.getLookVector().set(0.0F, 0.0F, -1.0F).rotate(q);
                self.getUpVector().set(0.0F, 1.0F, 0.0F).rotate(q);
                self.getLeftVector().set(-1.0F, 0.0F, 0.0F).rotate(q);
            }
            this.setPosition(MercyCamera.x(), MercyCamera.y(), MercyCamera.z());
        }
    }
}
