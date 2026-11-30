package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.geo.AnimationState;
import pers.roinflam.kuvalich.mc112.geo.DataTickets;
import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import pers.roinflam.kuvalich.mc112.geo.GeoItem;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.LightTexture;
import pers.roinflam.kuvalich.mc112.render.Mode;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.20.1 GeckoLib 4 {@code GeoItemRenderer} 的同名替身。
 * <p>1.12.2：物品模型写 {@code "parent": "builtin/entity"}，原版在 {@link #renderByItem(ItemStack, float)} 里交过来时
 * GL 已经摆好了视角变换（物品模型 JSON 的 display），这里从原点起画、画完当场画掉。拿不到视角类型，
 * 所以没有 {@code ITEM_RENDER_PERSPECTIVE}；顶点不带光照贴图坐标，明暗沿用原版此刻设好的光照。</p>
 */
public class GeoItemRenderer<T extends Item & GeoAnimatable> extends TileEntityItemStackRenderer implements GeoRenderer<T> {

    private static final Map<ResourceLocation, RenderType> ITEM_TYPES = new HashMap<>();

    protected final List<GeoRenderLayer<T>> renderLayers = new ArrayList<>();
    protected final GeoModel<T> model;
    @Nullable
    protected ItemStack currentItemStack;
    @Nullable
    protected T animatable;
    protected float scaleWidth = 1;
    protected float scaleHeight = 1;

    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate();
    private int depth;

    public GeoItemRenderer(GeoModel<T> model) {
        this.model = model;
    }

    /**
     * 物品用的渲染类型：绑贴图、丢掉 alpha ≤ 0.1 的像素、不剔除，光照、光照贴图、混合、深度都不动（沿用原版画物品时的设置）。
     */
    public static RenderType itemCutoutNoCull(ResourceLocation texture) {
        RenderType type = ITEM_TYPES.get(texture);
        if (type == null) {
            type = RenderType.create("kuvalich_geo_item[" + texture + "]", DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL,
                    Mode.QUADS, 256, GlPresets.spec().bind(texture).texture(true).alphaTest(true)
                            .alphaFunc(GL11.GL_GREATER, 0.1F).cull(false).smooth().white());
            ITEM_TYPES.put(texture, type);
        }
        return type;
    }

    @Override
    public GeoModel<T> getGeoModel() {
        return this.model;
    }

    @Override
    public T getAnimatable() {
        return this.animatable;
    }

    @Nullable
    public ItemStack getCurrentItemStack() {
        return this.currentItemStack;
    }

    @Override
    public long getInstanceId(T animatable) {
        return GeoItem.getId(this.currentItemStack);
    }

    @Override
    public ResourceLocation getTextureLocation(T animatable) {
        return GeoRenderer.super.getTextureLocation(animatable);
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource,
                                    float partialTick) {
        return itemCutoutNoCull(texture);
    }

    @Override
    public List<GeoRenderLayer<T>> getRenderLayers() {
        return this.renderLayers;
    }

    public GeoItemRenderer<T> addRenderLayer(GeoRenderLayer<T> renderLayer) {
        this.renderLayers.add(renderLayer);
        return this;
    }

    public GeoItemRenderer<T> withScale(float scale) {
        return withScale(scale, scale);
    }

    public GeoItemRenderer<T> withScale(float scaleWidth, float scaleHeight) {
        this.scaleWidth = scaleWidth;
        this.scaleHeight = scaleHeight;
        return this;
    }

    @Override
    public void renderByItem(ItemStack stack) {
        renderByItem(stack, Minecraft.getMinecraft().getRenderPartialTicks());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void renderByItem(ItemStack stack, float partialTicks) {
        MultiBufferSource.BufferSource source = this.depth == 0 ? this.buffers : MultiBufferSource.immediate();
        this.depth++;
        try {
            this.animatable = (T) stack.getItem();
            this.currentItemStack = stack;
            defaultRender(new PoseStack(), this.animatable, source, null, null, 0, partialTicks, LightTexture.FULL_BRIGHT);
            source.endBatch();
        } finally {
            this.depth--;
        }
    }

    @Override
    public void preRender(PoseStack poseStack, T animatable, BakedGeoModel model, @Nullable MultiBufferSource bufferSource,
                          @Nullable VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model, isReRender, partialTick, packedLight,
                packedOverlay);
        if (!isReRender) {
            poseStack.translate(0.5f, 0.51f, 0.5f);
        }
    }

    @Override
    public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                               MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                               int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        if (!isReRender) {
            AnimationState<T> animationState = new AnimationState<>(animatable, 0, 0, partialTick, false);
            long instanceId = getInstanceId(animatable);
            animationState.setData(DataTickets.TICK, animatable.getTick(this.currentItemStack));
            animationState.setData(DataTickets.ITEMSTACK, this.currentItemStack);
            getGeoModel().handleAnimations(animatable, instanceId, animationState);
        }
        GeoRenderer.super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void doPostRenderCleanup() {
        this.animatable = null;
        this.currentItemStack = null;
    }
}
