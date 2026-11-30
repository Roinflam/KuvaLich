package pers.roinflam.kuvalich.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.Mode;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;

import java.util.ArrayList;
import java.util.List;

/**
 * 自制粒子的两种渲染方式（原版的六种里没有加法混合）
 *
 * <ul>
 *   <li>{@link #ADDITIVE}：加法混合、不写深度，着色器 {@code kl_particle_add}（不按低透明度切掉、雾里熄灭而不是加雾色）。
 *       光点、火花、光环、印记都走它。</li>
 *   <li>{@link #SOFT}：普通透明混合、不写深度，着色器 {@code kl_particle_soft}（不切硬边）。雾和烟走它，
 *       雾团互相叠也不出硬边。</li>
 * </ul>
 *
 * <p>1.12.2：没有粒子渲染类型，也不用着色器。粒子照旧交给原版粒子引擎 tick（第 3 层，引擎不替它开批、不画），
 * 画在 {@code AFTER_PARTICLES} 阶段最前面，由这里自己按 {@link #SHEET_TRANSLUCENT}、{@link #SOFT}、{@link #ADDITIVE}
 * 的先后各攒一批：1.20.1 是原版类型先画、两个自定义类型按哈希排出 SOFT 在前。三种都用自拼的粒子图集。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class KuvaParticleRenderTypes {

    private static final int SRC_ALPHA = GL11.GL_SRC_ALPHA;
    private static final int ONE = GL11.GL_ONE;
    private static final int ZERO = GL11.GL_ZERO;
    private static final int ONE_MINUS_SRC_ALPHA = GL11.GL_ONE_MINUS_SRC_ALPHA;

    private KuvaParticleRenderTypes() {
    }

    // 1.12.2 的世界渲染末尾雾是关着的，三种都把雾打开（参数还是 setupFog 留下的）；加法的雾色换黑，等于随雾熄灭
    public static final RenderType ADDITIVE = create("kuvalich_particle_add", GlPresets.spec()
            .blend(true).blendFunc(SRC_ALPHA, ONE, SRC_ALPHA, ONE).alphaTest(false).depthMask(false)
            .fog(true).blackFog());
    public static final RenderType SOFT = create("kuvalich_particle_soft", GlPresets.spec()
            .blend(true).blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ZERO).alphaTest(false).depthMask(false)
            .fog(true));
    /** 原版 {@code PARTICLE_SHEET_TRANSLUCENT}：写深度，透明度低于 0.1 的片元丢掉（同原版粒子着色器） */
    public static final RenderType SHEET_TRANSLUCENT = create("kuvalich_particle_sheet_translucent", GlPresets.spec()
            .blend(true).blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)
            .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.1F).depthMask(true).fog(true));

    private static final RenderType[] ORDER = {SHEET_TRANSLUCENT, SOFT, ADDITIVE};

    private static final List<KuvaParticle> LIVE = new ArrayList<>();
    /** 最近一次有自制粒子被引擎 tick 时的预算计数；游戏暂停时引擎不 tick，它也跟着停 */
    private static int lastEngineTick;

    private static RenderType create(String name, GlPresets.Spec spec) {
        spec.texture(true).bind(KuvaSprites.ATLAS).lighting(false).lightmap(true).cull(false)
                .depthTest(true).depthFunc(GL11.GL_LEQUAL).white();
        return RenderType.create(name, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP, Mode.QUADS, 8192, spec);
    }

    static void track(KuvaParticle p) {
        LIVE.add(p);
    }

    static void ticked(int tick) {
        lastEngineTick = tick;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, stage = EventStage.AFTER_PARTICLES)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // 引擎清表（换世界）、满了挤掉最老的都不通知粒子：别的自制粒子已经 tick 过、它两 tick 没动就当不在了
        LIVE.removeIf(p -> !p.isAlive() || p.level() != mc.world || lastEngineTick - p.lastTicked > 2);
        if (LIVE.isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        Frustum frustum = event.getFrustum();
        float pt = event.getPartialTick();
        MultiBufferSource.BufferSource buffers = MultiBufferSource.shared();
        PoseStack.glPush(event.getPoseStack().last().pose());
        try {
            for (RenderType type : ORDER) {
                VertexConsumer vc = null;
                for (KuvaParticle p : LIVE) {
                    if (p.getRenderType() != type) {
                        continue;
                    }
                    // 同 Forge 1.20.1 粒子引擎的视锥剔除
                    if (frustum != null && p.shouldCull() && !frustum.isBoundingBoxInFrustum(p.getBoundingBox())) {
                        continue;
                    }
                    if (vc == null) {
                        vc = buffers.getBuffer(type);
                    }
                    p.render(vc, camera, pt);
                }
                if (vc != null) {
                    buffers.endBatch(type);
                }
            }
        } finally {
            PoseStack.glPop();
        }
    }

    @SubscribeEvent(order = 19)
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (Minecraft.getMinecraft().world == null && !LIVE.isEmpty()) {
            LIVE.clear();
        }
    }
}
