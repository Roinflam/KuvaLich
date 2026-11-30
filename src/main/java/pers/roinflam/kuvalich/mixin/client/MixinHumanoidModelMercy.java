package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.client.mercy.MercyPose;

/**
 * 处决时玩家模型的姿态。目标是原版类，写 MCP 名，由映射表换成 SRG 名。
 *
 * <p>注在 {@code setRotationAngles} 末尾，原版和别的模组摆完以后再覆盖。玩家模型在调完父类以后
 * 才复制袖子、裤腿、外套，所以皮肤外层会跟着这里的改动走。</p>
 *
 * <p>1.12.2：护甲模型也是 {@code ModelBiped}，画护甲时同样走这里，摆出来和身上一样（1.20.1 是从身体模型复制过去）。
 * 放在允许落空的那份配置里：没挂上时玩家不摆处决姿势，其余照常。</p>
 */
@Mixin(ModelBiped.class)
public abstract class MixinHumanoidModelMercy {

    @Inject(method = "setRotationAngles(FFFFFFLnet/minecraft/entity/Entity;)V", at = @At("TAIL"))
    private void kuvalich$mercyPose(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                                    float headPitch, float scaleFactor, Entity entity, CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinHumanoidModelMercy.mercyPose");
        }
        if (entity instanceof EntityLivingBase) {
            MercyPose.apply((ModelBiped) (Object) this, (EntityLivingBase) entity);
        }
    }
}
