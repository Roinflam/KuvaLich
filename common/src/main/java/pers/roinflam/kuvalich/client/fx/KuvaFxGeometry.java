package pers.roinflam.kuvalich.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

/**
 * 加法发光的几何图元：环、弧、光柱、闪光、电弧、连线、大光晕、横向光晕、扫描环
 *
 * <p>位置都是世界坐标，可以用 {@code follow(entity, yFrac)} 跟随实体；颜色 0xRRGGBB；
 * 时间单位是毫秒。共有的收尾调用是 {@code .color(rgb).color2(rgb).alpha(a0, curve).life(ms).tier(t).core().add()}，
 * {@code add()} 返回 false 表示预算满了（或太远、强度选项不让画）。</p>
 *
 * <p>大的、软的光都交给这里：软边全靠顶点色插值（环、弧画成「内缘 0 → 中线 1 → 外缘 0」的两条带，圆盘按半径分圈），
 * 不用贴图，近看没有像素阶梯。渲染类型是位置 + 颜色、四边形、加法混合、不写深度、不剔背面，深度测试照常（会被方块挡住）；
 * 关掉加法发光时改普通透明混合。由导演在 {@code AFTER_WEATHER}（云和雨雪之后）推进完时间轴后同一帧调 {@link #render}，相机相对坐标，64 格外不画。</p>
 *
 * <p>加法混合时每个图元的透明度再乘
 * {@link KuvaFxDirector#additiveScale}（加进场景时按位置算一次，白天露天压暗），脚本不用自己乘。</p>
 */
public final class KuvaFxGeometry {

    /** 环、扫描环的分段数 */
    private static final int RING_SEGMENTS = 48;
    /** 圆盘的扇形数 */
    private static final int DISC_SEGMENTS = 24;
    /** 连线断开后两端回缩的时长 */
    private static final int TETHER_RETRACT_MS = 160;

    private static final List<Prim<?>> ACTIVE = new ArrayList<>();

    private static RenderType typeAdd;
    private static RenderType typeTranslucent;
    /** 每帧复用的绘制上下文（只在渲染线程用） */
    private static final Ctx CTX = new Ctx();

    private KuvaFxGeometry() {
    }

    /** 环 / 弧所在平面的法线的两种特殊取法 */
    public enum Normal {
        /** 水平（法线朝上） */
        UP,
        /** 朝相机 */
        CAMERA
    }

    /** 按毫秒年龄给出一个量（自定义透明度、尺寸曲线用） */
    @FunctionalInterface
    public interface MsFn {
        float at(float ageMs);
    }

    public static Ring ring(Vec3 center) {
        return new Ring(center);
    }

    public static Arc arc(Vec3 center) {
        return new Arc(center);
    }

    public static Column column(Vec3 base) {
        return new Column(base);
    }

    public static Flash flash(Vec3 center) {
        return new Flash(center);
    }

    public static Bolt bolt(Vec3 a, Vec3 b) {
        return new Bolt(a, b);
    }

    public static Comet comet(Vec3 a, Vec3 b, float rise) {
        return new Comet(a, b, rise);
    }

    public static Burst burst(Vec3 center, float radius, int count) {
        return new Burst(center, radius, count);
    }

    public static Plume plume(Vec3 center, float radius, boolean main) {
        return new Plume(center, radius, main);
    }

    public static Fireball fireball(Vec3 center, float radius, int count) {
        return new Fireball(center, radius, count);
    }

    public static Trail trail(Entity shell) {
        return new Trail(shell);
    }

    public static Flames flames(Vec3 center, float radius, int count) {
        return new Flames(center, radius, count);
    }

    public static Wave wave(Vec3 from, Vec3 to, float halfWidth, int travelMs) {
        return new Wave(from, to, halfWidth, travelMs);
    }

    public static Puddle puddle(Vec3 center, float radius) {
        return new Puddle(center, radius);
    }

    public static void nukor(Entity source, int branch, Vec3 start, Vec3 end, Supplier<Vec3> muzzle,
                             float heat, int life, boolean minimal) {
        // 一次照射共用一条带子，不能每个伤害包叠一条亮线。
        long now = KuvaFxDirector.clockMs();
        for (Prim<?> p : ACTIVE) {
            if (p instanceof NukorBeam beam && beam.source == source && beam.branch == branch
                    && now - beam.startMs < beam.lifeMs) {
                beam.redirect(start, end, muzzle, heat, now);
                return;
            }
        }
        new NukorBeam(source, branch, start, end, muzzle, heat, minimal)
                .life(life).alphaFn(age -> FxCurve.clamp01((life - age) / 46F)).rawAdditive(true).core().add();
    }

    public static Coil coil(Vec3 a, Vec3 b, float heat) {
        return new Coil(a, b, heat);
    }

    public static Tether tether(Vec3 a, Vec3... bs) {
        return new Tether(a, bs);
    }

    public static Glow glow(Vec3 center) {
        return new Glow(center);
    }

    public static Flare flare(Vec3 center) {
        return new Flare(center);
    }

    public static Scan scan(Entity entity) {
        return new Scan(entity);
    }

    /** 当前活跃的图元数 */
    public static int activeCount() {
        return ACTIVE.size();
    }

    static void clear() {
        ACTIVE.clear();
    }

    // ==================== 渲染 ====================

    /** 一帧的绘制上下文 */
    static final class Ctx {
        VertexConsumer vc;
        Matrix4f m;
        double cx, cy, cz;
        Vec3 left, up, look;
        float pt;
        float alphaMul;
        long now;

        void v(double x, double y, double z, int rgb, float a) {
            float aa = Mth.clamp(a * alphaMul, 0.0F, 1.0F);
            vc.vertex(m, (float) (x - cx), (float) (y - cy), (float) (z - cz))
                    .color(((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, aa)
                    .endVertex();
        }

        void quad(Vec3 p0, int c0, float a0, Vec3 p1, int c1, float a1, Vec3 p2, int c2, float a2, Vec3 p3, int c3, float a3) {
            v(p0.x, p0.y, p0.z, c0, a0);
            v(p1.x, p1.y, p1.z, c1, a1);
            v(p2.x, p2.y, p2.z, c2, a2);
            v(p3.x, p3.y, p3.z, c3, a3);
        }
    }

    static void render(RenderLevelStageEvent event, long now) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Camera cam = event.getCamera();
        boolean additive = EffectsDisplayConfig.additiveGlow() && KuvaParticleShaders.geometry() != null;
        RenderType type = additive ? typeAdd() : typeTranslucent();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        Ctx ctx = CTX;
        ctx.vc = buffers.getBuffer(type);
        ctx.m = event.getPoseStack().last().pose();
        Vec3 cp = cam.getPosition();
        ctx.cx = cp.x;
        ctx.cy = cp.y;
        ctx.cz = cp.z;
        ctx.left = new Vec3(cam.getLeftVector());
        ctx.up = new Vec3(cam.getUpVector());
        ctx.look = new Vec3(cam.getLookVector());
        ctx.pt = event.getPartialTick();
        ctx.alphaMul = additive ? 1.0F : 1.3F;
        ctx.now = now;

        // 天气阶段里原版已经把相机旋转乘进了全局模型视图矩阵（画云时压的栈，画完边界才弹），
        // 顶点又按事件给的姿态矩阵变换一遍就转了两次；这里临时把全局的换成单位阵，哪个阶段调都一样
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        try {
            double cull2 = KuvaFxDirector.LOD_CULL_DIST * KuvaFxDirector.LOD_CULL_DIST;
            boolean beams = false;
            Iterator<Prim<?>> it = ACTIVE.iterator();
            while (it.hasNext()) {
                Prim<?> p = it.next();
                float age = now - p.startMs;
                if (age >= p.lifeMs) {
                    it.remove();
                    continue;
                }
                if (p instanceof NukorBeam beam) {
                    beams = true;
                    Vec3 start = beam.posAt(ctx.pt);
                    if (start.distanceToSqr(cp) <= cull2) {
                        ctx.alphaMul = additive ? 1.0F : 1.3F;
                        beam.glow(ctx, Math.max(0.0F, age), start, additive);
                    }
                    continue;
                }
                Vec3 pos = p.posAt(ctx.pt);
                if (pos.distanceToSqr(cp) > cull2) {
                    continue;
                }
                if (p.surfaceOffset > 0) {
                    double distance = pos.distanceTo(cp);
                    if (distance > 0.001D) {
                        pos = pos.lerp(cp, Math.min(0.24D, p.surfaceOffset / distance));
                    }
                }
                ctx.alphaMul = additive ? p.addScale : 1.3F;
                p.draw(ctx, Math.max(0.0F, age), pos);
            }
            buffers.endBatch(type);
            // 加法混合无法压暗浅色背景，单独合成微波束以保留深红外沿。
            if (beams) {
                RenderType red = typeTranslucent();
                ctx.vc = buffers.getBuffer(red);
                ctx.alphaMul = 1;
                for (Prim<?> p : ACTIVE) {
                    if (!(p instanceof NukorBeam beam)) continue;
                    Vec3 start = beam.posAt(ctx.pt);
                    if (start.distanceToSqr(cp) <= cull2) {
                        beam.draw(ctx, Math.max(0L, now - beam.startMs), start);
                    }
                }
                buffers.endBatch(red);
            }
        } finally {
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static RenderType typeAdd() {
        if (typeAdd == null) {
            typeAdd = Types.createAdditive();
        }
        return typeAdd;
    }

    private static RenderType typeTranslucent() {
        if (typeTranslucent == null) {
            typeTranslucent = Types.createTranslucent();
        }
        return typeTranslucent;
    }

    /** 借 RenderType 的子类拿到受保护的渲染状态 */
    private static final class Types extends RenderType {
        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                      boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
        }

        static RenderType createAdditive() {
            return RenderType.create("kuvalich_fx_add", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    8192, false, false,
                    CompositeState.builder()
                            .setShaderState(new ShaderStateShard(KuvaParticleShaders::geometry))
                            .setTransparencyState(LIGHTNING_TRANSPARENCY)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .createCompositeState(false));
        }

        static RenderType createTranslucent() {
            return RenderType.create("kuvalich_fx_translucent", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    8192, false, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .createCompositeState(false));
        }
    }

    // ==================== 小工具 ====================

    private static Vec3 lerpPos(Entity e, float pt, float yFrac) {
        double x = Mth.lerp(pt, e.xOld, e.getX());
        double y = Mth.lerp(pt, e.yOld, e.getY()) + e.getBbHeight() * yFrac;
        double z = Mth.lerp(pt, e.zOld, e.getZ());
        return new Vec3(x, y, z);
    }

    /** 和法线 n 垂直的两个单位向量 */
    private static Vec3[] basis(Vec3 n) {
        Vec3 a = Math.abs(n.y) < 0.99D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 u = n.cross(a).normalize();
        Vec3 v = n.cross(u).normalize();
        return new Vec3[]{u, v};
    }

    private static int white(int rgb, float k) {
        return FxCurve.lerpColor(rgb, 0xFFFFFF, k);
    }

    /**
     * 圆盘：中心 → 内圈 → 边缘三圈，按 (半径比例, 颜色, alpha) 给。
     * 每帧都要画，所以直接按分量算顶点、不建 {@link Vec3}；上一段的终点角就是下一段的起点角
     */
    static void discAt(Ctx ctx, double x, double y, double z, float r,
                       int cCenter, float aCenter, float midFrac, int cMid, float aMid, int cEdge) {
        disc(ctx, new Vec3(x, y, z), ctx.left, ctx.up, r, cCenter, aCenter, midFrac, cMid, aMid, cEdge);
    }

    private static void disc(Ctx ctx, Vec3 c, Vec3 u, Vec3 v, float r,
                             int cCenter, float aCenter, float midFrac, int cMid, float aMid, int cEdge) {
        double step = Math.PI * 2.0D / DISC_SEGMENTS;
        double rm = r * midFrac;
        double cos0 = 1.0D, sin0 = 0.0D;
        for (int i = 0; i < DISC_SEGMENTS; i++) {
            double t1 = (i + 1) * step;
            double cos1 = Math.cos(t1), sin1 = Math.sin(t1);
            double d0x = u.x * cos0 + v.x * sin0, d0y = u.y * cos0 + v.y * sin0, d0z = u.z * cos0 + v.z * sin0;
            double d1x = u.x * cos1 + v.x * sin1, d1y = u.y * cos1 + v.y * sin1, d1z = u.z * cos1 + v.z * sin1;
            ctx.v(c.x, c.y, c.z, cCenter, aCenter);
            ctx.v(c.x, c.y, c.z, cCenter, aCenter);
            ctx.v(c.x + d1x * rm, c.y + d1y * rm, c.z + d1z * rm, cMid, aMid);
            ctx.v(c.x + d0x * rm, c.y + d0y * rm, c.z + d0z * rm, cMid, aMid);
            ctx.v(c.x + d0x * rm, c.y + d0y * rm, c.z + d0z * rm, cMid, aMid);
            ctx.v(c.x + d1x * rm, c.y + d1y * rm, c.z + d1z * rm, cMid, aMid);
            ctx.v(c.x + d1x * r, c.y + d1y * r, c.z + d1z * r, cEdge, 0.0F);
            ctx.v(c.x + d0x * r, c.y + d0y * r, c.z + d0z * r, cEdge, 0.0F);
            cos0 = cos1;
            sin0 = sin1;
        }
    }

    /** 软边圆环：内缘 0 → 中线 a → 外缘 0；和 {@link #disc} 一样按分量算，不建 {@link Vec3} */
    private static void softRing(Ctx ctx, Vec3 c, Vec3 u, Vec3 v, float r, float th, int rgb, float a, int innerRgb) {
        double ri = Math.max(0.0F, r - th * 0.5F), ro = r + th * 0.5F;
        double step = Math.PI * 2.0D / RING_SEGMENTS;
        double cos0 = 1.0D, sin0 = 0.0D;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double t1 = (i + 1) * step;
            double cos1 = Math.cos(t1), sin1 = Math.sin(t1);
            double d0x = u.x * cos0 + v.x * sin0, d0y = u.y * cos0 + v.y * sin0, d0z = u.z * cos0 + v.z * sin0;
            double d1x = u.x * cos1 + v.x * sin1, d1y = u.y * cos1 + v.y * sin1, d1z = u.z * cos1 + v.z * sin1;
            ctx.v(c.x + d0x * ri, c.y + d0y * ri, c.z + d0z * ri, innerRgb, 0.0F);
            ctx.v(c.x + d1x * ri, c.y + d1y * ri, c.z + d1z * ri, innerRgb, 0.0F);
            ctx.v(c.x + d1x * r, c.y + d1y * r, c.z + d1z * r, rgb, a);
            ctx.v(c.x + d0x * r, c.y + d0y * r, c.z + d0z * r, rgb, a);
            ctx.v(c.x + d0x * r, c.y + d0y * r, c.z + d0z * r, rgb, a);
            ctx.v(c.x + d1x * r, c.y + d1y * r, c.z + d1z * r, rgb, a);
            ctx.v(c.x + d1x * ro, c.y + d1y * ro, c.z + d1z * ro, rgb, 0.0F);
            ctx.v(c.x + d0x * ro, c.y + d0y * ro, c.z + d0z * ro, rgb, 0.0F);
            cos0 = cos1;
            sin0 = sin1;
        }
    }

