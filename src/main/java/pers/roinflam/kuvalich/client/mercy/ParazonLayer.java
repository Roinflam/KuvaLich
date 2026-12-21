package pers.roinflam.kuvalich.client.mercy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.entity.player.EntityPlayer;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.mc112.math.Matrix3f;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderHandEvent;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.github.bsideup.jabel.Desugar;

/**
 * 处决时从手掌下面弹出的刀：第三人称挂在玩家渲染器上，第一人称接管手的绘制
 *
 * <p>模型在 {@code models/mercy/parazon.json}，写法照方块模型（{@code from} / {@code to} / 各面 {@code uv}），
 * 但这里自己读、自己烘成顶点表：贴图不在方块图集里，发光层又要用同一套 uv 换一张图再画一遍，
 * 走烘焙模型反而绕。坐标按像素，原点在拳头末端的前臂中轴上，{@code z} 顺着前臂往外，{@code y} 朝前臂背面。
 * 各面的 u / v 方向：上下面 u 沿 x、v 沿 z；东西面 u 沿 z、v 从上往下；南北面 u 沿 x、v 从上往下；
 * 面上写 {@code "rotation": 90} 时 u、v 对调。</p>
 *
 * <p>刃身随演出伸缩（沿 z 拉长），护腕和刃座跟着按三倍速度弹出来；收刀反过来。发光层按加法叠加，
 * 关了加法发光就不画，每一刀刺入时亮一下。</p>
 *
 * <p>第一人称：奴仆处决全程、玄骸处决切镜之前（以及某个机位放不下退回玩家镜头时），原版的两只手和手里的东西都不画，
 * 改由这里按 {@link MercyPose#firstPerson} 给的拳头位置把两条胳膊摆出来，刀挂在右臂上。</p>
 */
public class ParazonLayer implements LayerRenderer<AbstractClientPlayer> {

    private static final ResourceLocation MODEL = KuvaIds.of(Reference.MOD_ID, "models/mercy/parazon.json");
    private static final ResourceLocation TEXTURE = KuvaIds.of(Reference.MOD_ID, "textures/mercy/parazon.png");
    private static final ResourceLocation GLOW = KuvaIds.of(Reference.MOD_ID, "textures/mercy/parazon_glow.png");

    /** 拳头末端在手臂部件里的高度（像素） */
    private static final float FIST_Y = 10.0F;
    /** 刃身从这里开始往外伸（像素） */
    private static final float BLADE_ROOT_Z = 1.0F;
    /** 护腕和刃座的中心（像素），弹出时绕它缩放 */
    private static final float MOUNT_CENTER_Z = -4.0F;
    /** 第一人称两肩的位置（视角空间：x 右、y 上、z 朝前，格） */
    private static final float SHOULDER_X = 0.45F, SHOULDER_Y = -0.70F, SHOULDER_Z = -0.15F;

    /** 刀整体往手腕方向收的距离（像素）：刃根落在手掌下面，不是从拳头前面才开始 */
    private static final float PALM_SHIFT_Z = -3.0F;

    /** 手臂部件到模型坐标：先转到顺着前臂，再绕前臂翻半圈，把模型里朝前臂背面的刀翻到手掌那一侧 */
    private static final Quaternionf ARM_TO_BLADE = new Quaternionf().rotationX((float) Math.toRadians(-90.0D))
            .rotateZ((float) Math.toRadians(180.0D));

    private final RenderPlayer renderer;
    private final boolean slim;
    // 1.12.2：图层在模型空间的 GL 矩阵下当场画，姿态从单位阵起
    private final PoseStack poseStack = new PoseStack();
    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate();

    public ParazonLayer(RenderPlayer renderer, boolean slim) {
        this.renderer = renderer;
        this.slim = slim;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTick,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        MercyClient.Exec e = MercyClient.byExecutor(player.getEntityId());
        if (e == null) {
            return;
        }
        long t = e.elapsed();
        float ext = MercyTimeline.bladeExtension(e.plan, t, e.shortOutro);
        if (ext <= 0.01F) {
            return;
        }
        poseStack.pushPose();
        if (player.isSneaking()) {
            // 1.12.2 下蹲时整个模型往下挪的 0.2 格不在部件位置里，原版手持物图层也是自己补这一下
            poseStack.translate(0.0F, 0.2F, 0.0F);
        }
        drawOnArm(poseStack, buffers, player.getBrightnessForRender(), renderer.getMainModel().bipedRightArm, slim, e, t,
                ext);
        poseStack.popPose();
        buffers.endBatch();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }

