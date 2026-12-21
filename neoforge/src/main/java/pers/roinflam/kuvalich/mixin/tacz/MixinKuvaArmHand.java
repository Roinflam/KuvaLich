package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaArmExtension;

@Mixin(PlayerRenderer.class)
public abstract class MixinKuvaArmHand extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private MixinKuvaArmHand(EntityRendererProvider.Context context, PlayerModel<AbstractClientPlayer> model, float shadow) {
        super(context, model, shadow);
    }

    // 挂在原版画手臂的末尾：别的模组把手臂换掉或取消时，这里不会执行，也就不会多画一截。
    @Inject(method = "renderHand", at = @At("TAIL"), require = 0)
    private void kuvalich$extendArm(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                    ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        KuvaArmExtension.render(pose, buffer, light, player, arm, sleeve, arm == this.getModel().leftArm);
    }
}
