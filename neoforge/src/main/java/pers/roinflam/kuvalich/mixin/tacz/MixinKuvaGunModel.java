package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.model.functional.MuzzleFlashRender;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaRenderNesting;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = BedrockGunModel.class, remap = false)
public abstract class MixinKuvaGunModel {
    // 左侧光点和曳光共用副枪的变换路径，不能在 render 返回时切回主枪。
    @Unique
    private List<BedrockPart> kuvalich$leftMuzzle;

    @Inject(method = "cacheOtherPath", at = @At("RETURN"))
    private void kuvalich$prepareFlash(CallbackInfo ci) {
        BedrockGunModel model = (BedrockGunModel) (Object) this;
        BedrockPart node = model.getNode("kuva_left_muzzle");
        if (node == null) return;
        kuvalich$leftMuzzle = new ArrayList<>();
        for (; node != null; node = node.getParent()) kuvalich$leftMuzzle.add(0, node);
        MuzzleFlashRender flash = new MuzzleFlashRender(model);
        model.setFunctionalRenderer("muzzle_flash", part -> KuvaTwinInput.firedLeft() ? null : flash);
        model.setFunctionalRenderer("kuva_left_muzzle", part -> KuvaTwinInput.firedLeft() ? flash : null);
    }

    @Inject(method = "getMuzzleFlashPosPath", at = @At("HEAD"), cancellable = true)
    private void kuvalich$selectMuzzle(CallbackInfoReturnable<List<BedrockPart>> result) {
        if (kuvalich$leftMuzzle != null && KuvaTwinInput.firedLeft()) result.setReturnValue(kuvalich$leftMuzzle);
    }

    // 这里动过的姿态栈不还原：外层自己成对压栈出栈，render 之后缓存枪口位置时还要用同一套变换。
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;II)V", at = @At("HEAD"), require = 0)
    private void kuvalich$beforeRender(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type,
                                       int light, int overlay, CallbackInfo ci) {
        KuvaRenderNesting.gunEnter((BedrockGunModel) (Object) this, pose, stack, context);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;II)V", at = @At("RETURN"), require = 0)
    private void kuvalich$afterRender(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type,
                                      int light, int overlay, CallbackInfo ci) {
        KuvaRenderNesting.gunExit();
    }
}
