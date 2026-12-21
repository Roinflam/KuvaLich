package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import pers.roinflam.kuvalich.compat.tacz.client.SobekDisplay;

@Mixin(value = EntityBulletRenderer.class, remap = false)
public abstract class MixinSobekDisplay {
    // TaCZ 的具体弹体重载保留原名。首帧尚在镜头内时不画，避免发光模型穿过近裁面。
    @WrapMethod(method = "render(Lcom/tacz/guns/entity/EntityKineticBullet;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    private void kuvalich$launch(EntityKineticBullet bullet, float yaw, float partial, PoseStack pose,
                                  MultiBufferSource buffer, int light, Operation<Void> original) {
        if (!SobekDisplay.local(bullet)) {
            original.call(bullet, yaw, partial, pose, buffer, light);
            return;
        }
        Vec3 delta = SobekDisplay.offset(bullet.getPosition(partial));
        if (delta == null) return;
        pose.pushPose();
        try {
            pose.translate(delta.x, delta.y, delta.z);
            original.call(bullet, yaw, partial, pose, buffer, light);
        } finally {
            pose.popPose();
        }
    }
}