    /** 朝相机的软边细带：两侧 0、中线 a */
    private static void softLine(Ctx ctx, Vec3 p, Vec3 q, float w, int rgb, float a) {
        Vec3 dir = q.subtract(p);
        if (dir.lengthSqr() < 1.0E-8D) {
            return;
        }
        Vec3 mid = p.add(q).scale(0.5D);
        Vec3 toCam = new Vec3(ctx.cx, ctx.cy, ctx.cz).subtract(mid);
        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1.0E-8D) {
            side = ctx.up;
        }
        side = side.normalize().scale(w * 0.5D);
        ctx.quad(p.subtract(side), rgb, 0.0F, q.subtract(side), rgb, 0.0F, q, rgb, a, p, rgb, a);
        ctx.quad(p, rgb, a, q, rgb, a, q.add(side), rgb, 0.0F, p.add(side), rgb, 0.0F);
    }

    /** 朝相机的软边细带（坐标直接给，不建向量）：两侧 0、中线最亮；两端颜色、透明度可以不同 */
    private static void softLineD(Ctx ctx, double ax, double ay, double az, double bx, double by, double bz,
                                  float w, int rgbA, float aA, int rgbB, float aB) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double mx = (ax + bx) * 0.5D - ctx.cx, my = (ay + by) * 0.5D - ctx.cy, mz = (az + bz) * 0.5D - ctx.cz;
        // 侧向 = 线方向 × 视线
        double sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
        double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1.0E-9D) {
            return;
        }
        double k = w * 0.5D / sl;
        sx *= k;
        sy *= k;
        sz *= k;
        ctx.v(ax - sx, ay - sy, az - sz, rgbA, 0.0F);
        ctx.v(bx - sx, by - sy, bz - sz, rgbB, 0.0F);
        ctx.v(bx, by, bz, rgbB, aB);
        ctx.v(ax, ay, az, rgbA, aA);
        ctx.v(ax, ay, az, rgbA, aA);
        ctx.v(bx, by, bz, rgbB, aB);
        ctx.v(bx + sx, by + sy, bz + sz, rgbB, 0.0F);
        ctx.v(ax + sx, ay + sy, az + sz, rgbA, 0.0F);
    }

    /** 由法线取一组平面基（写进 out[0..5]：u 的 xyz、v 的 xyz） */
    private static void planeBasis(Ctx ctx, Vec3 normalVec, Normal kind, double[] out) {
        if (normalVec != null) {
            Vec3[] b = basis(normalVec.normalize());
            out[0] = b[0].x;
            out[1] = b[0].y;
            out[2] = b[0].z;
            out[3] = b[1].x;
            out[4] = b[1].y;
            out[5] = b[1].z;
        } else if (kind == Normal.CAMERA) {
            out[0] = ctx.left.x;
            out[1] = ctx.left.y;
            out[2] = ctx.left.z;
            out[3] = ctx.up.x;
            out[4] = ctx.up.y;
            out[5] = ctx.up.z;
        } else {
            out[0] = 1.0D;
            out[1] = 0.0D;
            out[2] = 0.0D;
            out[3] = 0.0D;
            out[4] = 0.0D;
            out[5] = 1.0D;
        }
    }

    /** 0~1 之间的确定性伪随机（电弧抖动用：同样的输入同样的结果，不建随机数对象） */
    private static float hash01(int a, int b) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    // ==================== 图元 ====================

    /** 所有图元共有的参数 */
    public abstract static class Prim<T extends Prim<T>> {
        Vec3 pos;
        Entity followEntity;
        Supplier<Vec3> anchor;
        float followYFrac;
        int color = 0xFFFFFF;
        int color2 = -1;
        float alpha0 = 1.0F;
        FxCurve alphaCurve = FxCurve.FADE_SQ;
        MsFn alphaFn;
        int lifeMs = 400;
        FxTier tier = FxTier.B;
        boolean tierSet;
        boolean core;
        long startMs;
        /** 加法混合时额外乘的系数（白天露天压暗，加进场景时按位置算一次） */
        float addScale = 1.0F;
        boolean rawAdditive;
        float surfaceOffset;

        Prim(Vec3 pos) {
            this.pos = pos;
        }

        @SuppressWarnings("unchecked")
        private T self() {
            return (T) this;
        }

        /** 位置跟随实体，{@code yFrac} 是身体高度的比例（0 脚、1 头顶） */
        public T follow(Entity e, float yFrac) {
            this.followEntity = e;
            this.followYFrac = yFrac;
            return self();
        }

        public T anchor(Supplier<Vec3> source) {
            this.anchor = source;
            return self();
        }

        public T color(int rgb) {
            this.color = rgb;
            return self();
        }

        /** 结束颜色，寿命内从 {@link #color} 插过来 */
        public T color2(int rgb) {
            this.color2 = rgb;
            return self();
        }

        public T alpha(float a0, FxCurve curve) {
            this.alpha0 = a0;
            this.alphaCurve = curve;
            return self();
        }

        /** 自定义透明度：按毫秒年龄直接给出 alpha（盖过 {@link #alpha}），预兆的心跳、绷紧这类多段变化用 */
        public T alphaFn(MsFn fn) {
            this.alphaFn = fn;
            return self();
        }

        /** 寿命（毫秒） */
        public T life(int ms) {
            this.lifeMs = Math.max(1, ms);
            return self();
        }

        public T tier(FxTier t) {
            this.tier = t;
            this.tierSet = true;
            return self();
        }

        /** 核心层：远处、预算紧时也保留 */
        public T core() {
            this.core = true;
            return self();
        }

        /** 贴着厚甲外沿显示，沿相机射线修正深度，保留实体接触点的屏幕位置。 */
        public T surface(float offset) {
            this.surfaceOffset = offset;
            return self();
        }

        /** 加法混合时不乘白天补偿 */
        public T rawAdditive(boolean raw) {
            this.rawAdditive = raw;
            return self();
        }

        /** 按条件标核心层（从粒子参数转过来时用） */
        public T coreIf(boolean c) {
            this.core |= c;
            return self();
        }

        /** 加进场景；预算满了返回 false */
        public boolean add() {
            if (!supported()) {
                return false;
            }
            FxTimeline tl = KuvaFxDirector.current();
            if (!tierSet && tl != null) {
                tier = tl.tier();
            }
            if (!FxBudget.tryGeometry(tier, core, posAt(1.0F))) {
                return false;
            }
            startMs = KuvaFxDirector.clockMs();
            Vec3 at = posAt(1.0F);
            addScale = rawAdditive ? 1.0F : KuvaFxDirector.additiveScale(at.x, at.y, at.z);
            ACTIVE.add(this);
            if (tl != null) {
                tl.geometryCount++;
            }
            return true;
        }

        boolean supported() {
            return true;
        }

        Vec3 posAt(float pt) {
            if (anchor != null) return anchor.get();
            if (followEntity != null && !followEntity.isRemoved()) {
                pos = lerpPos(followEntity, pt, followYFrac);
            }
            return pos;
        }

        float alphaAt(float ageMs) {
            return alphaFn != null ? alphaFn.at(ageMs) : alpha0 * alphaCurve.eval(ageMs, lifeMs);
        }

        int colorAt(float ageMs) {
            return color2 < 0 ? color : FxCurve.lerpColor(color, color2, ageMs / lifeMs);
        }

        abstract void draw(Ctx ctx, float ageMs, Vec3 p);
    }

    /** 击中处的短刃光。切向和弯曲方向是世界坐标，镜头移动时不会跟着平转。 */
    public static MeleeEdge meleeEdge(Vec3 hit, Vec3 tangent, Vec3 across, float span, float curve,
                                      float width, int hot) {
        return new MeleeEdge(hit, tangent, across, span, curve, width, hot);
    }

    public static final class MeleeEdge extends Prim<MeleeEdge> {
        private final Vec3 tangent, across, depth;
        private final float span, curve, width;
        private final int hot;
        // 两个相邻的菱形截面，只有投影到屏幕上的亮丝需要随相机调整。
        private final double[] a = new double[12], b = new double[12];

        private MeleeEdge(Vec3 p, Vec3 tangent, Vec3 across, float span, float curve, float width, int hot) {
            super(p);
            this.tangent = tangent.normalize();
            this.depth = tangent.cross(across).normalize();
            this.across = depth.cross(this.tangent);
            this.span = span;
            this.curve = curve;
            this.width = width;
            this.hot = hot;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float t = FxCurve.clamp01(age / lifeMs);
            float alpha = alphaAt(age);
            if (alpha < 0.005F) {
                return;
            }
            // 第一帧锋线已经碰到目标。前沿先伸出去，后沿迟一些追上。
            double lead = 0.62 + 0.38 * FxCurve.easeOutCubic(Math.min(1.0F, t * 3.6F));
            double tail = t * t * 0.84;
            int steps = Math.abs(curve) < 0.12F ? 10 : 18;
            int hue = colorAt(age);
            double[] prev = a, next = b;
            float old = 0, oldTip = 0;
            for (int i = 0; i <= steps; i++) {
                double f = (double) i / steps;
                double u = tail + (lead - tail) * f;
                double q = u * 2 - 1;
                double arc = curve * q * q;
                double x = p.x + tangent.x * (q * span * 0.5) + across.x * arc;
                double y = p.y + tangent.y * (q * span * 0.5) + across.y * arc;
                double z = p.z + tangent.z * (q * span * 0.5) + across.z * arc;
                double slope = 4 * curve * q / span;
                double k = 1 / Math.sqrt(1 + slope * slope);
                double nx = (across.x - tangent.x * slope) * k;
                double ny = (across.y - tangent.y * slope) * k;
                double nz = (across.z - tangent.z * slope) * k;
                float shape = (float) Math.sqrt(4 * f * (1 - f));
                float flow = Mth.sin((float) (u * 19 - t * 14));
                double r = width * shape * (1 - t * 0.58) * (1 + flow * 0.13);
                double lift = r * (0.33 + 0.13 * Mth.sin((float) (u * 9 - t * 8)));
                next[0] = x;
                next[1] = y;
                next[2] = z;
                next[3] = x - nx * r * 0.38 + depth.x * lift;
                next[4] = y - ny * r * 0.38 + depth.y * lift;
                next[5] = z - nz * r * 0.38 + depth.z * lift;
                next[6] = x - nx * r;
                next[7] = y - ny * r;
                next[8] = z - nz * r;
                next[9] = x - nx * r * 0.63 - depth.x * lift;
                next[10] = y - ny * r * 0.63 - depth.y * lift;
                next[11] = z - nz * r * 0.63 - depth.z * lift;
                float bright = shape * alpha * (0.82F + flow * 0.18F);
                float tip = shape * alpha * (0.61F + 0.39F * Math.max(0, 1 - 5 * (float) Math.abs(u - t * 1.48)));
                if (i != 0) {
                    facet(ctx, prev, next, 0, 3, hue, old, bright, 0.28F, 0.43F);
                    facet(ctx, prev, next, 3, 6, hue, old, bright, 0.43F, 0.0F);
                    facet(ctx, prev, next, 6, 9, hue, old, bright, 0.0F, 0.21F);
                    facet(ctx, prev, next, 9, 0, hue, old, bright, 0.21F, 0.10F);
                    softLineD(ctx, prev[0], prev[1], prev[2], x, y, z, width * 0.69F,
                            hue, old * 0.54F, hue, bright * 0.54F);
                    softLineD(ctx, prev[0], prev[1], prev[2], x, y, z, width * 0.19F,
                            hot, oldTip, hot, tip);
                    softLineD(ctx, prev[3], prev[4], prev[5], next[3], next[4], next[5],
                            width * 0.076F, hue, old * 0.55F, hot, bright * 0.45F);
                }
                old = bright;
                oldTip = tip;
                double[] swap = prev;
                prev = next;
                next = swap;
            }
        }

        private static void facet(Ctx ctx, double[] prev, double[] next, int i, int j, int hue,
                                  float old, float bright, float inner, float outer) {
            ctx.v(prev[i], prev[i + 1], prev[i + 2], hue, old * inner);
            ctx.v(next[i], next[i + 1], next[i + 2], hue, bright * inner);
            ctx.v(next[j], next[j + 1], next[j + 2], hue, bright * outer);
            ctx.v(prev[j], prev[j + 1], prev[j + 2], hue, old * outer);
        }
    }

    /** 从落点分叉的地裂，裂缝走到外圈之后才迸出尖芒。 */
    public static GroundSplit groundSplit(Vec3 feet, float radius, boolean charged, int hot) {
        return new GroundSplit(feet, radius, charged, hot);
    }

    public static final class GroundSplit extends Prim<GroundSplit> {
        private final float radius;
        private final boolean charged;
        private final int hot;
        private final Vec3[] spokes;

        private GroundSplit(Vec3 feet, float radius, boolean charged, int hot) {
            super(feet);
            this.radius = radius;
            this.charged = charged;
            this.hot = hot;
            this.spokes = new Vec3[charged ? 10 : 7];
            double phase = (KuvaFxDirector.clockMs() % 641L) * 0.009D;
            for (int i = 0; i < spokes.length; i++) {
                double a = phase + i * Math.PI * 2 / spokes.length + 0.13 * Math.sin(i * 4.3);
                double r = radius * (0.88 + 0.12 * Math.sin(i * 1.74 + phase));
                spokes[i] = new Vec3(Math.cos(a) * r, r * (0.48 + 0.27 * Math.cos(i * 3.86)), Math.sin(a) * r);
            }
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float t = FxCurve.clamp01(age / lifeMs);
            float a = alphaAt(age);
            if (a < 0.005F) {
                return;
            }
            int hue = colorAt(age);
            double y = p.y;
            for (int i = 0; i < spokes.length; i++) {
                Vec3 v = spokes[i];
                float phase = FxCurve.clamp01(t - 0.027F * (i % 3));
                float k = FxCurve.easeOutCubic(Math.min(1, phase * 2.7F));
                if (k < 0.02F) {
                    continue;
                }
                double x = v.x * k, z = v.z * k;
                double bend = (i % 2 == 0 ? 0.125 : -0.105);
                double jx = p.x + x * 0.54 - z * bend, jz = p.z + z * 0.54 + x * bend;
                double ex = p.x + x, ez = p.z + z;
                float width = radius * (0.084F - 0.053F * t);
                softLineD(ctx, p.x + x * 0.17, y, p.z + z * 0.17, jx, y, jz,
                        width, hot, a * 0.55F, hue, a);
                softLineD(ctx, jx, y, jz, ex, y, ez, width * 0.68F, hue, a, hot, 0);
                softLineD(ctx, jx, y, jz, p.x + x * 0.79 - z * bend * 2.5, y, p.z + z * 0.79 + x * bend * 2.5,
                        width * 0.4F, hot, a * 0.8F, hue, 0);
                float rise = FxCurve.clamp01((phase - 0.08F) * 1.45F);
                if (rise <= 0 || rise >= 1 || (!charged && (i & 1) != 0)) {
                    continue;
                }
                double h = v.y * (charged ? 1.35 : 0.85) * FxCurve.easeOutCubic(rise);
                double tx = ex + x * (rise * 0.34), tz = ez + z * (rise * 0.34);
                double sy = y + h * rise * rise;
                float glow = a * (1 - rise);
                softLineD(ctx, jx, sy, jz, tx, y + h, tz, radius * 0.14F, hue, glow, hue, 0);
                softLineD(ctx, jx, sy, jz, tx, y + h, tz, radius * 0.042F, hot, glow, hot, 0);
            }
        }
    }

    /** 热浪从爆心卷出。先张开，再由根部烧空，最后只留弯曲的金色前沿。 */
    public static final class Plume extends Prim<Plume> {
        private final Vec3[] rays;
        private final float radius;
        private final double phase;

        Plume(Vec3 point, float radius, boolean main) {
            super(point);
            this.radius = radius;
            phase = (0.011 * KuvaFxDirector.clockMs() + point.x - point.z) % (2 * Math.PI);
            rays = new Vec3[main ? 13 : 7];
            for (int i = 0; i < rays.length; i++) {
                double a = phase + i * Math.PI * 2 / rays.length;
                double h = 0.12 + 0.33 * Math.sin(3.6 * i - phase) + (i % 3 == 0 ? 0.46 : 0);
                double r = (0.81 + 0.17 * Math.sin(13.5 * i + phase)) * (1 - 0.38 * h);
                rays[i] = new Vec3(r * Math.cos(a), h, r * Math.sin(a)).scale(radius);
            }
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float t = FxCurve.clamp01(age / lifeMs);
            float alpha = alphaAt(age);
            int hue = colorAt(age);
            for (int j = 0; j < rays.length; j++) {
                Vec3 v = rays[j];
                float u = FxCurve.clamp01(t * (1.0F + (j % 4) * 0.084F) - (j % 3) * 0.032F);
                if (u == 0 || u == 1) continue;
                double front = 0.09 + 0.91 * FxCurve.easeOutCubic(u);
                double back = u * u * 0.96;
                double x = 0, y = 0, z = 0;
                float prev = 0;
                for (int i = 0; i <= 8; i++) {
                    float f = i * 0.125F;
                    double r = back + f * (front - back);
                    double angle = 5.3 * r - u * 6 + phase + j * 1.75;
                    double drift = r * (Math.sin(angle) * 0.18 + Math.sin(2.66 * angle) * 0.058);
                    double nx = p.x + v.x * r - v.z * drift;
                    double ny = p.y + v.y * r + radius * (0.13 * Math.cos(angle) * r + 0.21 * u * u);
                    double nz = p.z + v.z * r + v.x * drift;
                    float bright = (float) (alpha * Math.sqrt(4 * f * (1 - f)) * (0.78 + 0.21 * Math.cos(angle)));
                    if (i > 0) {
                        float w = (float) (radius * (1.12 - f * 0.75) * (1 - u * 0.69) * (0.48 + 0.11 * Math.sin(angle)));
                        softLineD(ctx, x, y, z, nx, ny, nz, w, hue, prev * 0.72F, hue, bright * 0.72F);
                        softLineD(ctx, x, y, z, nx, ny, nz, w * 0.37F, FxPalette.HEAT_EDGE, prev, FxPalette.ACCENT, bright);
                        softLineD(ctx, x, y, z, nx, ny, nz, w * 0.084F, FxPalette.ACCENT, prev, FxPalette.HEAT_CORE, bright);
                    }
                    x = nx;
                    y = ny;
                    z = nz;
                    prev = bright;
                }
            }
        }
    }

    /** 一束飞散的火丝共用一次预算。方向只算一次，细尖端先飞出，尾部随后追上。 */
    public static final class Burst extends Prim<Burst> {
        private final Vec3[] rays;
        private final float size;

        Burst(Vec3 p, float size, int count) {
            super(p);
            this.size = size;
            rays = new Vec3[Mth.clamp(count, 1, 32)];
            double phase = (p.x + p.z + KuvaFxDirector.clockMs() * 0.01) % (2 * Math.PI);
            for (int i = 0; i < rays.length; i++) {
                double angle = phase + i * 2.399963;
                double h = (i + 0.5) / rays.length * 1.62 - 0.63;
                double radius = Math.sqrt(1 - h * h);
                double reach = size * (0.74 + 0.26 * Math.cos(i * 4.7 + phase));
                rays[i] = new Vec3(Math.cos(angle) * radius, h, Math.sin(angle) * radius).scale(reach);
            }
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float t = Mth.clamp(age / lifeMs, 0, 1);
            float head = 1 - (1 - t) * (1 - t);
            float tail = head * (0.09F + t * 0.91F);
            float alpha = alphaAt(age);
            int hue = colorAt(age);
            for (int i = 0; i < rays.length; i++) {
                Vec3 ray = rays[i];
                float width = (0.028F + size * (i % 4 == 0 ? 0.049F : 0.022F)) * (1 - t * 0.72F);
                double x = p.x + ray.x * head, z = p.z + ray.z * head;
                double y = p.y + ray.y * head - size * t * t * 0.20;
                double bx = p.x + ray.x * tail, bz = p.z + ray.z * tail;
                double by = p.y + ray.y * tail - size * tail * tail * 0.085;
                softLineD(ctx, bx, by, bz, x, y, z, width, FxPalette.KUVA, 0, hue, alpha);
                softLineD(ctx, bx, by, bz, x, y, z, width * 0.26F, hue, 0, FxPalette.HEAT_CORE, alpha);
            }
        }
    }

    /** 火团先沿地面铺开，较热的内层从背面翻上来，边缘散成不连续的卷须。 */
    public static final class Fireball extends Prim<Fireball> {
        private final float extent;
        private final double seed;
        private final Vec3[] lobes;
        private float lift;
        private int hot = 0xFFF2CE, mid = 0xFFA641, rim = 0xF44D11, dark = 0x8A1F08;

        Fireball(Vec3 point, float radius, int count) {
            super(point);
            extent = radius;
            seed = point.z - point.x + KuvaFxDirector.clockMs() * .007;
            lobes = new Vec3[count];
            for (int i = 0; i < count; i++) {
                double a = seed + 2.399963 * i;
                double r = .44 + .25 * Math.sin(seed + i * 4.13);
                lobes[i] = new Vec3(r * Math.cos(a), .11 + .09 * Math.cos(1.72 * i + seed), r * Math.sin(a));
            }
        }

        /** 0 贴地铺开，1 堆成半球；负值连下半球也铺满，给空中炸开的用。 */
        public Fireball dome(float k) {
            float bulge = Math.abs(k);
            for (int i = 0; i < lobes.length; i++) {
                Vec3 d = lobes[i];
                double flat = Math.sqrt(d.x * d.x + d.z * d.z);
                double top = Math.sqrt(Math.max(0, .62 - flat * flat)) * (k < 0 && i % 2 == 1 ? -1 : 1);
                double pull = 1 - .35 * bulge;
                lobes[i] = new Vec3(d.x * pull, d.y + (top - d.y) * bulge, d.z * pull);
            }
            return this;
        }

        public Fireball lift(float rise) {
            lift = rise;
            return this;
        }

        public Fireball palette(int hot, int mid, int rim, int dark) {
            this.hot = hot;
            this.mid = mid;
            this.rim = rim;
            this.dark = dark;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 origin) {
            float t = FxCurve.clamp01(age / lifeMs);
            for (int i = 0; i < lobes.length; i++) {
                Vec3 d = lobes[i];
                float u = (t - (i % 4) * .035F) * (1.05F + (i % 3) * .06F);
                if (u <= 0 || u >= 1) continue;
                double phase = seed + i * 2.07 + u * 5.8;
                double curl = Math.sin(phase) * .115 * u;
                float lead = FxCurve.easeOutCubic(u);
                double x = (d.x * lead + d.z * curl) * extent;
                double z = (d.z * lead - d.x * curl) * extent;
                double y = (.021 + d.y * u + .062 * lead * (1 + Math.sin(phase)) + lift * u * u) * extent;
                float size = (float) ((.14 + Math.min(.3, Math.abs(d.y)) * .72) * extent * (.42 + lead) * (1 - .53 * u));
                float power = alphaAt(age) * (1 - u * u) * Math.min(1, 8 * u);
                Vec3 c = origin.add(x, y, z);
                disc(ctx, c, ctx.left, ctx.up, size, mid, .89F * power, .44F, rim, .59F * power, dark);
                double dx = (.35 * d.x + .24 * Math.cos(phase)) * size;
                double dz = (.35 * d.z + .24 * Math.sin(phase)) * size;
                Vec3 core = c.add(dx, (.4 - u) * size, dz);
                disc(ctx, core, ctx.left, ctx.up, size * .68F, hot, power * .79F * (1 - u),
                        .31F, mid, power * .47F, rim);
            }
        }
    }

    /** 跟着弹体的亮头和余迹。弹体没了以后余迹自己烧完，不占着名额等寿命到点。 */
    public static final class Trail extends Prim<Trail> {
        private static final int SAMPLES = 20;
        private final Entity shell;
        private final double[] xs = new double[SAMPLES], ys = new double[SAMPLES], zs = new double[SAMPLES];
        private final long[] stamps = new long[SAMPLES];
        private int next, stored;
        private long gone = -1;
        private float width = 0.1F, head = 0.3F;
        private int span = 240, core = FxPalette.HEAT_CORE;
        private float blink;
        private double clear = 1.4;

        Trail(Entity shell) {
            super(shell.position());
            this.shell = shell;
            follow(shell, 0.5F);
            lifeMs = 6000;
        }

        public Trail width(float value) {
            width = value;
            return this;
        }

        public Trail head(float size, int rgb) {
            head = size;
            core = rgb;
            return this;
        }

        public Trail span(int ms) {
            span = ms;
            return this;
        }

        /** 每秒闪几次。榴弹上的信号灯用。 */
        public Trail blink(float hz) {
            blink = hz;
            return this;
        }

        /** 离镜头多近以内不画。第一人称自己打出去的弹体从眼睛出发，近处交给枪口那一段。 */
        public Trail clear(double blocks) {
            clear = blocks;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            boolean alive = !shell.isRemoved();
            if (alive) {
                int last = (next + SAMPLES - 1) % SAMPLES;
                double dx = p.x - xs[last], dy = p.y - ys[last], dz = p.z - zs[last];
                if (stored == 0 || dx * dx + dy * dy + dz * dz > 0.09) {
                    xs[next] = p.x;
                    ys[next] = p.y;
                    zs[next] = p.z;
                    stamps[next] = ctx.now;
                    next = (next + 1) % SAMPLES;
                    stored = Math.min(SAMPLES, stored + 1);
                }
            } else if (gone < 0) {
                gone = ctx.now;
            }
            if (gone >= 0 && ctx.now - gone > span) {
                lifeMs = (int) age;
                return;
            }
            float a = alphaAt(age);
            int rgb = color, tail = color2 < 0 ? color : color2;
            double px = p.x, py = p.y, pz = p.z;
            float pa = alive ? a * near(ctx, px, py, pz) : 0;
            if (!alive && stored > 0) {
                int last = (next + SAMPLES - 1) % SAMPLES;
                px = xs[last];
                py = ys[last];
                pz = zs[last];
                pa = a * Math.max(0, 1 - (ctx.now - stamps[last]) / (float) span) * near(ctx, px, py, pz);
            }
            for (int i = 1; i <= stored; i++) {
                int k = (next + SAMPLES - i) % SAMPLES;
                float f = (ctx.now - stamps[k]) / (float) span;
                if (f >= 1) break;
                float na = a * (1 - f) * (1 - f) * near(ctx, xs[k], ys[k], zs[k]);
                float w = width * (1 - 0.6F * f);
                softLineD(ctx, px, py, pz, xs[k], ys[k], zs[k], w * 2.6F, rgb, pa * 0.45F, tail, na * 0.45F);
                softLineD(ctx, px, py, pz, xs[k], ys[k], zs[k], w, core, pa, rgb, na);
                px = xs[k];
                py = ys[k];
                pz = zs[k];
                pa = na;
            }
            if (!alive) return;
            float lit = a * near(ctx, p.x, p.y, p.z);
            if (blink > 0) lit *= 0.35F + 0.65F * (Math.sin(age * blink * 0.00628F) > 0 ? 1 : 0);
            if (lit > 0.01F) disc(ctx, p, ctx.left, ctx.up, head, core, lit, 0.4F, rgb, lit * 0.6F, tail);
        }

        private float near(Ctx ctx, double x, double y, double z) {
            double dx = x - ctx.cx, dy = y - ctx.cy, dz = z - ctx.cz;
            return (float) Mth.clamp((Math.sqrt(dx * dx + dy * dy + dz * dz) - clear) / 1.2, 0, 1);
        }
    }

    /** 贴地往前推的一道月牙形波墙，中间领先、两翼拖后，走到终点就塌下去。 */
    public static final class Wave extends Prim<Wave> {
        private static final int SPAN = 10;
        private final Vec3 path;
        private final double length, sideX, sideZ;
        private final float half;
        private final int travelMs;
        private float tall = 1.4F;
        private int crest = 0xFFFFFF;

        Wave(Vec3 from, Vec3 to, float halfWidth, int travelMs) {
            super(from);
            path = to.subtract(from);
            length = Math.max(1.0E-4, path.length());
            double flat = Math.max(1.0E-4, Math.hypot(path.x, path.z));
            sideX = -path.z / flat;
            sideZ = path.x / flat;
            half = halfWidth;
            this.travelMs = Math.max(1, travelMs);
        }

        public Wave tall(float height) {
            tall = height;
            return this;
        }

        /** 贴地那一道亮边的颜色 */
        public Wave crest(int rgb) {
            crest = rgb;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float a = alphaAt(age);
            if (a <= 0.002F) return;
            float k = Math.min(1, age / travelMs);
            float rise = Math.min(1, age / 90F);
            float sink = age <= travelMs ? 1 : Math.max(0, 1 - (age - travelMs) / Math.max(1F, lifeMs - travelMs));
            int rgb = colorAt(age);
            double fx = path.x / length, fy = path.y / length, fz = path.z / length;
            double hx = p.x + path.x * k, hy = p.y + path.y * k + 0.05, hz = p.z + path.z * k;
            double tail = Math.min(length * k, 3.4);
            double px = 0, py = 0, pz = 0;
            float ph = 0, pa = 0;
            for (int i = 0; i <= SPAN; i++) {
                float s = i * 2F / SPAN - 1;
                double back = 0.6 * half * s * s;
                double x = hx + sideX * s * half - fx * back, y = hy - fy * back, z = hz + sideZ * s * half - fz * back;
                float h = tall * rise * sink * (1 - 0.5F * s * s) * (0.82F + 0.18F * (float) Math.sin(age * 0.021 + i * 1.7));
                float glow = a * (1 - 0.55F * s * s);
                if (i > 0) {
                    ctx.v(px, py, pz, crest, pa);
                    ctx.v(x, y, z, crest, glow);
                    ctx.v(x, y + h * 0.4, z, rgb, glow * 0.75F);
                    ctx.v(px, py + ph * 0.4, pz, rgb, pa * 0.75F);
                    ctx.v(px, py + ph * 0.4, pz, rgb, pa * 0.75F);
                    ctx.v(x, y + h * 0.4, z, rgb, glow * 0.75F);
                    ctx.v(x, y + h, z, rgb, 0);
                    ctx.v(px, py + ph, pz, rgb, 0);
                }
                if ((i & 1) == 1) {
                    // 波墙从侧面看只有一条线，沿着墙补几团朝相机的光才有厚度
                    disc(ctx, new Vec3(x, y + h * 0.42, z), ctx.left, ctx.up, h * 0.62F,
                            crest, glow * 0.5F, 0.42F, rgb, glow * 0.3F, rgb);
                    if (tail > 0.3) {
                        softLineD(ctx, x, y + 0.03, z, x - fx * tail, y + 0.03 - fy * tail, z - fz * tail,
                                0.46F, rgb, glow * 0.6F * sink, rgb, 0);
                    }
                }
                px = x;
                py = y;
                pz = z;
                ph = h;
                pa = glow;
            }
        }
    }

    /** 贴地的一摊，边缘不规则、慢慢蠕动，外沿停在给定半径上。 */
    public static final class Puddle extends Prim<Puddle> {
        private static final int SEGS = 28;
        private final float radius;
        private final double seed;
        private int rim = 0xFFFFFF;

        Puddle(Vec3 center, float radius) {
            super(center);
            this.radius = radius;
            seed = (center.x * 1.3 + center.z * 2.1) % (Math.PI * 2);
        }

        public Puddle rim(int rgb) {
            rim = rgb;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float a = alphaAt(age);
            if (a <= 0.002F) return;
            float grow = FxCurve.OUT_QUART.eval(FxCurve.clamp01(age / 320F));
            float pulse = 0.85F + 0.15F * (float) Math.sin(age * 0.006);
            int rgb = colorAt(age);
            double y = c.y + 0.04;
            double pc = 0, ps = 0, pr = 0;
            for (int i = 0; i <= SEGS; i++) {
                double t = i * Math.PI * 2 / SEGS;
                double r = radius * grow * (0.9 + 0.07 * Math.sin(3 * t + seed + age * 0.0012)
                        + 0.03 * Math.sin(7 * t - seed * 2 - age * 0.002));
                double cos = Math.cos(t), sin = Math.sin(t);
                if (i > 0) {
                    double pm = pr * 0.76, m = r * 0.76, po = pr * 1.05, o = r * 1.05;
                    ctx.v(c.x, y, c.z, rgb, a * 0.3F);
                    ctx.v(c.x, y, c.z, rgb, a * 0.3F);
                    ctx.v(c.x + cos * m, y, c.z + sin * m, rgb, a * 0.42F);
                    ctx.v(c.x + pc * pm, y, c.z + ps * pm, rgb, a * 0.42F);
                    ctx.v(c.x + pc * pm, y, c.z + ps * pm, rgb, a * 0.42F);
                    ctx.v(c.x + cos * m, y, c.z + sin * m, rgb, a * 0.42F);
                    ctx.v(c.x + cos * r, y, c.z + sin * r, rim, a * pulse);
                    ctx.v(c.x + pc * pr, y, c.z + ps * pr, rim, a * pulse);
                    ctx.v(c.x + pc * pr, y, c.z + ps * pr, rim, a * pulse);
                    ctx.v(c.x + cos * r, y, c.z + sin * r, rim, a * pulse);
                    ctx.v(c.x + cos * o, y, c.z + sin * o, rim, 0);
                    ctx.v(c.x + pc * po, y, c.z + ps * po, rim, 0);
                }
                pc = cos;
                ps = sin;
                pr = r;
            }
        }
    }

    /** 爆心周围留在地上的一圈火苗，各自摇晃，从外圈往里熄。 */
    public static final class Flames extends Prim<Flames> {
        private final Vec3[] roots;
        private final float reach;

        Flames(Vec3 center, float radius, int count) {
            super(center);
            reach = radius;
            roots = new Vec3[Mth.clamp(count, 1, 16)];
            double turn = (center.x * 1.7 + center.z * 2.3 + KuvaFxDirector.clockMs() * 0.003) % (2 * Math.PI);
            for (int i = 0; i < roots.length; i++) {
                double a = turn + i * 2.399963;
                double r = radius * Math.sqrt((i + 0.6) / roots.length);
                roots[i] = new Vec3(Math.cos(a) * r, 0.55 + 0.45 * Math.sin(i * 3.1 + turn), Math.sin(a) * r);
            }
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 p) {
            float t = FxCurve.clamp01(age / lifeMs);
            float a = alphaAt(age);
            int rgb = colorAt(age);
            for (int i = 0; i < roots.length; i++) {
                Vec3 root = roots[i];
                // 外圈先灭
                float left = FxCurve.clamp01((1 - t) * 1.6F - 0.6F * (i + 1F) / roots.length);
                float grow = Math.min(1, age / (90F + i * 22F));
                if (left <= 0) continue;
                double beat = age * 0.013 + i * 1.9;
                float tall = reach * (float) root.y * 0.32F * grow * left * (0.72F + 0.28F * (float) Math.sin(beat * 1.7));
                double x = p.x + root.x, z = p.z + root.z;
                double sway = Math.sin(beat) * tall * 0.2;
                float glow = a * Math.min(1, left * 2.5F);
                // 下面一团橙的做火根，上面一团小的黄芯跟着晃
                disc(ctx, new Vec3(x, p.y + tall * 0.3, z), ctx.left, ctx.up, tall * 0.55F,
                        FxPalette.EMBER, glow * 0.8F, 0.45F, rgb, glow * 0.5F, FxPalette.KUVA_DEEP);
                disc(ctx, new Vec3(x + sway, p.y + tall * 0.72, z + sway * 0.6), ctx.left, ctx.up, tall * 0.34F,
                        FxPalette.HEAT_CORE, glow, 0.4F, FxPalette.EMBER, glow * 0.5F, rgb);
            }
        }
    }

    /** 抛物线拖尾。头部到达终点的时刻由落点事件决定。 */
    public static final class Comet extends Prim<Comet> {
        private final Vec3 delta;
        private final float rise;
        private float scale = 1.0F;
        private boolean filament;
        private boolean shell;

        Comet(Vec3 a, Vec3 b, float rise) {
            super(a);
            this.delta = b.subtract(a);
            this.rise = rise;
        }

        public Comet scale(float value) {
            this.scale = value;
            return this;
        }

        public Comet shell() {
            shell = true;
            return this;
        }

        public Comet filament() {
            filament = true;
            return this;
        }

        // 原作子弹飞行时会左右乱抖：沿水平垂直方向叠两股正弦，起落两端收到零，落点不变。
        private double wobble(float u, float age) {
            if (!shell) return 0;
            double reach = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            return Math.min(.34, reach * .06) * 4 * u * (1 - u)
                    * (Math.sin(age * .021 + rise * 7.3) + .45 * Math.sin(age * .047 + rise * 3.1));
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 start) {
            float t = Mth.clamp(age / lifeMs, 0, 1);
            float a = alphaAt(age);
            double reach = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            double px = reach > 1e-4 ? -delta.z / reach : 0, pz = reach > 1e-4 ? delta.x / reach : 0;
            double w0 = wobble(t, age);
            double x = start.x + t * delta.x + px * w0;
            double y = start.y + t * delta.y + 4 * rise * t * (1 - t);
            double z = start.z + t * delta.z + pz * w0;
            int rgb = colorAt(age);
            // 子弹落地前最后一段闪得更急，提示马上要炸。
            float blink = shell ? .82F + .18F * (float) Math.sin(age * (t > .7F ? .09 : .035)) : 1F;
            float head = (filament ? 0.202F : shell ? 0.30F * blink : 0.235F) * scale;
            float glow = filament ? 0.48F : 0.38F * scale;
            disc(ctx, new Vec3(x, y, z), ctx.left, ctx.up, head, FxPalette.HEAT_CORE, a,
                    glow, rgb, a * 0.93F, FxPalette.KUVA);
            if (filament) {
                double phase = age * 0.014 + rise;
                for (int j = 0; j < 3; j++) {
                    double turn = phase + j * (Math.PI * 2 / 3);
                    double u = Math.cos(turn) * head, v = Math.sin(turn) * head;
                    Vec3 l = ctx.left, h = ctx.up;
                    double dx = l.x * u + h.x * v, dy = l.y * u + h.y * v, dz = l.z * u + h.z * v;
                    float lag = Math.min(t, .06F + j * .044F);
                    double drop = lag * (delta.y + 4 * rise * (1 - 2 * t + lag));
                    softLineD(ctx, x + dx * .5, y + dy * .5, z + dz * .5,
                            x + dx - lag * delta.x, y + dy - drop, z + dz - lag * delta.z, head * .48F,
                            FxPalette.HEAT_CORE, a, FxPalette.HEAT_EDGE, a * .19F);
                }
            }
            // 分裂的三条弧保留更长的细线。宽晕只跟前三段，避免盖住交错的轨迹。
            int steps = shell ? 9 : filament ? 12 : 7;
            float step = shell ? 0.034F : filament ? 0.05F : 0.060F;
            for (int i = 1; i <= steps; i++) {
                float u = Math.max(0, t - i * step);
                float w = 1 - (i - 1.0F) / steps;
                float next = 1 - (float) i / steps;
                double wu = wobble(u, age - i * step * lifeMs);
                double dx = start.x + u * delta.x + px * wu;
                double dy = start.y + u * (delta.y + 4 * rise * (1 - u));
                double dz = start.z + u * delta.z + pz * wu;
                if (!filament || i <= 3) {
                    float haze = filament ? 0.13F * (4 - i) / 3.0F : 0.26F * w;
                    softLineD(ctx, x, y, z, dx, dy, dz, haze * scale,
                            FxPalette.HEAT_EDGE, a * w, FxPalette.KUVA, a * next);
                }
                float width = shell ? 0.17F * w : filament ? 0.019F + 0.197F * w * w : 0.081F * w;
                softLineD(ctx, x, y, z, dx, dy, dz, width * scale,
                        FxPalette.HEAT_CORE, a * w, rgb, a * next);
                if (u <= 0) break;
                x = dx;
                y = dy;
                z = dz;
            }
        }
    }

    /** 两股细光在主束外侧交替显亮，在起止点汇合。连续命中共用相位。 */
    public static final class Coil extends Prim<Coil> {
        private final Vec3 delta;
        private final Vec3 u, v;
        private final double turns;
        private final int steps;

        Coil(Vec3 from, Vec3 to, float heat) {
            super(from);
            delta = to.subtract(from);
            Vec3[] axes = basis(delta.normalize());
            double radius = Math.min(delta.length() * 0.029, 0.057 + heat * 0.069);
            u = axes[0].scale(radius);
            v = axes[1].scale(radius);
            turns = Mth.clamp(delta.length() * 0.21, 0.92, 2.25);
            steps = (int) Math.ceil(turns * 8);
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 start) {
            double phase = -(ctx.now % 320L) * (Math.PI * 2.0 / 320.0);
            int hue = colorAt(age);
            float alpha = alphaAt(age);
            if (alpha < 0.005F) return;
            double x = start.x, y = start.y, z = start.z;
            double bx = x, by = y, bz = z;
            float prev = 0, back = 0;
            for (int i = 1; i <= steps; i++) {
                double t = (double) i / steps;
                double angle = phase + t * turns * Math.PI * 2;
                double size = 4 * t * (1 - t);
                double ca = Math.cos(angle) * size, sa = Math.sin(angle) * size;
                double cx = start.x + t * delta.x, cy = start.y + t * delta.y, cz = start.z + t * delta.z;
                double dx = ca * u.x + sa * v.x, dy = ca * u.y + sa * v.y, dz = ca * u.z + sa * v.z;
                float bright = (float) (alpha * (size * 0.64 + ca * 0.34));
                float reflected = (float) (alpha * (size * 0.57 - ca * 0.28));
                softLineD(ctx, x, y, z, cx + dx, cy + dy, cz + dz, 0.032F, hue, prev, hue, bright);
                softLineD(ctx, bx, by, bz, cx - dx, cy - dy, cz - dz, 0.023F, hue, back, hue, reflected);
                x = cx + dx;
                y = cy + dy;
                z = cz + dz;
                bx = cx - dx;
                by = cy - dy;
                bz = cz - dz;
                prev = bright;
                back = reflected;
            }
        }
    }

    /** 冲击环、地面印记圈、扫描环 */
    public static final class Ring extends Prim<Ring> {
        Vec3 normalVec;
        Normal normalKind = Normal.UP;
        float r0 = 0.5F, r1 = 1.0F;
        FxCurve radiusCurve = FxCurve.OUT_QUART;
        float t0 = 0.05F, t1 = 0.05F;

        Ring(Vec3 c) {
            super(c);
        }

        public Ring normal(Vec3 n) {
            this.normalVec = n;
            return this;
        }

        public Ring normal(Normal n) {
            this.normalKind = n;
            this.normalVec = null;
            return this;
        }

        public Ring radius(float r0, float r1, FxCurve curve) {
            this.r0 = r0;
            this.r1 = r1;
            this.radiusCurve = curve;
            return this;
        }

        public Ring thick(float t0, float t1) {
            this.t0 = t0;
            this.t1 = t1;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float a = alphaAt(age);
            if (a <= 0.002F) {
                return;
            }
            float k = radiusCurve.eval(age, lifeMs);
            float r = r0 + (r1 - r0) * k;
            float th = t0 + (t1 - t0) * FxCurve.clamp01(k);
            Vec3 u, v;
            if (normalVec != null) {
                Vec3[] b = basis(normalVec.normalize());
                u = b[0];
                v = b[1];
            } else if (normalKind == Normal.CAMERA) {
                u = ctx.left;
                v = ctx.up;
            } else {
                u = new Vec3(1.0D, 0.0D, 0.0D);
                v = new Vec3(0.0D, 0.0D, 1.0D);
            }
            int rgb = colorAt(age);
            softRing(ctx, c, u, v, r, th, rgb, a, white(rgb, 0.35F));
        }
    }

    /**
     * 斩击弧、玄骸扫击、切割元素：在法线平面里从 {@code start} 角开始，{@code sweepMs} 内扫过 {@code sweep} 度。
     * 头部 15% 角度最亮（偏白），往尾巴线性降到主题色、再到 0；截面是软边细带（内外缘 0、中线最亮）。
     * {@code parallel(n, gap)} 画 n 道同心弧，半径依次差 gap（中间那道最粗）
     */
    public static final class Arc extends Prim<Arc> {
        private static final double[] BASIS = new double[6];

        Vec3 normalVec;
        Normal normalKind = Normal.UP;
        float startDeg;
        float sweepDeg = 180.0F;
        int sweepMs = 150;
        FxCurve sweepCurve = FxCurve.OUT_CUBIC;
        float radius = 1.0F;
        float thick = 0.1F;
        int parallelN = 1;
        float parallelGap;

        Arc(Vec3 c) {
            super(c);
        }

        public Arc normal(Vec3 n) {
            this.normalVec = n;
            return this;
        }

        public Arc normal(Normal n) {
            this.normalKind = n;
            this.normalVec = null;
            return this;
        }

        /** 起始角（度）：0 度是平面基的第一个方向（水平弧是 +X），角度朝第二个方向（水平弧是 +Z）增大 */
        public Arc start(float deg) {
            this.startDeg = deg;
            return this;
        }

        /** 弧在 {@code ms} 毫秒内扫过 {@code deg} 度（负数反方向扫） */
        public Arc sweep(float deg, int ms, FxCurve curve) {
            this.sweepDeg = deg;
            this.sweepMs = ms;
            this.sweepCurve = curve;
            return this;
        }

        public Arc radius(float r) {
            this.radius = r;
            return this;
        }

        public Arc thick(float t) {
            this.thick = t;
            return this;
        }

        /** 平行的 {@code n} 道弧，相隔 {@code gap} 格 */
        public Arc parallel(int n, float gap) {
            this.parallelN = Math.max(1, n);
            this.parallelGap = gap;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float a = alphaAt(age);
            if (a <= 0.002F) {
                return;
            }
            float k = sweepMs <= 0 ? 1.0F : sweepCurve.eval(FxCurve.clamp01(age / sweepMs));
            float swept = sweepDeg * k;
            if (Math.abs(swept) < 0.5F) {
                return;
            }
            planeBasis(ctx, normalVec, normalKind, BASIS);
            int rgb = colorAt(age);
            int head = white(rgb, 0.8F);
            int segs = Mth.clamp((int) Math.ceil(Math.abs(swept) / 360.0F * RING_SEGMENTS), 4, RING_SEGMENTS);
            double a0 = Math.toRadians(startDeg), da = Math.toRadians(swept) / segs;
            int mid = (parallelN - 1) / 2;
            for (int line = 0; line < parallelN; line++) {
                float r = radius + (line - (parallelN - 1) * 0.5F) * parallelGap;
                float th = thick * (line == mid ? 1.0F : 0.7F);
                float ri = Math.max(0.0F, r - th * 0.5F), ro = r + th * 0.5F;
                for (int i = 0; i < segs; i++) {
                    float u0 = (float) i / segs, u1 = (float) (i + 1) / segs;
                    double t0 = a0 + da * i, t1 = a0 + da * (i + 1);
                    int c0 = arcColor(u0, rgb, head), c1 = arcColor(u1, rgb, head);
                    float al0 = a * arcAlpha(u0), al1 = a * arcAlpha(u1);
                    double cos0 = Math.cos(t0), sin0 = Math.sin(t0), cos1 = Math.cos(t1), sin1 = Math.sin(t1);
                    double d0x = BASIS[0] * cos0 + BASIS[3] * sin0, d0y = BASIS[1] * cos0 + BASIS[4] * sin0;
                    double d0z = BASIS[2] * cos0 + BASIS[5] * sin0;
                    double d1x = BASIS[0] * cos1 + BASIS[3] * sin1, d1y = BASIS[1] * cos1 + BASIS[4] * sin1;
                    double d1z = BASIS[2] * cos1 + BASIS[5] * sin1;
                    // 内缘 → 中线
                    ctx.v(c.x + d0x * ri, c.y + d0y * ri, c.z + d0z * ri, c0, 0.0F);
                    ctx.v(c.x + d1x * ri, c.y + d1y * ri, c.z + d1z * ri, c1, 0.0F);
                    ctx.v(c.x + d1x * r, c.y + d1y * r, c.z + d1z * r, c1, al1);
                    ctx.v(c.x + d0x * r, c.y + d0y * r, c.z + d0z * r, c0, al0);
                    // 中线 → 外缘
                    ctx.v(c.x + d0x * r, c.y + d0y * r, c.z + d0z * r, c0, al0);
                    ctx.v(c.x + d1x * r, c.y + d1y * r, c.z + d1z * r, c1, al1);
                    ctx.v(c.x + d1x * ro, c.y + d1y * ro, c.z + d1z * ro, c1, 0.0F);
                    ctx.v(c.x + d0x * ro, c.y + d0y * ro, c.z + d0z * ro, c0, 0.0F);
                }
            }
        }

        /** u = 0 尾、1 头：头部 15% 偏白，往尾巴走回主题色 */
        private static int arcColor(float u, int rgb, int head) {
            return u >= 0.85F ? head : FxCurve.lerpColor(rgb, head, u / 0.85F * 0.5F);
        }

        /** 头部 15% 满亮，往尾巴线性降到 0 */
        private static float arcAlpha(float u) {
            return u >= 0.85F ? 1.0F : u / 0.85F;
        }
    }

    /**
     * 召唤光柱：竖直的光带，横向始终朝相机（看上去是一根圆柱）。截面中间 35% 半径是芯色，往外到主题色、边缘 0；
     * 顶端 30% 高度内渐隐到 0。半径按寿命走 {@code radius} 曲线，高度在 {@code heightMs} 内按 {@code height} 曲线长出来
     */
    public static final class Column extends Prim<Column> {
        /** 横向五道顶点（半径的比例）和各自的透明度 */
        private static final float[] XS = {-1.0F, -0.35F, 0.0F, 0.35F, 1.0F};
        private static final float[] XA = {0.0F, 0.75F, 1.0F, 0.75F, 0.0F};
        /** 竖向三道：底、70% 高、顶 */
        private static final float[] YS = {0.0F, 0.7F, 1.0F};
        private static final float[] YA = {1.0F, 1.0F, 0.0F};

        float r0 = 0.3F, r1 = 0.3F;
        FxCurve radiusCurve = FxCurve.OUT_CUBIC;
        float h0, h1 = 8.0F;
        int heightMs = 200;
        FxCurve heightCurve = FxCurve.OUT_QUART;
        int coreRgb = 0xFFFFFF;

        Column(Vec3 b) {
            super(b);
        }

        public Column radius(float r0, float r1, FxCurve curve) {
            this.r0 = r0;
            this.r1 = r1;
            this.radiusCurve = curve;
            return this;
        }

        public Column height(float h0, float h1, int ms, FxCurve curve) {
            this.h0 = h0;
            this.h1 = h1;
            this.heightMs = ms;
            this.heightCurve = curve;
            return this;
        }

        /** 芯色（边色用 {@link #color}） */
        public Column core(int rgb) {
            this.coreRgb = rgb;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 b) {
            float a = alphaAt(age);
            if (a <= 0.002F) {
                return;
            }
            float r = r0 + (r1 - r0) * radiusCurve.eval(age, lifeMs);
            float h = h0 + (h1 - h0) * (heightMs <= 0 ? 1.0F : heightCurve.eval(FxCurve.clamp01(age / heightMs)));
            if (r <= 0.001F || h <= 0.001F) {
                return;
            }
            // 横向：水平面里和视线垂直的方向
            double vx = b.x - ctx.cx, vz = b.z - ctx.cz;
            double vl = Math.sqrt(vx * vx + vz * vz);
            double sx, sz;
            if (vl < 1.0E-6D) {
                sx = ctx.left.x;
                sz = ctx.left.z;
                double l = Math.sqrt(sx * sx + sz * sz);
                if (l < 1.0E-6D) {
                    sx = 1.0D;
                    sz = 0.0D;
                } else {
                    sx /= l;
                    sz /= l;
                }
            } else {
                sx = -vz / vl;
                sz = vx / vl;
            }
            int edge = colorAt(age);
            for (int yi = 0; yi < YS.length - 1; yi++) {
                double y0 = b.y + h * YS[yi], y1 = b.y + h * YS[yi + 1];
                for (int xi = 0; xi < XS.length - 1; xi++) {
                    double ox0 = XS[xi] * r, ox1 = XS[xi + 1] * r;
                    int c0 = Math.abs(XS[xi]) < 0.36F ? coreRgb : edge;
                    int c1 = Math.abs(XS[xi + 1]) < 0.36F ? coreRgb : edge;
                    ctx.v(b.x + sx * ox0, y0, b.z + sz * ox0, c0, a * XA[xi] * YA[yi]);
                    ctx.v(b.x + sx * ox1, y0, b.z + sz * ox1, c1, a * XA[xi + 1] * YA[yi]);
                    ctx.v(b.x + sx * ox1, y1, b.z + sz * ox1, c1, a * XA[xi + 1] * YA[yi + 1]);
                    ctx.v(b.x + sx * ox0, y1, b.z + sz * ox0, c0, a * XA[xi] * YA[yi + 1]);
                }
            }
        }
    }

    /**
     * 爆发帧白闪：朝相机的径向渐变圆盘，中心芯色 → 60% 半径处主题色（0.6）→ 边缘 0。
     * 半径在 {@code peakMs} 内缓出涨到峰值，之后收缩、同时按透明度曲线淡出，寿命末尾归零
     */
    public static final class Flash extends Prim<Flash> {
        float rPeak = 1.0F;
        int peakMs = 60;
        int coreRgb = 0xFFFFFF;

        Flash(Vec3 c) {
            super(c);
        }

        public Flash radius(float rPeak, int peakMs) {
            this.rPeak = rPeak;
            this.peakMs = peakMs;
            return this;
        }

        public Flash core(int rgb) {
            this.coreRgb = rgb;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float r, a;
            if (age < peakMs) {
                r = rPeak * FxCurve.easeOutCubic(age / Math.max(1.0F, peakMs));
                a = alpha0;
            } else {
                float k = FxCurve.clamp01((age - peakMs) / Math.max(1.0F, lifeMs - peakMs));
                r = rPeak * (1.0F - 0.65F * k * k * k);
                a = alphaFn != null ? alphaFn.at(age) : alpha0 * alphaCurve.eval(k);
            }
            if (a <= 0.002F || r <= 0.001F) {
                return;
            }
            int edge = colorAt(age);
            disc(ctx, c, ctx.left, ctx.up, r, coreRgb, a, 0.6F, edge, a * 0.6F, edge);
        }
    }

    /**
     * 电弧：起点到终点折成 6~9 段，中间各点在垂直方向上随机抖开（两端固定，中间抖得最开），
     * 每隔 {@code rejitterMs} 重新抖一次；可以分 0~2 个叉。两层叠画：芯（{@code core} 色、宽 × 0.8）+ 晕（主题色、宽 × 2、α 0.5）
     */
    public static final class Bolt extends Prim<Bolt> {
        private static final int MAX_POINTS = 10;
        private static final double[] PX = new double[MAX_POINTS];
        private static final double[] PY = new double[MAX_POINTS];
        private static final double[] PZ = new double[MAX_POINTS];

        Vec3 end;
        int segments = 7;
        float jitter = 0.25F;
        float width = 0.05F;
        int forks;
        int rejitterMs = 50;
        int coreRgb = FxPalette.ELEC_CORE;
        private final int seed = (int) (Math.random() * Integer.MAX_VALUE);

        Bolt(Vec3 a, Vec3 b) {
            super(a);
            this.end = b;
        }

        public Bolt segments(int n) {
            this.segments = Mth.clamp(n, 2, MAX_POINTS - 1);
            return this;
        }

        public Bolt jitter(float f) {
            this.jitter = f;
            return this;
        }

        public Bolt width(float w) {
            this.width = w;
            return this;
        }

        public Bolt forks(int n) {
            this.forks = Mth.clamp(n, 0, 2);
            return this;
        }

        /** 每隔 {@code ms} 毫秒重新抖一次 */
        public Bolt rejitter(int ms) {
            this.rejitterMs = ms;
            return this;
        }

        /** 芯色（默认电击的白热芯） */
        public Bolt core(int rgb) {
            this.coreRgb = rgb;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 a) {
            float al = alphaAt(age);
            if (al <= 0.002F) {
                return;
            }
            int frame = rejitterMs > 0 ? (int) (age / rejitterMs) : 0;
            int rgb = colorAt(age);
            path(a.x, a.y, a.z, end.x, end.y, end.z, segments, jitter, seed, frame);
            strokePath(ctx, segments + 1, width, rgb, al);
            for (int f = 0; f < forks; f++) {
                // 叉从主干三分之一 / 三分之二处分出去，长度是主干的四成，往一侧偏
                int at = Mth.clamp(segments * (f + 1) / 3, 1, segments - 1);
                path(a.x, a.y, a.z, end.x, end.y, end.z, segments, jitter, seed, frame);
                double sx = PX[at], sy = PY[at], sz = PZ[at];
                double dx = end.x - a.x, dy = end.y - a.y, dz = end.z - a.z;
                float side = (hash01(seed + f * 31, frame) - 0.5F) * 2.0F;
                double ex = sx + dx * 0.4D + dz * 0.3D * side;
                double ey = sy + dy * 0.4D + jitter * side;
                double ez = sz + dz * 0.4D - dx * 0.3D * side;
                path(sx, sy, sz, ex, ey, ez, 3, jitter * 0.6F, seed + 101 * (f + 1), frame);
                strokePath(ctx, 4, width * 0.6F, rgb, al * 0.8F);
            }
        }

        /** 算一条折线写进 PX / PY / PZ：两端固定，中间按 sin 包络往垂直方向抖 */
        private static void path(double ax, double ay, double az, double bx, double by, double bz, int n, float jit,
                                 int seed, int frame) {
            double dx = bx - ax, dy = by - ay, dz = bz - az;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1.0E-6D) {
                len = 1.0D;
            }
            // 垂直于主方向的两个单位向量
            double ux, uy, uz;
            if (Math.abs(dy / len) < 0.99D) {
                ux = -dz;
                uy = 0.0D;
                uz = dx;
            } else {
                ux = 0.0D;
                uy = -dz;
                uz = dy;
            }
            double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
            if (ul < 1.0E-9D) {
                ux = 1.0D;
                uy = 0.0D;
                uz = 0.0D;
                ul = 1.0D;
            }
            ux /= ul;
            uy /= ul;
            uz /= ul;
            double vx = (dy * uz - dz * uy) / len, vy = (dz * ux - dx * uz) / len, vz = (dx * uy - dy * ux) / len;
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                double env = Math.sin(Math.PI * t);
                float j1 = (hash01(seed + i * 7, frame) - 0.5F) * 2.0F * jit;
                float j2 = (hash01(seed + i * 13 + 5, frame) - 0.5F) * 2.0F * jit;
                PX[i] = ax + dx * t + (ux * j1 + vx * j2) * env;
                PY[i] = ay + dy * t + (uy * j1 + vy * j2) * env;
                PZ[i] = az + dz * t + (uz * j1 + vz * j2) * env;
            }
        }

        private void strokePath(Ctx ctx, int n, float w, int rgb, float al) {
            for (int i = 0; i < n - 1; i++) {
                softLineD(ctx, PX[i], PY[i], PZ[i], PX[i + 1], PY[i + 1], PZ[i + 1], w * 2.0F, rgb, al * 0.5F, rgb, al * 0.5F);
            }
            for (int i = 0; i < n - 1; i++) {
                softLineD(ctx, PX[i], PY[i], PZ[i], PX[i + 1], PY[i + 1], PZ[i + 1], w * 0.8F, coreRgb, al, coreRgb, al);
            }
        }
    }

    /**
     * 安魂印记连线：一个公共端点 A 连向 1~3 个端点 B，三段算一个图元。
     * 每段从 B 往 A 描出；断开时从中点断开、两半各自往自己的端点回缩并淡掉
     */
    public static final class Tether extends Prim<Tether> {
        Vec3[] ends;
        int drawSeg = -1, drawStartMs, drawMs = 80;
        int snapSeg = -1, snapAtMs;
        private final int[] segStart;
        private final int[] segDraw;
        private final int[] segSnap;
        private float width = 0.03F;
        private int boostAt = -1;
        private float boostFactor = 1.0F;
        private int boostMs = 60;

        Tether(Vec3 a, Vec3... bs) {
            super(a);
            this.ends = bs;
            this.segStart = new int[bs.length];
            this.segDraw = new int[bs.length];
            this.segSnap = new int[bs.length];
            java.util.Arrays.fill(segSnap, -1);
        }

        /** 第 {@code seg} 段在 {@code startMs} 开始、用 {@code ms} 毫秒从 0 描到 1（每段各调一次） */
        public Tether draw(int seg, int startMs, int ms) {
            this.drawSeg = seg;
            this.drawStartMs = startMs;
            this.drawMs = ms;
            if (seg >= 0 && seg < ends.length) {
                segStart[seg] = startMs;
                segDraw[seg] = ms;
            }
            return this;
        }

        /** 第 {@code seg} 段在 {@code atMs} 从中点断开、两端回缩；{@code seg} 小于 0 时所有段一起断 */
        public Tether snap(int seg, int atMs) {
            this.snapSeg = seg;
            this.snapAtMs = atMs;
            for (int i = 0; i < ends.length; i++) {
                if (seg < 0 || seg == i) {
                    segSnap[i] = atMs;
                }
            }
            return this;
        }

        /** 线宽（格），默认 0.03 */
        public Tether width(float w) {
            this.width = w;
            return this;
        }

        /** 从 {@code atMs} 起用 {@code ms} 毫秒把亮度提到 {@code factor} 倍（「绷紧」） */
        public Tether boost(int atMs, float factor, int ms) {
            this.boostAt = atMs;
            this.boostFactor = factor;
            this.boostMs = Math.max(1, ms);
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 a) {
            float alpha = alphaAt(age);
            if (boostAt >= 0 && age > boostAt) {
                alpha *= 1.0F + (boostFactor - 1.0F) * FxCurve.easeOutCubic(FxCurve.clamp01((age - boostAt) / boostMs));
            }
            if (alpha <= 0.002F) {
                return;
            }
            int rgb = colorAt(age);
            for (int i = 0; i < ends.length; i++) {
                if (age < segStart[i]) {
                    continue;
                }
                Vec3 b = ends[i];
                float drawn = segDraw[i] <= 0 ? 1.0F : FxCurve.easeOutCubic(FxCurve.clamp01((age - segStart[i]) / segDraw[i]));
                if (segSnap[i] >= 0 && age >= segSnap[i]) {
                    float k = FxCurve.clamp01((age - segSnap[i]) / TETHER_RETRACT_MS);
                    if (k >= 1.0F) {
                        continue;
                    }
                    float keep = 0.5F * (1.0F - FxCurve.easeOutCubic(k));
                    float fa = alpha * (1.0F - k);
                    Vec3 d = a.subtract(b);
                    softLine(ctx, b, b.add(d.scale(keep)), width, rgb, fa);
                    softLine(ctx, a, a.subtract(d.scale(keep)), width, rgb, fa);
                } else {
                    softLine(ctx, b, b.add(a.subtract(b).scale(drawn)), width, rgb, Math.min(1.0F, alpha));
                    if (alpha > 1.0F) {
                        // 超过 1 的部分（绷紧）叠一条更宽更淡的光晕，而不是被截掉
                        softLine(ctx, b, b.add(a.subtract(b).scale(drawn)), width * 3.0F, rgb, (alpha - 1.0F) * 0.5F);
                    }
                }
            }
        }
    }

    /**
     * 大光晕（从粒子 {@code glow} 分流来的）：朝相机的圆盘，中心 1 → 35% 半径处 0.55 → 边缘 0。
     * 尺寸是直径（格）
     */
    public static final class Glow extends Prim<Glow> {
        float s0 = 0.5F, s1 = 0.5F;
        FxCurve sizeCurve = FxCurve.OUT_CUBIC;
        MsFn sizeFn;

        Glow(Vec3 c) {
            super(c);
        }

        public Glow size(float s0, float s1, FxCurve curve) {
            this.s0 = s0;
            this.s1 = s1;
            this.sizeCurve = curve;
            return this;
        }

        /** 自定义尺寸：按毫秒年龄直接给出直径（盖过 {@link #size}） */
        public Glow sizeFn(MsFn fn) {
            this.sizeFn = fn;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float a = alphaAt(age);
            float s = sizeFn != null ? sizeFn.at(age) : s0 + (s1 - s0) * sizeCurve.eval(age, lifeMs);
            if (a <= 0.002F || s <= 0.001F) {
                return;
            }
            int rgb = colorAt(age);
            float hot = Math.max(0.0F, a - 1.0F);
            float aa = Math.min(1.0F, a);
            disc(ctx, c, ctx.left, ctx.up, s * 0.5F, white(rgb, 0.25F + 0.5F * Math.min(1.0F, hot)), aa, 0.35F, rgb, aa * 0.55F, rgb);
        }
    }

    /**
     * 横向光晕：只取相机左右方向的水平光条，高 = 宽 × 0.12；横向按 {@code (1-|x|)^1.6}、纵向按高斯降到 0，
     * 中线颜色偏白。降低特效强度后不画
     */
    public static final class Flare extends Prim<Flare> {
        private static final float[] ROWS = {-1.0F, -0.5F, 0.0F, 0.5F, 1.0F};
        private static final float[] ROW_ALPHA = {0.0F, 0.29F, 1.0F, 0.29F, 0.0F};
        private static final int COLS = 12;

        float w0 = 1.0F, w1 = 1.0F;
        FxCurve widthCurve = FxCurve.OUT_CUBIC;

        Flare(Vec3 c) {
            super(c);
        }

        public Flare width(float w0, float w1, FxCurve curve) {
            this.w0 = w0;
            this.w1 = w1;
            this.widthCurve = curve;
            return this;
        }

        @Override
        boolean supported() {
            return EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.FULL;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 c) {
            float a = alphaAt(age);
            float w = w0 + (w1 - w0) * widthCurve.eval(age, lifeMs);
            if (a <= 0.002F || w <= 0.001F) {
                return;
            }
            int rgb = colorAt(age);
            int mid = white(rgb, 0.6F);
            double hw = w * 0.5D, hh = w * 0.06D;
            for (int r = 0; r < ROWS.length - 1; r++) {
                for (int i = 0; i < COLS; i++) {
                    float x0 = -1.0F + 2.0F * i / COLS, x1 = -1.0F + 2.0F * (i + 1) / COLS;
                    float ax0 = (float) Math.pow(1.0F - Math.abs(x0), 1.6F), ax1 = (float) Math.pow(1.0F - Math.abs(x1), 1.6F);
                    float y0 = ROWS[r], y1 = ROWS[r + 1];
                    int c0 = y0 == 0.0F ? mid : rgb, c1 = y1 == 0.0F ? mid : rgb;
                    Vec3 p00 = c.add(ctx.left.scale(x0 * hw)).add(ctx.up.scale(y0 * hh));
                    Vec3 p10 = c.add(ctx.left.scale(x1 * hw)).add(ctx.up.scale(y0 * hh));
                    Vec3 p11 = c.add(ctx.left.scale(x1 * hw)).add(ctx.up.scale(y1 * hh));
                    Vec3 p01 = c.add(ctx.left.scale(x0 * hw)).add(ctx.up.scale(y1 * hh));
                    ctx.quad(p00, c0, a * ax0 * ROW_ALPHA[r], p10, c0, a * ax1 * ROW_ALPHA[r],
                            p11, c1, a * ax1 * ROW_ALPHA[r + 1], p01, c1, a * ax0 * ROW_ALPHA[r + 1]);
                }
            }
        }
    }

    /**
     * 扫描环：绕实体的一圈竖直细光带，高度从脚扫到头（缓出）；扫的过程中亮度降到三分之一，扫完在余下的寿命里淡出
     */
    public static final class Scan extends Prim<Scan> {
        final Entity entity;
        float radius = 0.8F;
        float thick = 0.05F;
        int sweepMs = 500;

        Scan(Entity e) {
            super(e.position());
            this.entity = e;
            this.followEntity = e;
            this.followYFrac = 0.0F;
        }

        public Scan radius(float r) {
            this.radius = r;
            return this;
        }

        public Scan thick(float t) {
            this.thick = t;
            return this;
        }

        public Scan sweep(int ms) {
            this.sweepMs = ms;
            return this;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3 feet) {
            float h = entity.getBbHeight();
            float k = FxCurve.clamp01(age / Math.max(1, sweepMs));
            float a;
            if (alphaFn != null) {
                a = alphaFn.at(age);
            } else if (age < sweepMs) {
                a = alpha0 * (1.0F - 0.67F * k);
            } else {
                a = alpha0 * 0.33F * FxCurve.fadeOut((age - sweepMs) / Math.max(1.0F, lifeMs - sweepMs));
            }
            if (a <= 0.002F) {
                return;
            }
            double y = h * FxCurve.easeOutCubic(k);
            int rgb = colorAt(age);
            Vec3 c = feet.add(0.0D, y, 0.0D);
            double step = Math.PI * 2.0D / RING_SEGMENTS;
            Vec3 up = new Vec3(0.0D, thick, 0.0D);
            for (int i = 0; i < RING_SEGMENTS; i++) {
                double t0 = i * step, t1 = (i + 1) * step;
                Vec3 m0 = c.add(Math.cos(t0) * radius, 0.0D, Math.sin(t0) * radius);
                Vec3 m1 = c.add(Math.cos(t1) * radius, 0.0D, Math.sin(t1) * radius);
                ctx.quad(m0.subtract(up), rgb, 0.0F, m1.subtract(up), rgb, 0.0F, m1, white(rgb, 0.3F), a, m0, white(rgb, 0.3F), a);
                ctx.quad(m0, white(rgb, 0.3F), a, m1, white(rgb, 0.3F), a, m1.add(up), rgb, 0.0F, m0.add(up), rgb, 0.0F);
            }
        }
    }
}