    // ==================== 画刀 ====================

    /** 从手臂部件的坐标系起画：先套手臂自己的位置和旋转，再挪到拳头末端 */
    private static void drawOnArm(PoseStack ps, MultiBufferSource buffers, int light, ModelRenderer arm, boolean slim,
                                  MercyClient.Exec e, long t, float ext) {
        Baked model = model();
        if (model == null) {
            return;
        }
        translateAndRotate(arm, ps);
        ps.translate(armCenterX(true, slim) / 16.0F, FIST_Y / 16.0F, 0.0F);
        ps.mulPose(ARM_TO_BLADE);
        ps.translate(0.0F, 0.0F, PALM_SHIFT_Z / 16.0F);

        float glow = EffectsDisplayConfig.additiveGlow() ? glowLevel(e, t) : 0.0F;
        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        float mount = Math.min(1.0F, ext * 3.0F);
        ps.pushPose();
        ps.translate(0.0F, 0.0F, MOUNT_CENTER_Z / 16.0F);
        ps.scale(mount, mount, mount);
        ps.translate(0.0F, 0.0F, -MOUNT_CENTER_Z / 16.0F);
        emit(ps.last(), base, model.mount, light, 1.0F);
        ps.popPose();

        ps.pushPose();
        ps.translate(0.0F, 0.0F, BLADE_ROOT_Z / 16.0F);
        ps.scale(1.0F, 1.0F, ext);
        ps.translate(0.0F, 0.0F, -BLADE_ROOT_Z / 16.0F);
        emit(ps.last(), base, model.blade, light, 1.0F);
        ps.popPose();

        if (glow > 0.0F) {
            VertexConsumer add = buffers.getBuffer(RenderType.eyes(GLOW));
            ps.pushPose();
            ps.translate(0.0F, 0.0F, MOUNT_CENTER_Z / 16.0F);
            ps.scale(mount, mount, mount);
            ps.translate(0.0F, 0.0F, -MOUNT_CENTER_Z / 16.0F);
            emit(ps.last(), add, model.mount, light, glow);
            ps.popPose();
            ps.pushPose();
            ps.translate(0.0F, 0.0F, BLADE_ROOT_Z / 16.0F);
            ps.scale(1.0F, 1.0F, ext);
            ps.translate(0.0F, 0.0F, -BLADE_ROOT_Z / 16.0F);
            emit(ps.last(), add, model.blade, light, glow * ext);
            ps.popPose();
        }
    }

    /** 发光的亮度：平时 0.7，每一刀刺入那一下亮到 1、200 ms 内退回去 */
    private static float glowLevel(MercyClient.Exec e, long t) {
        float k = 0.7F;
        for (int ts : e.stabs) {
            long d = t - ts;
            if (d >= 0L && d < 200L) {
                k = Math.max(k, 1.0F - 0.3F * (d / 200.0F));
            }
        }
        return k * KuvaFxDirector.additiveScale(e.anchor());
    }

    // 同 1.20.1 ModelPart.translateAndRotate；1.12.2 部件另有 offset，画的时候先挪它
    private static void translateAndRotate(ModelRenderer part, PoseStack ps) {
        ps.translate(part.offsetX, part.offsetY, part.offsetZ);
        ps.translate(part.rotationPointX / 16.0F, part.rotationPointY / 16.0F, part.rotationPointZ / 16.0F);
        if (part.rotateAngleX != 0.0F || part.rotateAngleY != 0.0F || part.rotateAngleZ != 0.0F) {
            ps.mulPose(new Quaternionf().rotationZYX(part.rotateAngleZ, part.rotateAngleY, part.rotateAngleX));
        }
    }

