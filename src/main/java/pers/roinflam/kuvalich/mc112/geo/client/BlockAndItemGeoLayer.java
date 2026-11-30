package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;

import javax.annotation.Nullable;
import java.util.function.BiFunction;

/**
 * 1.20.1 GeckoLib 4 {@code BlockAndItemGeoLayer}：在某根骨骼处画一个物品或方块。
 * <p>1.12.2：物品和方块用原版的即时画法，当场把骨骼处的矩阵推进 GL 画掉，不进缓冲；
 * 视角类型是 {@link ItemCameraTransforms.TransformType}（1.20.1 的 {@code ItemDisplayContext}）。</p>
 */
public class BlockAndItemGeoLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {

    protected final BiFunction<GeoBone, T, ItemStack> stackForBone;
    protected final BiFunction<GeoBone, T, IBlockState> blockForBone;

    public BlockAndItemGeoLayer(GeoRenderer<T> renderer) {
        this(renderer, (bone, animatable) -> null, (bone, animatable) -> null);
    }

    public BlockAndItemGeoLayer(GeoRenderer<T> renderer, BiFunction<GeoBone, T, ItemStack> stackForBone,
                                BiFunction<GeoBone, T, IBlockState> blockForBone) {
        super(renderer);
        this.stackForBone = stackForBone;
        this.blockForBone = blockForBone;
    }

    @Nullable
    protected ItemStack getStackForBone(GeoBone bone, T animatable) {
        return this.stackForBone.apply(bone, animatable);
    }

    @Nullable
    protected IBlockState getBlockForBone(GeoBone bone, T animatable) {
        return this.blockForBone.apply(bone, animatable);
    }

    protected ItemCameraTransforms.TransformType getTransformTypeForStack(GeoBone bone, ItemStack stack, T animatable) {
        return ItemCameraTransforms.TransformType.NONE;
    }

    @Override
    public void renderForBone(PoseStack poseStack, T animatable, GeoBone bone, RenderType renderType,
                              MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                              int packedLight, int packedOverlay) {
        ItemStack stack = getStackForBone(bone, animatable);
        IBlockState blockState = getBlockForBone(bone, animatable);
        if (stack == null && blockState == null) {
            return;
        }
        poseStack.pushPose();
        RenderUtils.translateAndRotateMatrixForBone(poseStack, bone);
        if (stack != null) {
            renderStackForBone(poseStack, bone, stack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
        }
        if (blockState != null) {
            renderBlockForBone(poseStack, bone, blockState, animatable, bufferSource, partialTick, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    protected void renderStackForBone(PoseStack poseStack, GeoBone bone, ItemStack stack, T animatable,
                                      MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
        renderItem(poseStack, stack, getTransformTypeForStack(bone, stack, animatable),
                animatable instanceof EntityLivingBase ? (EntityLivingBase) animatable : null, packedLight);
    }

    protected void renderBlockForBone(PoseStack poseStack, GeoBone bone, IBlockState state, T animatable,
                                      MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(-0.25f, -0.25f, -0.25f);
        poseStack.scale(0.5f, 0.5f, 0.5f);
        PoseStack.glPush(poseStack.last().pose());
        try {
            Minecraft mc = Minecraft.getMinecraft();
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            mc.getBlockRendererDispatcher().renderBlockBrightness(state, 1.0F);
        } finally {
            PoseStack.glPop();
            poseStack.popPose();
        }
    }

    /**
     * 在 {@code poseStack} 当前的位置当场画一个物品（顶替 1.20.1 {@code ItemRenderer.renderStatic}）。
     * 光照取 {@code packedLight}，画完把光照贴图坐标还原。
     */
    public static void renderItem(PoseStack poseStack, ItemStack stack, ItemCameraTransforms.TransformType transformType,
                                  @Nullable EntityLivingBase holder, int packedLight) {
        Minecraft mc = Minecraft.getMinecraft();
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        PoseStack.glPush(poseStack.last().pose());
        try {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, packedLight & 0xFFFF, packedLight >> 16 & 0xFFFF);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableRescaleNormal();
            if (holder != null) {
                mc.getItemRenderer().renderItemSide(holder, stack, transformType, false);
            } else {
                mc.getRenderItem().renderItem(stack, transformType);
            }
        } finally {
            GlStateManager.disableRescaleNormal();
            PoseStack.glPop();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
        }
    }
}
