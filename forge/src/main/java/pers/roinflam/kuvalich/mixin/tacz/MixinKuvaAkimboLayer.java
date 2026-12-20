package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaAkimbo;

@Mixin(ItemInHandLayer.class)
public abstract class MixinKuvaAkimboLayer<T extends LivingEntity, M extends EntityModel<T> & ArmedModel> extends RenderLayer<T, M> {
    private MixinKuvaAkimboLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), require = 0)
    private void kuvalich$akimboBegin(PoseStack pose, MultiBufferSource buffer, int light, T entity, float limbSwing,
                                      float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch,
                                      CallbackInfo ci) {
        KuvaAkimbo.begin(entity);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("TAIL"), require = 0)
    private void kuvalich$akimboPartner(PoseStack pose, MultiBufferSource buffer, int light, T entity, float limbSwing,
                                        float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch,
                                        CallbackInfo ci) {
        KuvaAkimbo.finish(this.getParentModel(), entity, pose, buffer, light);
    }
}