    /** 手臂方块在部件里的横向中心（像素） */
    private static float armCenterX(boolean right, boolean slim) {
        if (right) {
            return slim ? -0.5F : -1.0F;
        }
        return slim ? 0.5F : 1.0F;
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer vc, float[] quads, int light, float bright) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        for (int q = 0; q < quads.length; q += QUAD) {
            float nx = quads[q + 20], ny = quads[q + 21], nz = quads[q + 22];
            for (int i = 0; i < 4; i++) {
                int o = q + i * 5;
                vc.vertex(m, quads[o], quads[o + 1], quads[o + 2])
                        .color(bright, bright, bright, 1.0F)
                        .uv(quads[o + 3], quads[o + 4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(n, nx, ny, nz)
                        .endVertex();
            }
        }
    }

    // ==================== 第一人称 ====================

    // 第一人称摆手臂用的临时量（只在渲染线程用）
    private static final MercyPose.Arm ARM = new MercyPose.Arm();
    private static final Quaternionf PART = new Quaternionf();
    private static final Quaternionf ALIGN = new Quaternionf();
    private static final Matrix3f FROM = new Matrix3f();
    private static final Matrix3f TO = new Matrix3f();
    private static final Vector3f AXIS = new Vector3f();
    private static final Vector3f TOP = new Vector3f();
    private static final Vector3f SIDE = new Vector3f();
    private static final Vector3f DIR = new Vector3f();
    private static final Vector3f UP = new Vector3f();
    private static final Vector3f CROSS = new Vector3f();
    private static final Vector3f FIST = new Vector3f();

    /** 本地玩家此刻要不要由这里画第一人称的手 */
    private static boolean drawsFirstPerson(MercyClient.Exec e, long t) {
        Minecraft mc = Minecraft.getMinecraft();
        return e.local && !e.handedBack && t < e.handbackMs && mc.gameSettings.thirdPersonView == 0
                && MercyCamera.shotAt(e, t) == MercyCamera.Shot.GAME;
    }

    @EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
    public static final class Hands {
        private Hands() {
        }

        @SubscribeEvent(order = 1)
        public static void onRenderHand(RenderHandEvent event) {
            MercyClient.Exec e = MercyClient.local();
            if (e == null) {
                return;
            }
            long t = e.elapsed();
            if (!drawsFirstPerson(e, t)) {
                return;
            }
            Minecraft mc = Minecraft.getMinecraft();
            AbstractClientPlayer player = mc.player;
            if (player == null) {
                return;
            }
            // 拿不到原版玩家渲染器就画不了手，这时别取消，原来的手照常画
            Render<AbstractClientPlayer> r = mc.getRenderManager().getEntityRenderObject(player);
            if (!(r instanceof RenderPlayer renderer)) {
                return;
            }
            event.setCanceled(true);
            if (event.getHand() != EnumHand.MAIN_HAND || player.isInvisible()) {
                return;
            }
            boolean slim = "slim".equals(player.getSkinType());
            PoseStack ps = event.getPoseStack();
            MultiBufferSource buffers = event.getMultiBufferSource();
            int light = event.getPackedLight();
            float ext = MercyTimeline.bladeExtension(e.plan, t, e.shortOutro);
            MercyPose.firstPersonPass = true;
            try {
                drawArm(renderer, player, ps, buffers, light, e, t, false, slim, 0.0F);
                drawArm(renderer, player, ps, buffers, light, e, t, true, slim, ext);
            } finally {
                MercyPose.firstPersonPass = false;
            }
        }
    }

    /**
     * 把一条胳膊摆到给定的拳头位置：前臂指向「肩 → 拳头」的方向（再按出刀的角度往下压一点），
     * 前臂背面朝视角的上方（拧刀时绕前臂转开），然后照原版的画法把胳膊和袖子画出来
     */
    private static void drawArm(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                MultiBufferSource buffers, int light, MercyClient.Exec e, long t, boolean right,
                                boolean slim, float ext) {
        MercyPose.firstPerson(e, t, right, ARM);
        drawAligned(renderer, player, ps, buffers, light, e, t, right, slim, ext, false, null, 0, null);
    }

    public static void drawGrip(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                MultiBufferSource buffers, int light, boolean right, Vector3f fist, float roll) {
        drawGrip(renderer, player, ps, buffers, light, right, fist, roll, false, null, 0);
    }

    public static void drawGrip(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                MultiBufferSource buffers, int light, boolean right, Vector3f fist, float roll, boolean palm) {
        drawGrip(renderer, player, ps, buffers, light, right, fist, roll, palm, null, 0);
    }

    public static void drawGrip(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                MultiBufferSource buffers, int light, boolean right, Vector3f fist, float roll, boolean palm,
                                @Nullable Vector3f shaft, float center) {
        drawGrip(renderer, player, ps, buffers, light, right, fist, roll, palm, shaft, center, null);
    }

    public static void drawGrip(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                MultiBufferSource buffers, int light, boolean right, Vector3f fist, float roll, boolean palm,
                                @Nullable Vector3f shaft, float center, @Nullable Vector3f forearm) {
        boolean old = MercyPose.firstPersonPass;
        MercyPose.firstPersonPass = true;
        try {
            ARM.x = fist.x;
            ARM.y = fist.y;
            ARM.z = -fist.z;
            ARM.pitchDown = 0;
            ARM.roll = roll;
            drawAligned(renderer, player, ps, buffers, light, null, 0, right, "slim".equals(player.getSkinType()), 0,
                    palm, shaft, center, forearm);
        } finally {
            MercyPose.firstPersonPass = old;
        }
    }

    private static void drawAligned(RenderPlayer renderer, AbstractClientPlayer player, PoseStack ps,
                                    MultiBufferSource buffers, int light, MercyClient.Exec e, long t,
                                    boolean right, boolean slim, float ext, boolean palm, @Nullable Vector3f shaft, float center,
                                    @Nullable Vector3f forearm) {
        ModelPlayer model = renderer.getMainModel();
        // 原版画第一人称手时会用全零参数摆一次模型，先照样摆一次，拿到那时手臂部件的位置和朝向
        model.swingProgress = 0.0F;
        model.isSneak = false;
        model.setRotationAngles(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0625F, player);
        ModelRenderer arm = right ? model.bipedRightArm : model.bipedLeftArm;
        arm.rotateAngleX = 0.0F;

        PART.rotationZYX(arm.rotateAngleZ, arm.rotateAngleY, arm.rotateAngleX);
        AXIS.set(0.0F, 1.0F, 0.0F).rotate(PART);
        TOP.set(0.0F, 0.0F, -1.0F).rotate(PART);
        boolean main = shaft != null && right == (player.getPrimaryHand() == EnumHandSide.RIGHT);
        float handY = palm ? FIST_Y - 1.9F : FIST_Y;
        if (shaft != null) handY += main ? .25F : .58F;
        FIST.set(armCenterX(right, slim) / 16.0F, handY / 16.0F, 0.0F).rotate(PART)
                .add(arm.rotationPointX / 16.0F, arm.rotationPointY / 16.0F, arm.rotationPointZ / 16.0F);

        // 视角空间里朝前是 −z
        float px = (float) ARM.x, py = (float) ARM.y, pz = (float) -ARM.z;
        float sx = (right ? 1 : -1) * (palm ? .48F : SHOULDER_X);
        boolean grip = e == null;
        float shoulderY = palm ? -.65F : grip ? -1.04F : SHOULDER_Y;
        if (forearm != null) {
            DIR.set(forearm);
        } else if (shaft != null) {
            // 换到身体另一侧时收肘，避免整截袖子横过准星。
            float cross = Mth.clamp(((right ? -px : px) + .015F) * 1.75F, 0, 1);
            cross = cross * cross * (3 - 2 * cross);
            float side = main ? 1.08F - .56F * cross : .77F - .32F * cross;
            float down = main ? 1.16F + .32F * cross : 1.4F + .08F * cross;
            // 回斩时柄尾在主臂前面，收肘给副手留出位置。
            float tuck = Mth.clamp(((right == main ? -shaft.x : shaft.x) - .07F) * 2.7F, 0, 1)
                    * Mth.clamp(-shaft.z * 2.55F, 0, 1);
            tuck = tuck * tuck * (3 - 2 * tuck);
            side -= (main ? .86F : .14F) * tuck;
            down += (main ? .39F : .12F) * tuck;
            // 向正下方落时让两臂从下沿进入，袖子不横在准星前面。
            side = Mth.lerp(center, side, main ? .9F : 1.04F);
            down = Mth.lerp(center, down, 1.63F);
            float align = Mth.lerp(center, main ? .53F - .24F * cross + .17F * tuck : .4F, .26F);
            DIR.set(px - (right ? side : -side), py + down, pz - .07F).normalize();
            DIR.fma(-align * DIR.dot(shaft), shaft).normalize();
        } else {
            DIR.set(px - sx, py - shoulderY, pz + (palm ? -.09F : SHOULDER_Z)).normalize();
        }
        if (ARM.pitchDown != 0.0F) {
            CROSS.set(DIR).cross(0.0F, 1.0F, 0.0F);
            if (CROSS.lengthSquared() > 1.0E-6F) {
                CROSS.normalize();
                DIR.rotateAxis((float) Math.toRadians(-ARM.pitchDown), CROSS.x, CROSS.y, CROSS.z);
            }
        }
        UP.set(0.0F, 1.0F, 0.0F).fma(-DIR.y, DIR).normalize();
        if (shaft != null) {
            // 两个手腕按同一条柄轴转，避免换向时掌面与剑柄各转各的。
            CROSS.set(DIR).cross(UP);
            UP.mul(.62F).fma(.38F, shaft).fma(right ? -.075F : .075F, CROSS);
            UP.fma(-UP.dot(DIR), DIR).normalize();
        } else if (ARM.roll != 0.0F) {
            // 拧刀：前臂背面绕着前臂转
            UP.rotateAxis((float) Math.toRadians(ARM.roll), DIR.x, DIR.y, DIR.z);
        }

        // 旋转：把（前臂轴、背面、两者叉乘）这组正交基转到（朝向、上方、两者叉乘）
        SIDE.set(AXIS).cross(TOP);
        FROM.set(AXIS, TOP, SIDE);
        CROSS.set(DIR).cross(UP);
        TO.set(DIR, UP, CROSS);
        FROM.transpose();
        TO.mul(FROM);
        ALIGN.setFromNormalized(TO);

        ps.pushPose();
        ps.translate(px, py, pz);
        ps.mulPose(ALIGN);
        ps.translate(-FIST.x, -FIST.y, -FIST.z);
        // 1.12.2：原版画手是 GL 当场画、自己不绑皮肤，照原版第一人称画手那样绑好皮肤、关剔除
        GlStateSnapshot state = GlPresets.spec().bind(player.getLocationSkin()).cull(false).enter();
        PoseStack.glPush(ps.last().pose());
        try {
            if (right) {
                renderer.renderRightArm(player);
            } else {
                renderer.renderLeftArm(player);
            }
        } finally {
            PoseStack.glPop();
            state.restore();
        }
        if (right && ext > 0.01F) {
            ps.pushPose();
            drawOnArm(ps, buffers, light, model.bipedRightArm, slim, e, t, ext);
            ps.popPose();
        }
        ps.popPose();
    }

    // ==================== 挂到玩家渲染器上 ====================

    public static IResourceManagerReloadListener reloadListener() {
        return manager -> {
            baked = null;
            loadFailed = false;
        };
    }

    // ==================== 读模型 ====================

    /** 一个四边形占的浮点数：4 个顶点 ×（x y z u v）+ 法线 */
    private static final int QUAD = 23;

    private @Desugar record Baked(float[] mount, float[] blade) {
    }

    @Nullable
    private static Baked baked;
    private static boolean loadFailed;

    @Nullable
    private static Baked model() {
        if (baked == null && !loadFailed) {
            try {
                baked = load();
            } catch (Exception ex) {
                loadFailed = true;
                LogUtil.error("腕刃模型读取失败：" + MODEL, ex);
            }
        }
        return baked;
    }

    private static Baked load() throws Exception {
        JsonObject root;
        // 1.12.2：找不到文件时 getResource 直接抛 FileNotFoundException
        try (IResource res = Minecraft.getMinecraft().getResourceManager().getResource(MODEL);
             Reader reader = new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8)) {
            root = new JsonParser().parse(reader).getAsJsonObject();
        }
        float tw = 16.0F, th = 16.0F;
        if (root.has("texture_size")) {
            JsonArray size = root.getAsJsonArray("texture_size");
            tw = size.get(0).getAsFloat();
            th = size.get(1).getAsFloat();
        }
        List<float[]> mount = new ArrayList<>();
        List<float[]> blade = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("elements")) {
            JsonObject o = el.getAsJsonObject();
            float[] from = vec(o.getAsJsonArray("from"));
            float[] to = vec(o.getAsJsonArray("to"));
            Quaternionf rot = null;
            float[] origin = null;
            // 原版只许 22.5° 的倍数，小角度写在 bend 里（原版不认这个键，读 models 下的文件时不会报错）
            String rotKey = o.has("bend") ? "bend" : (o.has("rotation") ? "rotation" : null);
            if (rotKey != null) {
                JsonObject r = o.getAsJsonObject(rotKey);
                origin = vec(r.getAsJsonArray("origin"));
                float angle = (float) Math.toRadians(r.get("angle").getAsFloat());
                rot = switch (r.get("axis").getAsString()) {
                    case "x" -> new Quaternionf().rotationX(angle);
                    case "y" -> new Quaternionf().rotationY(angle);
                    default -> new Quaternionf().rotationZ(angle);
                };
            }
            boolean isBlade = o.has("group") && "blade".equals(o.get("group").getAsString());
            JsonObject faces = o.getAsJsonObject("faces");
            for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
                String dir = face.getKey();
                JsonObject f = face.getValue().getAsJsonObject();
                float[] uv = vec(f.getAsJsonArray("uv"));
                boolean swap = f.has("rotation") && f.get("rotation").getAsInt() % 180 == 90;
                (isBlade ? blade : mount).add(bakeFace(dir, from, to, uv, swap, tw, th, rot, origin));
            }
        }
        return new Baked(flatten(mount), flatten(blade));
    }

    private static float[] vec(JsonArray a) {
        float[] v = new float[a.size()];
        for (int i = 0; i < v.length; i++) {
            v[i] = a.get(i).getAsFloat();
        }
        return v;
    }

    private static float[] flatten(List<float[]> quads) {
        float[] out = new float[quads.size() * QUAD];
        for (int i = 0; i < quads.size(); i++) {
            System.arraycopy(quads.get(i), 0, out, i * QUAD, QUAD);
        }
        return out;
    }

    /**
     * 烘一个面：按方向定好平面、u 轴、v 轴，四个角按 (0,0) (0,1) (1,1) (1,0) 排，绕向和法线不一致就反过来排
     */
    private static float[] bakeFace(String dir, float[] from, float[] to, float[] uv, boolean swap, float tw, float th,
                                    @Nullable Quaternionf rot, @Nullable float[] origin) {
        int fixed, ua, va;
        float plane;
        boolean vDown;
        float nx = 0.0F, ny = 0.0F, nz = 0.0F;
        switch (dir) {
            case "up" -> {
                fixed = 1; plane = to[1]; ua = 0; va = 2; vDown = false; ny = 1.0F;
            }
            case "down" -> {
                fixed = 1; plane = from[1]; ua = 0; va = 2; vDown = false; ny = -1.0F;
            }
            case "east" -> {
                fixed = 0; plane = to[0]; ua = 2; va = 1; vDown = true; nx = 1.0F;
            }
            case "west" -> {
                fixed = 0; plane = from[0]; ua = 2; va = 1; vDown = true; nx = -1.0F;
            }
            case "south" -> {
                fixed = 2; plane = to[2]; ua = 0; va = 1; vDown = true; nz = 1.0F;
            }
            case "north" -> {
                fixed = 2; plane = from[2]; ua = 0; va = 1; vDown = true; nz = -1.0F;
            }
            default -> throw new IllegalArgumentException("未知的面：" + dir);
        }
        float[][] st = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        float[][] pos = new float[4][3];
        float[][] tex = new float[4][2];
        for (int i = 0; i < 4; i++) {
            float s = st[i][0], t = st[i][1];
            pos[i][fixed] = plane;
            pos[i][ua] = Mth.lerp(s, from[ua], to[ua]);
            pos[i][va] = vDown ? Mth.lerp(t, to[va], from[va]) : Mth.lerp(t, from[va], to[va]);
            float a = swap ? t : s;
            float b = swap ? s : t;
            tex[i][0] = Mth.lerp(a, uv[0], uv[2]) / tw;
            tex[i][1] = Mth.lerp(b, uv[1], uv[3]) / th;
        }
        // 绕向：(p1 − p0) × (p2 − p0) 要和法线同向
        float ax = pos[1][0] - pos[0][0], ay = pos[1][1] - pos[0][1], az = pos[1][2] - pos[0][2];
        float bx = pos[2][0] - pos[0][0], by = pos[2][1] - pos[0][1], bz = pos[2][2] - pos[0][2];
        float cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
        int[] order = cx * nx + cy * ny + cz * nz >= 0.0F ? new int[]{0, 1, 2, 3} : new int[]{0, 3, 2, 1};

        Vector3f n = new Vector3f(nx, ny, nz);
        if (rot != null) {
            n.rotate(rot);
        }
        float[] out = new float[QUAD];
        for (int k = 0; k < 4; k++) {
            int i = order[k];
            Vector3f p = new Vector3f(pos[i][0], pos[i][1], pos[i][2]);
            if (rot != null) {
                p.sub(origin[0], origin[1], origin[2]).rotate(rot).add(origin[0], origin[1], origin[2]);
            }
            int o = k * 5;
            out[o] = p.x / 16.0F;
            out[o + 1] = p.y / 16.0F;
            out[o + 2] = p.z / 16.0F;
            out[o + 3] = tex[i][0];
            out[o + 4] = tex[i][1];
        }
        out[20] = n.x;
        out[21] = n.y;
        out[22] = n.z;
        return out;
    }
}
