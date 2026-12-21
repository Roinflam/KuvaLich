package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.client.gui.WeaponIcons;

@Mixin(ItemRenderer.class)
public abstract class MixinItemGuiIcon {
    // 原版 ItemRenderer.render 的 Mojmap 描述符由 Loom 重映射。只替换界面里的模型，保留原版附魔光效。
    @ModifyVariable(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "IILnet/minecraft/client/resources/model/BakedModel;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private BakedModel kuvalich$inventoryIcon(BakedModel original, ItemStack stack, ItemDisplayContext context) {
        return context == ItemDisplayContext.GUI ? WeaponIcons.inventoryModel(stack, original) : original;
    }
}
