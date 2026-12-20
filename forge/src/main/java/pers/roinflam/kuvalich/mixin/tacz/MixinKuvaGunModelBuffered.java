package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaRenderNesting;

// TaCZ 1.2.0 的物品渲染直接调这个最内层重载。只在有这个签名时由 TaczMixinPlugin 加载。
@Mixin(value = BedrockGunModel.class, remap = false)
public abstract class MixinKuvaGunModelBuffered {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("HEAD"))
    private void kuvalich$beforeRender(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type, int light, int overlay,
                                       float red, float green, float blue, float alpha, MultiBufferSource buffers, CallbackInfo ci) {
        KuvaRenderNesting.gunEnter((BedrockGunModel) (Object) this, pose, stack, context);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("RETURN"))
    private void kuvalich$afterRender(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type, int light, int overlay,
                                      float red, float green, float blue, float alpha, MultiBufferSource buffers, CallbackInfo ci) {
        KuvaRenderNesting.gunExit();
    }
}
