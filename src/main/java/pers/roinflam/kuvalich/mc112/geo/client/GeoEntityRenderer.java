package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.geo.AnimationState;
import pers.roinflam.kuvalich.mc112.geo.DataTickets;
import pers.roinflam.kuvalich.mc112.geo.EntityModelData;
import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Axis;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.OverlayTexture;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;
import software.bernie.geckolib3.renderers.geo.RenderHurtColor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.20.1 GeckoLib 4 {@code GeoEntityRenderer} 的同名替身。业务渲染器照 4 的写法覆写
 * {@code render(T, yaw, partialTick, PoseStack, MultiBufferSource, packedLight)} 以及 {@link GeoRenderer} 里的各个钩子。
 * <p>1.12.2：原版从 {@link #doRender} 进来，这里新建一个从实体脚底起算的 {@link PoseStack}（不含相机转动，相机转动留在 GL 里），
 * 调 {@code render(...)} 攒顶点，返回后统一画掉。受击变红没有覆盖层贴图可用，改成画主体那一批时套原版的受伤着色，
 * 是否变红仍由 {@link #getPackedOverlay} 决定。拴绳不画。</p>
 */
public class GeoEntityRenderer<T extends Entity & GeoAnimatable> extends Render<T> implements GeoRenderer<T> {

    protected final List<GeoRenderLayer<T>> renderLayers = new ArrayList<>();
    protected final GeoModel<T> model;
    @Nullable
    protected T animatable;
    protected float scaleWidth = 1;
    protected float scaleHeight = 1;

    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate();
    private int depth;
    private boolean inDoRender;
    private double renderX;
    private double renderY;
    private double renderZ;
    @Nullable
    private RenderType mainRenderType;

    public GeoEntityRenderer(RenderManager renderManager, GeoModel<T> model) {
        super(renderManager);
        this.model = model;
    }

    @Override
    public GeoModel<T> getGeoModel() {
        return this.model;
    }

    @Override
    public T getAnimatable() {
        return this.animatable;
    }

    @Override
    public long getInstanceId(T animatable) {
        return animatable.getEntityId();
    }

    @Override
    public ResourceLocation getTextureLocation(T animatable) {
        return GeoRenderer.super.getTextureLocation(animatable);
    }

    @Override
    protected ResourceLocation getEntityTexture(T entity) {
        return getTextureLocation(entity);
    }

    @Override
    public List<GeoRenderLayer<T>> getRenderLayers() {
        return this.renderLayers;
    }

    public GeoEntityRenderer<T> addRenderLayer(GeoRenderLayer<T> renderLayer) {
        this.renderLayers.add(renderLayer);
        return this;
    }

    public GeoEntityRenderer<T> withScale(float scale) {
        return withScale(scale, scale);
    }

    public GeoEntityRenderer<T> withScale(float scaleWidth, float scaleHeight) {
        this.scaleWidth = scaleWidth;
        this.scaleHeight = scaleHeight;
        return this;
    }

    @Override
    public void doRender(T entity, double x, double y, double z, float entityYaw, float partialTicks) {
        // 嵌套进来（图层里又画了一只同类实体）时另开一组缓冲，免得把外层没画完的顶点提前画掉
        MultiBufferSource.BufferSource source = this.depth == 0 ? this.buffers : MultiBufferSource.immediate();
        boolean outerInDoRender = this.inDoRender;
        double ox = this.renderX;
        double oy = this.renderY;
        double oz = this.renderZ;
        this.depth++;
        this.inDoRender = true;
        this.renderX = x;
        this.renderY = y;
        this.renderZ = z;
        this.mainRenderType = null;
        try {
            PoseStack poseStack = new PoseStack();
            poseStack.translate(x, y, z);
            render(entity, entityYaw, partialTicks, poseStack, source, entity.getBrightnessForRender());
            flush(entity, source, partialTicks);
        } finally {
            this.depth--;
            this.inDoRender = outerInDoRender;
            this.renderX = ox;
            this.renderY = oy;
            this.renderZ = oz;
        }
    }

    private void flush(T entity, MultiBufferSource.BufferSource source, float partialTick) {
        boolean outline = this.renderOutlines;
        if (outline) {
            GlStateManager.enableColorMaterial();
            GlStateManager.enableOutlineMode(getTeamColor(entity));
        }
        try {
            RenderType main = this.mainRenderType;
            if (main != null && !outline && entity instanceof EntityLivingBase) {
                int overlay = getPackedOverlay(entity, 0, partialTick);
                boolean hurt = (overlay >> 16 & 0xFFFF) != OverlayTexture.WHITE_OVERLAY_V;
                boolean tinted = hurt && RenderHurtColor.set((EntityLivingBase) entity, partialTick);
                try {
                    source.endBatch(main);
                } finally {
                    if (tinted) {
                        RenderHurtColor.unset();
                    }
                }
            }
            source.endBatch();
        } finally {
            if (outline) {
                GlStateManager.disableOutlineMode();
                GlStateManager.disableColorMaterial();
            }
        }
    }

    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        this.animatable = entity;
        defaultRender(poseStack, entity, bufferSource, null, null, entityYaw, partialTick, packedLight);
    }

    @Override
    public void preRender(PoseStack poseStack, T animatable, BakedGeoModel model, @Nullable MultiBufferSource bufferSource,
                          @Nullable VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model, isReRender, partialTick, packedLight,
                packedOverlay);
    }

    @Override
    public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                               MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                               int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        poseStack.pushPose();
        EntityLivingBase livingEntity = animatable instanceof EntityLivingBase ? (EntityLivingBase) animatable : null;
        Entity vehicle = animatable.getRidingEntity();
        boolean shouldSit = vehicle != null && vehicle.shouldRiderSit();
        float lerpBodyRot = livingEntity == null ? 0 : Mth.rotLerp(partialTick, livingEntity.prevRenderYawOffset, livingEntity.renderYawOffset);
        float lerpHeadRot = livingEntity == null ? 0 : Mth.rotLerp(partialTick, livingEntity.prevRotationYawHead, livingEntity.rotationYawHead);
        float netHeadYaw = lerpHeadRot - lerpBodyRot;
        if (shouldSit && vehicle instanceof EntityLivingBase) {
            EntityLivingBase livingVehicle = (EntityLivingBase) vehicle;
            lerpBodyRot = Mth.rotLerp(partialTick, livingVehicle.prevRenderYawOffset, livingVehicle.renderYawOffset);
            netHeadYaw = lerpHeadRot - lerpBodyRot;
            float clampedHeadYaw = Mth.clamp(Mth.wrapDegrees(netHeadYaw), -85, 85);
            lerpBodyRot = lerpHeadRot - clampedHeadYaw;
            if (clampedHeadYaw * clampedHeadYaw > 2500f) {
                lerpBodyRot += clampedHeadYaw * 0.2f;
            }
            netHeadYaw = lerpHeadRot - lerpBodyRot;
        }
        float ageInTicks = animatable.ticksExisted + partialTick;
        float limbSwingAmount = 0;
        float limbSwing = 0;
        applyRotations(animatable, poseStack, ageInTicks, lerpBodyRot, partialTick);
        if (!shouldSit && animatable.isEntityAlive() && livingEntity != null) {
            limbSwingAmount = Mth.lerp(partialTick, livingEntity.prevLimbSwingAmount, livingEntity.limbSwingAmount);
            limbSwing = livingEntity.limbSwing - livingEntity.limbSwingAmount * (1.0F - partialTick);
            if (livingEntity.isChild()) {
                limbSwing *= 3f;
            }
            if (limbSwingAmount > 1f) {
                limbSwingAmount = 1f;
            }
        }
        if (!isReRender) {
            this.mainRenderType = renderType;
            float headPitch = Mth.lerp(partialTick, animatable.prevRotationPitch, animatable.rotationPitch);
            float motionThreshold = getMotionAnimThreshold(animatable);
            float avgVelocity = (float) ((Math.abs(animatable.motionX) + Math.abs(animatable.motionZ)) / 2f);
            AnimationState<T> animationState = new AnimationState<>(animatable, limbSwing, limbSwingAmount, partialTick,
                    avgVelocity >= motionThreshold && limbSwingAmount != 0);
            long instanceId = getInstanceId(animatable);
            animationState.setData(DataTickets.TICK, animatable.getTick(animatable));
            animationState.setData(DataTickets.ENTITY, animatable);
            animationState.setData(DataTickets.ENTITY_MODEL_DATA, new EntityModelData(shouldSit,
                    livingEntity != null && livingEntity.isChild(), -netHeadYaw, -headPitch));
            getGeoModel().handleAnimations(animatable, instanceId, animationState);
        }
        poseStack.translate(0, 0.01f, 0);
        boolean invisible = !this.renderOutlines && animatable.isInvisibleToPlayer(Minecraft.getMinecraft().player);
        if (!invisible) {
            GeoRenderer.super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender, partialTick,
                    packedLight, packedOverlay, red, green, blue, alpha);
        }
        poseStack.popPose();
    }

    @Override
    public void applyRenderLayers(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                                  MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight,
                                  int packedOverlay) {
        if (!(animatable instanceof EntityPlayer) || !((EntityPlayer) animatable).isSpectator()) {
            GeoRenderer.super.applyRenderLayers(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick,
                    packedLight, packedOverlay);
        }
    }

    /** 1.12.2：名牌走原版 {@link Render#doRender}，只在从 {@link #doRender} 进来时画（界面里的肖像不画）。 */
    @Override
    public void renderFinal(PoseStack poseStack, T animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        if (this.inDoRender) {
            super.doRender(animatable, this.renderX, this.renderY, this.renderZ, 0, partialTick);
        }
    }

    @Override
    public void doPostRenderCleanup() {
        this.animatable = null;
    }

    protected void applyRotations(T animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        EntityLivingBase livingEntity = animatable instanceof EntityLivingBase ? (EntityLivingBase) animatable : null;
        if (livingEntity == null || !livingEntity.isPlayerSleeping()) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180f - rotationYaw));
        }
        if (livingEntity != null && livingEntity.deathTime > 0) {
            float deathRotation = (livingEntity.deathTime + partialTick - 1f) / 20f * 1.6f;
            poseStack.mulPose(Axis.ZP.rotationDegrees(Math.min(Mth.sqrt(deathRotation), 1) * getDeathMaxRotation(animatable)));
        } else if (animatable.hasCustomName() || animatable instanceof EntityPlayer) {
            String name = animatable.getName();
            if (animatable instanceof EntityPlayer) {
                if (!((EntityPlayer) animatable).isWearing(EnumPlayerModelParts.CAPE)) {
                    return;
                }
            } else {
                name = TextFormatting.getTextWithoutFormattingCodes(name);
            }
            if (name != null && (name.equals("Dinnerbone") || name.equalsIgnoreCase("Grumm"))) {
                poseStack.translate(0, animatable.height + 0.1f, 0);
                poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
            }
        }
    }

    protected float getDeathMaxRotation(T animatable) {
        return 90f;
    }

    public double getNameRenderCutoffDistance(T animatable) {
        return animatable.isSneaking() ? 32d : 64d;
    }

    @Override
    protected boolean canRenderName(T entity) {
        return shouldShowName(entity);
    }

    public boolean shouldShowName(T animatable) {
        if (!(animatable instanceof EntityLivingBase)) {
            return super.canRenderName(animatable);
        }
        Entity viewer = this.renderManager.renderViewEntity;
        double nameRenderCutoff = getNameRenderCutoffDistance(animatable);
        if (viewer != null && animatable.getDistanceSq(viewer) >= nameRenderCutoff * nameRenderCutoff) {
            return false;
        }
        if (animatable instanceof EntityLiving && !animatable.getAlwaysRenderNameTagForRender()
                && (!animatable.hasCustomName() || animatable != this.renderManager.pointedEntity)) {
            return false;
        }
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        boolean visibleToClient = !animatable.isInvisibleToPlayer(player);
        Team entityTeam = animatable.getTeam();
        if (entityTeam == null || player == null) {
            return Minecraft.isGuiEnabled() && animatable != viewer && visibleToClient && !animatable.isBeingRidden();
        }
        Team playerTeam = player.getTeam();
        switch (entityTeam.getNameTagVisibility()) {
            case ALWAYS:
                return visibleToClient;
            case NEVER:
                return false;
            case HIDE_FOR_OTHER_TEAMS:
                return playerTeam == null ? visibleToClient
                        : entityTeam.isSameTeam(playerTeam) && (entityTeam.getSeeFriendlyInvisiblesEnabled() || visibleToClient);
            case HIDE_FOR_OWN_TEAM:
                return playerTeam == null ? visibleToClient : !entityTeam.isSameTeam(playerTeam) && visibleToClient;
            default:
                return true;
        }
    }

    @Override
    public int getPackedOverlay(T animatable, float u) {
        if (!(animatable instanceof EntityLivingBase)) {
            return OverlayTexture.NO_OVERLAY;
        }
        EntityLivingBase entity = (EntityLivingBase) animatable;
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
    }

    @Override
    public int getPackedOverlay(T animatable, float u, float partialTick) {
        return getPackedOverlay(animatable, u);
    }
}
