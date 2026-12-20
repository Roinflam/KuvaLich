package pers.roinflam.kuvalich.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.renderer.MeleeParts;

@Mixin(ItemRenderer.class)
public abstract class MixinMeleeParts {
    private static final String RENDER_STATIC = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Z"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/level/Level;III)V";

    @Shadow
    private void renderModelLists(BakedModel model, ItemStack stack, int light, int overlay, PoseStack poses,
                                  VertexConsumer buffer) {
    }

    @Inject(method = RENDER_STATIC, at = @At("HEAD"))
    private void kuvalich$holdWeapon(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left,
                                  PoseStack poses, MultiBufferSource buffers, Level level, int light, int overlay,
                                  int seed, CallbackInfo ci) {
        MeleeParts.hold(entity);
    }

    @Inject(method = RENDER_STATIC, at = @At("RETURN"))
    private void kuvalich$releaseWeapon(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left,
                                     PoseStack poses, MultiBufferSource buffers, Level level, int light, int overlay,
                                     int seed, CallbackInfo ci) {
        MeleeParts.hold(null);
    }

    // 原版物品的显示变换仍在栈顶，分件共用主体的模型坐标。
    @Inject(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void kuvalich$drawParts(ItemStack stack, ItemDisplayContext context, boolean left, PoseStack poses,
                                     MultiBufferSource buffers, int light, int overlay, BakedModel model,
                                     CallbackInfo ci) {
        if (context == ItemDisplayContext.GUI || stack.isEmpty()) return;
        MeleeParts parts = MeleeParts.of(stack.getItem());
        if (parts == null) return;
        float amount = parts.amount(context);
        VertexConsumer buffer = ItemRenderer.getFoilBufferDirect(buffers, Sheets.translucentCullBlockSheet(),
                true, stack.hasFoil());
        for (int i = 0; i < parts.size(); i++) {
            BakedModel piece = parts.model(i);
            if (piece == null) continue;
            poses.pushPose();
            try {
                parts.transform(i, context, amount, poses);
                renderModelLists(piece, stack, light, overlay, poses, buffer);
            } finally {
                poses.popPose();
            }
        }
    }
}
