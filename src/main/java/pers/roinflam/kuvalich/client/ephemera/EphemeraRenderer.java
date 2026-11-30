package pers.roinflam.kuvalich.client.ephemera;

import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;
import it.unimi.dsi.fastutil.ints.AbstractIntComparator;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.LevelEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraStateTable;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Arrays;

/**
 * 幻纹渲染：{@code AFTER_PARTICLES} 阶段自画，只遍历状态表里登记过的实体，不走玩家渲染层
 * （换了玩家模型的模组下渲染层不一定被调用）。
 *
 * <p>每帧：按距离、视锥、隐身 / 旁观、开关筛一遍，自己的排最前、其余由近到远，取前 {@code ephemera_max_visible} 个；
 * 每个按完整 / 精简档的上限裁过以后并进两批，半透明一批、加法一批各提交一次。24 格外、或开关选了精简的一律精简档。
 * 第一人称看自己只画脚下和身后，贴近镜头的淡出；潜行压到三成亮。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class EphemeraRenderer {

    private static final float NEAR_FADE = 1.2F;
    // 第三人称镜头离人 4 格，跑起来甩在身后的拖尾、羽翼的尾迹会直扫到镜头跟前铺满半屏，离镜头这么近的一律淡掉
    private static final float NEAR_FADE_THIRD = 2.5F;
    private static final float SNEAK_ALPHA = 0.3F;
    /** 太久没画到的状态丢掉 */
    private static final long STALE_MS = 3000L;
    private static final int STAT_FRAMES = 120;

    private static final Int2ObjectOpenHashMap<EphemeraInstance> INSTANCES = new Int2ObjectOpenHashMap<>();
    private static final IntArrayList IDS = new IntArrayList();
    private static final EphemeraStaging STAGING = new EphemeraStaging();
    private static final EphemeraDraw DRAW = new EphemeraDraw(STAGING);
    private static final EntityHost HOST = new EntityHost();

    private static EntityLivingBase[] candidates = new EntityLivingBase[32];
    private static double[] candDist = new double[32];
    private static boolean[] candSelf = new boolean[32];
    private static Integer[] order = new Integer[32];

    private static int seenRevision = -1;
    private static boolean failedOnce;

    private static final long[] FRAME_NS = new long[STAT_FRAMES];
    private static int frameCursor;
    private static int frameCount;
    private static int lastDrawn;
    private static int lastQuads;
    private static int lastDropped;

    private static RenderType typeAdd;
    private static RenderType typeTranslucent;

    private static final ResourceLocation ATLAS = KuvaIds.of(Reference.MOD_ID, "ephemera_atlas");
    private static boolean atlasReady;
    private static int[] sortIdx = new int[256];
    private static float[] sortKey = new float[256];
    /** 开发命令临时切到全开档对比用；null = 照默认收敛档 */
    static EphemeraTier tierOverride;
    /** 世界真走过的客户端 tick 数，暂停时不涨；加上 partialTick 就是实体插值用的那个时间 */
    private static long modelTicks;

    private EphemeraRenderer() {
    }

    @SubscribeEvent(order = 20)
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != null && !mc.isGamePaused()) {
            modelTicks++;
        }
    }

    @SubscribeEvent(order = 8, stage = EventStage.AFTER_PARTICLES)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        EphemeraStateTable table = EphemeraStateTable.CLIENT;
        if (table.revision() != seenRevision) {
            seenRevision = table.revision();
            dropChanged(table);
        }
        EffectsDisplayConfig.EphemeraMode mode = EffectsDisplayConfig.ephemera();
        Minecraft mc = Minecraft.getMinecraft();
        if (mode == EffectsDisplayConfig.EphemeraMode.OFF || table.isEmpty() || mc.world == null) {
            lastDrawn = 0;
            lastQuads = 0;
            return;
        }
        ensureAtlas(mc);
        long t0 = System.nanoTime();
        Camera camera = event.getCamera();
        Vec3d cam = camera.getPosition();
        Frustum frustum = event.getFrustum();
        float pt = event.getPartialTick();
        boolean firstPerson = mc.gameSettings.thirdPersonView == 0;
        double maxDist = EffectsDisplayConfig.ephemeraDistance();
        double maxDist2 = maxDist * maxDist;

        int n = 0;
        table.ids(IDS);
        for (int k = 0, size = IDS.size(); k < size; k++) {
            Entity e = mc.world.getEntityByID(IDS.getInt(k));
            if (!(e instanceof EntityLivingBase le) || le.isDead || !le.isAddedToWorld() || le.getHealth() <= 0.0F
                    || le instanceof EntityPlayer p && p.isSpectator()) {
                continue;
            }
            boolean self = e == mc.player;
            if (mode == EffectsDisplayConfig.EphemeraMode.SELF && !self) {
                continue;
            }
            if (mc.player != null && le.isInvisibleToPlayer(mc.player)) {
                continue;
            }
            double d2 = le.getDistanceSq(cam.x, cam.y, cam.z);
            if (d2 > maxDist2) {
                continue;
            }
            EphemeraLook look = table.get(le.getEntityId());
            EphemeraStyle style = EphemeraStyles.of(look.type());
            double grow = style.extent() * look.scale() * Math.max(1.0F, le.height / EphemeraHost.Pose.STAND.vanillaHeight);
            if (frustum != null && !frustum.isBoundingBoxInFrustum(le.getEntityBoundingBox().grow(grow, grow + Math.abs(look.yOffset()), grow))) {
                continue;
            }
            if (n == candidates.length) {
                grow();
            }
            candidates[n] = le;
            candDist[n] = d2;
            candSelf[n] = self;
            order[n] = n;
            n++;
        }
        if (n == 0) {
            lastDrawn = 0;
            lastQuads = 0;
            record(System.nanoTime() - t0);
            return;
        }
        Arrays.sort(order, 0, n, (a, b) -> candSelf[a] != candSelf[b] ? (candSelf[a] ? -1 : 1)
                : Double.compare(candDist[a], candDist[b]));
        int limit = Math.min(n, EffectsDisplayConfig.ephemeraMaxVisible());

        long now = KuvaFxDirector.clockMs();
        EphemeraDraw d = DRAW;
        d.camX = cam.x;
        d.camY = cam.y;
        d.camZ = cam.z;
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        d.rightX = -left.x();
        d.rightY = -left.y();
        d.rightZ = -left.z();
        d.upX = up.x();
        d.upY = up.y();
        d.upZ = up.z();
        d.timeMs = now;
        d.time = (modelTicks + pt) * 0.05D;
        d.tier = tierOverride != null ? tierOverride : EphemeraTier.CONVERGED;
        d.emitScale = EffectsDisplayConfig.intensity().budgetScale;
        float daylight = (mc.world.getSunBrightness(pt) - 0.2F) / 0.8F;
        boolean additive = EffectsDisplayConfig.additiveGlow();

        STAGING.clearFrame();
        STAGING.additiveAllowed = additive;
        int kept = 0;
        int dropped = 0;
        for (int i = 0; i < limit; i++) {
            int idx = order[i];
            EntityLivingBase le = candidates[idx];
            boolean self = candSelf[idx];
            EphemeraLook look = table.get(le.getEntityId());
            EphemeraInstance inst = INSTANCES.get(le.getEntityId());
            if (inst == null || !inst.look.equals(look)) {
                inst = new EphemeraInstance(le.getEntityId(), look, EphemeraStyles.of(look.type()));
                INSTANCES.put(le.getEntityId(), inst);
            }
            EphemeraHost host = HOST.bind(le, pt, self).humanoid(humanoidArms(mc, le));
            inst.update(host, now, d.tier);
            inst.lastDrawnMs = now;
            // 倒地、处决、起身、消散时模型不在站着的位置上，挂点对不上，先收起来；
            // 趴着的姿态（冲刺游泳、爬行、鞘翅、激流、睡觉）同理，各款的层都是按站立的身高竖着排的
            float shown = inst.fade(!(le instanceof AbstractKuva kuva && kuva.getMercyState() != MercyState.NONE)
                    && !lying(le));
            if (shown <= 0.0F) {
                continue;
            }

            d.look = look;
            d.full = mode != EffectsDisplayConfig.EphemeraMode.REDUCED
                    && (self || candDist[idx] <= EphemeraTier.REDUCED_BEYOND * EphemeraTier.REDUCED_BEYOND);
            d.firstPersonSelf = self && firstPerson;
            // 1.12.2 的 getPosition 是按 posY + 0.5 取整的，和 1.20.1 的 blockPosition 差半格
            BlockPos at = new BlockPos(le);
            long cell = at.toLong();
            if (inst.snowCell != cell) {
                inst.snowCell = cell;
                inst.snowy = mc.world.getBiome(at).getTemperature(at) < 0.15F;
            }
            d.glowAlpha = EphemeraTier.glowAlpha(daylight, inst.snowy);
            STAGING.nearFade = d.firstPersonSelf ? NEAR_FADE : NEAR_FADE_THIRD;
            float dist = (float) Math.sqrt(candDist[idx]);
            float farFade = Math.min(1.0F, Math.max(0.0F, ((float) maxDist - dist) / 4.0F));
            STAGING.alphaMul = farFade * shown * (EntityHost.poseOf(le) == EphemeraHost.Pose.CROUCH ? SNEAK_ALPHA : 1.0F);
            try {
                inst.style.draw(inst, host, d);
                if (EphemeraTrace.on && self) {
                    EphemeraTrace.record(inst, host, le, pt, now);
                }
                if (inst.style.postGradient()) {
                    STAGING.gradePending(look.gradient(), look.color1(), look.color2(), (float) (host.x() - cam.x),
                            (float) (host.z() - cam.z), (now % 600_000L) / 1000.0F);
                }
            } catch (RuntimeException ex) {
                STAGING.discardPending();
                if (!failedOnce) {
                    failedOnce = true;
                    LogUtil.error("幻纹画法出错：" + look.type(), ex);
                }
                continue;
            }
            kept += STAGING.commit(d.full ? EphemeraTier.CAP_FULL : EphemeraTier.CAP_REDUCED);
            dropped += STAGING.lastDropped();
        }
        Arrays.fill(candidates, 0, n, null);

        submit(event.getPoseStack(), mc, additive);
        dropStale(now);
        lastDrawn = limit;
        lastQuads = kept;
        lastDropped = dropped;
        record(System.nanoTime() - t0);
    }

    private static Boolean ysm;

    /** 原版人形模型才按原版摆臂公式估手腕；YSM 这类换模型的、玄骸自己的动画一律退回包围盒估计点 */
    private static boolean humanoidArms(Minecraft mc, EntityLivingBase le) {
        if (ysm == null) {
            ysm = Services.platform().isModLoaded("yes_steve_model");
        }
        if (ysm) {
            return false;
        }
        return mc.getRenderManager().getEntityRenderObject(le) instanceof RenderLivingBase<?> r
                && r.getMainModel() instanceof ModelBiped;
    }

    private static boolean lying(EntityLivingBase le) {
        // 1.12.2 只剩鞘翅和睡觉；DYING 姿态对应血量见底
        EphemeraHost.Pose pose = EntityHost.poseOf(le);
        return pose == EphemeraHost.Pose.FLY || pose == EphemeraHost.Pose.SLEEP || le.getHealth() <= 0.0F;
    }

    private static void submit(PoseStack poseStack, Minecraft mc, boolean additive) {
        EphemeraStaging.Layer trans = STAGING.layer(EphemeraStaging.TRANSLUCENT);
        EphemeraStaging.Layer add = STAGING.layer(EphemeraStaging.ADDITIVE);
        if (trans.quads() == 0 && add.quads() == 0) {
            return;
        }
        MultiBufferSource.BufferSource buffers = MultiBufferSource.shared();
        Matrix4f m = poseStack.last().pose();
        // 同 KuvaStateFx：粒子阶段全局模型视图矩阵里可能已经乘了相机旋转，临时换成单位阵，免得转两次
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        try {
            flush(buffers, typeTranslucent(), trans, m, backToFront(trans));
            if (additive) {
                flush(buffers, typeAdd(), add, m, null);
            }
        } finally {
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /** order 不是 null 时按它给的面片顺序写，否则照批里的顺序 */
    private static void flush(MultiBufferSource.BufferSource buffers, RenderType type, EphemeraStaging.Layer l, Matrix4f m,
                              int[] order) {
        int quads = l.quads();
        if (quads == 0) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(type);
        float[] p = l.positions();
        int[] c = l.colors();
        float[] uv = l.uvs();
        for (int k = 0; k < quads; k++) {
            int first = (order != null ? order[k] : k) * 4;
            for (int v = first; v < first + 4; v++) {
                int argb = c[v];
                vc.vertex(m, p[v * 3], p[v * 3 + 1], p[v * 3 + 2])
                        .uv(uv[v * 2], uv[v * 2 + 1])
                        .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, argb >>> 24)
                        .uv2(0xF000F0)
                        .endVertex();
            }
        }
        buffers.endBatch(type);
    }

    /**
     * 半透明那批按四边形中心离相机由远到近的面片顺序（坐标已经减过相机），近处的暗托底不会被远处的盖住。
     * 只排序号、不动批里的数据；不用排时返回 null
     */
    private static int[] backToFront(EphemeraStaging.Layer l) {
        int n = l.quads();
        if (n < 2) {
            return null;
        }
        if (sortIdx.length < n) {
            sortIdx = new int[n * 2];
            sortKey = new float[n * 2];
        }
        float[] p = l.positions();
        for (int i = 0; i < n; i++) {
            int o = i * 12;
            float x = p[o] + p[o + 3] + p[o + 6] + p[o + 9], y = p[o + 1] + p[o + 4] + p[o + 7] + p[o + 10];
            float z = p[o + 2] + p[o + 5] + p[o + 8] + p[o + 11];
            sortIdx[i] = i;
            sortKey[i] = x * x + y * y + z * z;
        }
        final float[] key = sortKey;
        IntArrays.quickSort(sortIdx, 0, n, new AbstractIntComparator() {
            @Override
            public int compare(int a, int b) {
                return Float.compare(key[b], key[a]);
            }
        });
        return sortIdx;
    }

    static ResourceLocation atlas(Minecraft mc) {
        ensureAtlas(mc);
        return ATLAS;
    }

    private static void ensureAtlas(Minecraft mc) {
        if (atlasReady) {
            return;
        }
        atlasReady = true;
        int[] px = EphemeraSprites.generate();
        // 1.12.2：DynamicTexture 直接按 ARGB 存
        DynamicTexture tex = new DynamicTexture(EphemeraSprites.ATLAS, EphemeraSprites.ATLAS);
        System.arraycopy(px, 0, tex.getTextureData(), 0, EphemeraSprites.ATLAS * EphemeraSprites.ATLAS);
        tex.updateDynamicTexture();
        mc.getTextureManager().loadTexture(ATLAS, tex);
        // 上传时是最近邻，1.20.1 的渲染类型按线性过滤取这张图
        mc.getTextureManager().bindTexture(ATLAS);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private static void grow() {
        int cap = candidates.length * 2;
        candidates = Arrays.copyOf(candidates, cap);
        candDist = Arrays.copyOf(candDist, cap);
        candSelf = Arrays.copyOf(candSelf, cap);
        order = Arrays.copyOf(order, cap);
    }

    /** 表里卸下、换款、改了颜色的，丢掉留着的状态 */
    private static void dropChanged(EphemeraStateTable table) {
        INSTANCES.int2ObjectEntrySet().removeIf(en -> !table.get(en.getIntKey()).equals(en.getValue().look));
    }

    private static void dropStale(long now) {
        if (INSTANCES.size() > 0) {
            INSTANCES.values().removeIf(inst -> now - inst.lastDrawnMs > STALE_MS);
        }
    }

    public static void clearAll() {
        EphemeraStateTable.CLIENT.clear();
        INSTANCES.clear();
    }

    @SubscribeEvent(order = 20)
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    @SubscribeEvent(order = 1)
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isRemote) {
            clearAll();
        }
    }

    @SubscribeEvent(order = 11)
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isRemote) {
            EphemeraStateTable.CLIENT.remove(event.getEntity().getEntityId());
            INSTANCES.remove(event.getEntity().getEntityId());
        }
    }

    // ==================== 量耗时（开发命令读） ====================

    private static void record(long ns) {
        FRAME_NS[frameCursor] = ns;
        frameCursor = (frameCursor + 1) % STAT_FRAMES;
        frameCount = Math.min(STAT_FRAMES, frameCount + 1);
    }

    public static void resetStats() {
        frameCount = 0;
        frameCursor = 0;
    }

    /** 平均毫秒、最大毫秒、帧数、上一帧画了几个、几个四边形、砍掉几个 */
    public static String stats() {
        long sum = 0L;
        long max = 0L;
        for (int i = 0; i < frameCount; i++) {
            sum += FRAME_NS[i];
            max = Math.max(max, FRAME_NS[i]);
        }
        double avg = frameCount == 0 ? 0.0D : sum / (double) frameCount / 1.0E6D;
        return String.format("ephemera avg %.3f ms, max %.3f ms over %d frames; drawn %d, quads %d, trimmed %d, table %d, states %d",
                avg, max / 1.0E6D, frameCount, lastDrawn, lastQuads, lastDropped, EphemeraStateTable.CLIENT.size(),
                INSTANCES.size());
    }

    // ==================== 渲染状态 ====================

    static RenderType typeAdd() {
        if (typeAdd == null) {
            typeAdd = Types.createAdditive();
        }
        return typeAdd;
    }

    static RenderType typeTranslucent() {
        if (typeTranslucent == null) {
            typeTranslucent = Types.createTranslucent();
        }
        return typeTranslucent;
    }

    /** 1.12.2：状态在 GlPresets 里，那边绑的是方块图集，进状态后改绑幻纹自己的图集 */
    private static final class Types {
        static RenderType createAdditive() {
            return withAtlas(GlPresets.EPHEMERA_ADD);
        }

        static RenderType createTranslucent() {
            return withAtlas(GlPresets.EPHEMERA_TRANSLUCENT);
        }

        private static RenderType withAtlas(RenderType base) {
            return RenderType.create(base.name(), base.format(), base.mode(), base.bufferSize(), () -> {
                GlStateSnapshot s = base.state().enter();
                Minecraft.getMinecraft().getTextureManager().bindTexture(ATLAS);
                return s;
            });
        }
    }
}
