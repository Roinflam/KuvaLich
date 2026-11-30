package pers.roinflam.kuvalich.client.renderer;

import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import java.lang.reflect.Field;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.block.state.IBlockState;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLivingEvent;
import pers.roinflam.kuvalich.client.fx.ElementTint;
import pers.roinflam.kuvalich.client.fx.KuvaRenderTypes;
import pers.roinflam.kuvalich.client.fx.script.ElementFx;
import pers.roinflam.kuvalich.client.fx.script.ElementStatusFx;

/**
 * 原版生物的元素整只染色、冰块装饰和病毒触发时的描边闪
 *
 * <ol>
 *     <li>{@link RenderLivingEvent.Pre}：按 {@link ElementTint#tintRgb} 的颜色调 {@link RenderSystem#setShaderColor}
 *         整只染色（玄骸和奴仆走 GeckoLib，不发这个事件，它们的渲染器自己调同一个方法取色）。</li>
 *     <li>{@link RenderLivingEvent.Post}：无条件复位颜色，画冰块装饰；病毒刚触发的 120 ms 里用外壳描边闪一下病毒色。</li>
 * </ol>
 *
 * <p><b>为什么要在 Pre / Post 各 flush 一次</b>：{@code MultiBufferSource.BufferSource} 是延后绘制的，
 * 实体顶点进缓冲后要等统一 {@code endBatch()} 才真正画，那时着色器读到的颜色是最后一次 {@code setShaderColor} 的值。
 * 不在前后手动 flush，Post 里的复位会让这只的染色在真正绘制时丢掉（表现为「冰块出了但不变色」）。
 * flush 会打断批渲染，所以只给 64 格内、真的有元素状态的实体做。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class ElementRenderHandler {

    private static final String ELEM_ICE = "ice";

    /** 冰晶在实体身上的相对位置（x / z 以宽为单位，y 以高为单位） */
    private static final float[][] ICE_CRYSTAL_POSITIONS = {
            {0.00f, 0.20f, 0.00f},   // 腹部
            {0.35f, 0.55f, 0.00f},   // 右肩
            {-0.35f, 0.55f, 0.00f},  // 左肩
            {0.00f, 0.85f, 0.00f},   // 头顶
            {0.00f, 0.40f, 0.30f},   // 后背
    };

    private static final double MAX_RENDER_DIST_SQR = 64.0 * 64.0;

    private static boolean beyondRenderDistance(EntityLivingBase entity) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.entityRenderer == null) return false;
        net.minecraft.util.math.Vec3d camPos = Camera.main().getPosition();
        double dx = camPos.x - entity.posX;
        double dy = camPos.y - entity.posY;
        double dz = camPos.z - entity.posZ;
        return dx * dx + dy * dy + dz * dz > MAX_RENDER_DIST_SQR;
    }

    /** 实体渲染前：元素染色 */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        if (event.isCanceled()) return;
        int rgb = ElementTint.tintRgb(event.getEntity());
        if (rgb >= 0) {
            // flush 之前累积的顶点，免得这只的颜色染到前面画的东西上
            flushBuffers(event.getMultiBufferSource());
            RenderSystem.setShaderColor(((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F,
                    (rgb & 0xFF) / 255.0F, 1.0F);
        }
    }

    /** 实体渲染后：复位染色 + 冰块装饰 + 病毒描边闪 */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        EntityLivingBase entity = event.getEntity();
        // 若 Pre 染过色，复位前必须 flush，这只的顶点才会按染色画出来。
        // 这里重新判定而不是记住 Pre 的结果，是为了兼容嵌套渲染（骑乘时递归画乘客）
        if (ElementTint.tintRgb(entity) >= 0) {
            flushBuffers(event.getMultiBufferSource());
        }
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        if (beyondRenderDistance(entity)) {
            return;
        }
        boolean ice = ElementDebuffTracker.has(entity, ELEM_ICE);
        float rim = ElementStatusFx.virusRimAlpha(entity.getEntityId());
        if (!ice && rim <= 0.0F) {
            return;
        }
        // 1.12.2：冰块和描边都用原版的 GL 画法当场画，GL 这时还在镜头原点，先挪到实体那里
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        renderOrigin(event.getMultiBufferSource(), ps);
        try {
            if (ice) {
                renderIceCrystalsOnEntity(entity, ps, event.getMultiBufferSource(), event.getPackedLight());
            }
            if (rim > 0.0F) {
                renderVirusRim(event, entity, rim);
            }
        } finally {
            ps.popPose();
        }
    }

    @Nullable
    private static Field[] offsetFields;

    /**
     * 1.12.2：事件没给实体的渲染位置，从事件缓冲记下的平移量读（缓冲画的时候才把 GL 挪过去）
     */
    private static void renderOrigin(MultiBufferSource source, PoseStack ps) {
        if (offsetFields == null) {
            Class<?> c = MultiBufferSource.BufferSource.class;
            offsetFields = new Field[]{Reflect.field(c, "offset", "offset"), Reflect.field(c, "ox", "ox"),
                    Reflect.field(c, "oy", "oy"), Reflect.field(c, "oz", "oz")};
        }
        if (source instanceof MultiBufferSource.BufferSource && Reflect.<Boolean>get(offsetFields[0], source)) {
            ps.translate(Reflect.<Double>get(offsetFields[1], source), Reflect.<Double>get(offsetFields[2], source),
                    Reflect.<Double>get(offsetFields[3], source));
        }
    }

    private static void flushBuffers(MultiBufferSource source) {
        if (source instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch();
        }
    }

    /**
     * 病毒触发那一下的描边闪：同一个模型、同一套姿态按中心放大一点再画一遍外壳，只剩轮廓外面一圈
     */
    private static void renderVirusRim(RenderLivingEvent.Post<?, ?> event, EntityLivingBase e, float alpha) {
        ModelBase model = event.getRenderer().getMainModel();
        PoseStack ps = event.getPoseStack();
        float pt = event.getPartialTick();
        int rgb = ElementFx.virusColor();
        float a = 0.8F * alpha * KuvaRenderTypes.rimAlphaScale();
        // 照原版生物渲染器的变换：转身体朝向、翻转、往下挪 1.501，模型各部件的姿态这一帧已经摆好了
        ps.pushPose();
        float bodyYaw = Mth.rotLerp(pt, e.prevRenderYawOffset, e.renderYawOffset);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        float cy = 1.501F - e.height * 0.5F;
        ps.translate(0.0F, cy, 0.0F);
        ps.scale(KuvaRenderTypes.RIM_HULL_SCALE, KuvaRenderTypes.RIM_HULL_SCALE, KuvaRenderTypes.RIM_HULL_SCALE);
        ps.translate(0.0F, -cy, 0.0F);
        // 1.12.2：模型只能用 GL 当场画，状态照外壳那一批的预设进出
        GlStateSnapshot saved = KuvaRenderTypes.rimHull().state().enter();
        PoseStack.glPush(ps.last().pose());
        try {
            RenderSystem.setShaderTexture(0, KuvaRenderTypes.WHITE);
            RenderSystem.setShaderColor(((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F,
                    (rgb & 0xFF) / 255.0F, a);
            renderPosedModel(model, e, pt);
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            PoseStack.glPop();
            saved.restore();
            ps.popPose();
        }
    }

    /**
     * 1.12.2 的模型画一遍会先按这六个参数重新摆姿势，照 {@code RenderLivingBase.doRender} 算，摆出来和本体这一帧一样
     */
    private static void renderPosedModel(ModelBase model, EntityLivingBase e, float pt) {
        float bodyYaw = Mth.rotLerp(pt, e.prevRenderYawOffset, e.renderYawOffset);
        float headYaw = Mth.rotLerp(pt, e.prevRotationYawHead, e.rotationYawHead);
        float netHeadYaw = headYaw - bodyYaw;
        Entity vehicle = e.getRidingEntity();
        boolean sit = e.isRiding() && vehicle != null && vehicle.shouldRiderSit();
        if (sit && vehicle instanceof EntityLivingBase) {
            EntityLivingBase v = (EntityLivingBase) vehicle;
            bodyYaw = Mth.rotLerp(pt, v.prevRenderYawOffset, v.renderYawOffset);
            float clamped = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -85.0F, 85.0F);
            bodyYaw = headYaw - clamped;
            if (clamped * clamped > 2500.0F) {
                bodyYaw += clamped * 0.2F;
            }
            netHeadYaw = headYaw - bodyYaw;
        }
        float pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt;
        float age = e.ticksExisted + pt;
        float swingAmount = 0.0F;
        float swing = 0.0F;
        if (!e.isRiding()) {
            swingAmount = Math.min(1.0F, e.prevLimbSwingAmount + (e.limbSwingAmount - e.prevLimbSwingAmount) * pt);
            swing = e.limbSwing - e.limbSwingAmount * (1.0F - pt);
            if (e.isChild()) {
                swing *= 3.0F;
            }
        }
        model.render(e, swing, swingAmount, age, netHeadYaw, pitch, 0.0625F);
    }

    /** 在实体身上渲染冰块装饰 */
    private static void renderIceCrystalsOnEntity(EntityLivingBase entity, PoseStack poseStack,
                                                  MultiBufferSource buffers, int packedLight) {
        BlockRendererDispatcher blockRenderer = Minecraft.getMinecraft().getBlockRendererDispatcher();
        // 1.12.2 没有蓝冰，用浮冰
        IBlockState iceState = Blocks.PACKED_ICE.getDefaultState();

        float width = entity.width;
        float height = entity.height;
        float baseScale = Math.min(width, height) * 0.35f;

        RenderSystem.setShaderTexture(0, TextureMap.LOCATION_BLOCKS_TEXTURE);
        for (float[] relativePos : ICE_CRYSTAL_POSITIONS) {
            poseStack.pushPose();
            try {
                poseStack.translate(
                        relativePos[0] * width,
                        relativePos[1] * height,
                        relativePos[2] * width
                );
                float rotationDeg = (relativePos[0] + relativePos[1] + relativePos[2]) * 150.0f;
                poseStack.mulPose(Axis.YP.rotationDegrees(rotationDeg));
                poseStack.mulPose(Axis.XP.rotationDegrees(rotationDeg * 0.3f));

                poseStack.scale(baseScale, baseScale, baseScale);
                // renderBlockBrightness 先绕 y 转 90 度再画 [0,1] 的方块，z 往正方向挪才落在中心
                poseStack.translate(-0.5, -0.5, 0.5);

                PoseStack.glPush(poseStack.last().pose());
                try {
                    blockRenderer.renderBlockBrightness(iceState, 1.0F);
                } finally {
                    PoseStack.glPop();
                }
            } finally {
                poseStack.popPose();
            }
        }
    }

    private ElementRenderHandler() {
    }
}
