package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.geo.Color;
import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Matrix3f;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.math.Vector4f;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.OverlayTexture;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

/**
 * 1.20.1 GeckoLib 4 {@code GeoRenderer} 的同名替身：整条画法（逐骨骼摆矩阵、逐立方体出顶点、图层在每根骨骼上回调）
 * 照 4 搬到 {@code mc112.render} 的缓冲上，所以业务渲染器能照 4 的写法覆写 {@code renderRecursively}、
 * {@code renderCube}、{@code preRender} 这些，图层能用 {@code renderForBone} 在骨骼处画。
 * <p>顶点只攒进缓冲，实体 / 物品渲染器在这一帧画完后统一画掉。</p>
 */
public interface GeoRenderer<T extends GeoAnimatable> {

    GeoModel<T> getGeoModel();

    T getAnimatable();

    default ResourceLocation getTextureLocation(T animatable) {
        return getGeoModel().getTextureResource(animatable);
    }

    default List<GeoRenderLayer<T>> getRenderLayers() {
        return Collections.emptyList();
    }

    default RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource,
                                     float partialTick) {
        return getGeoModel().getRenderType(animatable, texture);
    }

    default Color getRenderColor(T animatable, float partialTick, int packedLight) {
        return Color.WHITE;
    }

    default int getPackedOverlay(T animatable, float u) {
        return OverlayTexture.NO_OVERLAY;
    }

    default int getPackedOverlay(T animatable, float u, float partialTick) {
        return getPackedOverlay(animatable, u);
    }

    default long getInstanceId(T animatable) {
        return animatable.hashCode();
    }

    default float getMotionAnimThreshold(T animatable) {
        return 0.015f;
    }

    default void defaultRender(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, @Nullable RenderType renderType,
                               @Nullable VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        poseStack.pushPose();
        Color renderColor = getRenderColor(animatable, partialTick, packedLight);
        float red = renderColor.getRedFloat();
        float green = renderColor.getGreenFloat();
        float blue = renderColor.getBlueFloat();
        float alpha = renderColor.getAlphaFloat();
        int packedOverlay = getPackedOverlay(animatable, 0, partialTick);
        BakedGeoModel model = getGeoModel().getBakedModel(getGeoModel().getModelResource(animatable));
        if (renderType == null) {
            renderType = getRenderType(animatable, getTextureLocation(animatable), bufferSource, partialTick);
        }
        if (buffer == null) {
            buffer = bufferSource.getBuffer(renderType);
        }
        preRender(poseStack, animatable, model, bufferSource, buffer, false, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        if (firePreRenderEvent(poseStack, model, bufferSource, partialTick, packedLight)) {
            preApplyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, packedLight, packedLight, packedOverlay);
            actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, false, partialTick, packedLight,
                    packedOverlay, red, green, blue, alpha);
            applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
            postRender(poseStack, animatable, model, bufferSource, buffer, false, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
            firePostRenderEvent(poseStack, model, bufferSource, partialTick, packedLight);
        }
        poseStack.popPose();
        renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        doPostRenderCleanup();
    }

    default void reRender(BakedGeoModel model, PoseStack poseStack, MultiBufferSource bufferSource, T animatable,
                          RenderType renderType, VertexConsumer buffer, float partialTick,
                          int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        poseStack.pushPose();
        preRender(poseStack, animatable, model, bufferSource, buffer, true, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, true, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
        postRender(poseStack, animatable, model, bufferSource, buffer, true, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        poseStack.popPose();
    }

    default void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                                MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                                int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        updateAnimatedTextureFrame(animatable);
        for (GeoBone group : model.topLevelBones()) {
            renderRecursively(poseStack, animatable, group, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
                    packedOverlay, red, green, blue, alpha);
        }
    }

    default void preApplyRenderLayers(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                                      MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight,
                                      int packedOverlay) {
        for (GeoRenderLayer<T> renderLayer : getRenderLayers()) {
            renderLayer.preRender(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
        }
    }

    default void applyRenderLayersForBone(PoseStack poseStack, T animatable, GeoBone bone, RenderType renderType,
                                          MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight,
                                          int packedOverlay) {
        for (GeoRenderLayer<T> renderLayer : getRenderLayers()) {
            renderLayer.renderForBone(poseStack, animatable, bone, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
        }
    }

    default void applyRenderLayers(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                                   MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight,
                                   int packedOverlay) {
        for (GeoRenderLayer<T> renderLayer : getRenderLayers()) {
            renderLayer.render(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
        }
    }

    default void preRender(PoseStack poseStack, T animatable, BakedGeoModel model, @Nullable MultiBufferSource bufferSource,
                           @Nullable VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                           float red, float green, float blue, float alpha) {
    }

    default void postRender(PoseStack poseStack, T animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
    }

    default void renderFinal(PoseStack poseStack, T animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                             VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                             float red, float green, float blue, float alpha) {
    }

    default void doPostRenderCleanup() {
    }

    default void renderRecursively(PoseStack poseStack, T animatable, GeoBone bone, RenderType renderType,
                                   MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                                   int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, bone);
        renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        if (!isReRender) {
            applyRenderLayersForBone(poseStack, animatable, bone, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
        }
        renderChildBones(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
                packedOverlay, red, green, blue, alpha);
        poseStack.popPose();
    }

    default void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight,
                                   int packedOverlay, float red, float green, float blue, float alpha) {
        if (bone.isHidden()) {
            return;
        }
        for (GeoCube cube : bone.getCubes()) {
            poseStack.pushPose();
            renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            poseStack.popPose();
        }
    }

    default void renderChildBones(PoseStack poseStack, T animatable, GeoBone bone, RenderType renderType,
                                  MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        if (bone.isHidingChildren()) {
            return;
        }
        for (GeoBone childBone : bone.getChildBones()) {
            renderRecursively(poseStack, animatable, childBone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
                    packedOverlay, red, green, blue, alpha);
        }
    }

    default void renderCube(PoseStack poseStack, GeoCube cube, VertexConsumer buffer, int packedLight,
                            int packedOverlay, float red, float green, float blue, float alpha) {
        RenderUtils.translateToPivotPoint(poseStack, cube);
        RenderUtils.rotateMatrixAroundCube(poseStack, cube);
        RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
        Matrix3f normalisedPoseState = poseStack.last().normal();
        Matrix4f poseState = poseStack.last().pose();
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            Vector3f normal = normalisedPoseState.transform(new Vector3f(quad.normal()));
            RenderUtils.fixInvertedFlatCube(cube, normal);
            createVerticesOfQuad(quad, poseState, normal, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
    }

    default void createVerticesOfQuad(GeoQuad quad, Matrix4f poseState, Vector3f normal, VertexConsumer buffer,
                                      int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        for (GeoVertex vertex : quad.vertices()) {
            Vector3f position = vertex.position();
            Vector4f vector4f = poseState.transform(new Vector4f(position.x(), position.y(), position.z(), 1.0f));
            buffer.vertex(vector4f.x(), vector4f.y(), vector4f.z(), red, green, blue, alpha, vertex.texU(),
                    vertex.texV(), packedOverlay, packedLight, normal.x(), normal.y(), normal.z());
        }
    }

    /** 1.12.2 没有 GeckoLib 的渲染事件，三个事件钩子都是空的，Pre 一律放行。 */
    default void fireCompileRenderLayersEvent() {
    }

    default boolean firePreRenderEvent(PoseStack poseStack, BakedGeoModel model, MultiBufferSource bufferSource,
                                       float partialTick, int packedLight) {
        return true;
    }

    default void firePostRenderEvent(PoseStack poseStack, BakedGeoModel model, MultiBufferSource bufferSource,
                                     float partialTick, int packedLight) {
    }

    default void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, T animatable, BakedGeoModel model,
                                     boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        if (!isReRender && (widthScale != 1 || heightScale != 1)) {
            poseStack.scale(widthScale, heightScale, widthScale);
        }
    }

    /** 本模组没有动态贴图。 */
    default void updateAnimatedTextureFrame(T animatable) {
    }
}
