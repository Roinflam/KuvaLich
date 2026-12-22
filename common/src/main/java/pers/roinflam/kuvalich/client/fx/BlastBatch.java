package pers.roinflam.kuvalich.client.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Arrays;

/**
 * 爆炸的贴图面片。所有爆炸的火团、烟尘攒到一起按远近排好再画：火团不透明，先后错了会穿帮。
 * 图集由 {@code tools/fx/make_blast.py} 生成。
 */
final class BlastBatch {

    static final int FULL_BRIGHT = 0xF000F0;
    /** 图集里的格子：0~3 行火团，4~5 行烟尘 */
    static final int TONGUE = 6 * 8, STAR = 7 * 8, CHUNK = 7 * 8 + 3, RING = 7 * 8 + 5, FLAME = 7 * 8 + 7;

    private static final ResourceLocation FIRE = KuvaIds.of(Reference.MOD_ID, "blast_fire");
    private static final ResourceLocation GROUND = KuvaIds.of(Reference.MOD_ID, "blast_ground");
    private static final int MAX = 1536, STRIDE = 16;
    /** 往格子里收一点，免得最近邻采到隔壁格 */
    private static final float INSET = 1F / 1024;

    private static final float[] QUADS = new float[MAX * STRIDE];
    private static final int[] COLORS = new int[MAX], LIGHTS = new int[MAX];
    private static final long[] ORDER = new long[MAX];
    private static int count;
    private static TextureAtlasSprite fire, ground;
    private static RenderType type, layered;

    /** 枪口火离镜头不到两格，不能按贴脸爆炸那样淡掉 */
    static boolean muzzle;

    private BlastBatch() {
    }

    static void begin() {
        count = 0;
        if (Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas) {
            fire = atlas.getSprite(FIRE);
            ground = atlas.getSprite(GROUND);
        }
    }

    static void board(KuvaFxGeometry.Ctx ctx, double x, double y, double z, float half, float flat, float roll, boolean flip,
                      int cell, int rgb, float alpha, int light, float nearer) {
        double dx = x - ctx.cx, dy = y - ctx.cy, dz = z - ctx.cz;
        float depth = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        alpha *= FxCurve.clamp01(muzzle ? (depth - .3F) / .4F : (depth - .8F) / 1.4F);
        int at = open(depth - nearer, rgb, alpha, light);
        if (at < 0) return;
        float c = (float) Math.cos(roll) * half, s = (float) Math.sin(roll) * half;
        Vec3 left = ctx.left, up = ctx.up;
        for (int i = 0; i < 4; i++) {
            float sx = i == 0 || i == 3 ? -1 : 1, sy = (i < 2 ? 1 : -1) * flat;
            float r = sx * c - sy * s, u = sx * s + sy * c;
            QUADS[at + i * 3] = (float) (dx - left.x * r + up.x * u);
            QUADS[at + i * 3 + 1] = (float) (dy - left.y * r + up.y * u);
            QUADS[at + i * 3 + 2] = (float) (dz - left.z * r + up.z * u);
        }
        fireUv(at, cell, flip, false);
    }

    /** 贴图的尖在 b 端 */
    static void streak(KuvaFxGeometry.Ctx ctx, double ax, double ay, double az, double bx, double by, double bz,
                       float half, boolean flip, int cell, int rgb, float alpha) {
        ax -= ctx.cx;
        ay -= ctx.cy;
        az -= ctx.cz;
        bx -= ctx.cx;
        by -= ctx.cy;
        bz -= ctx.cz;
        double mx = (ax + bx) * .5, my = (ay + by) * .5, mz = (az + bz) * .5;
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double nx = dy * mz - dz * my, ny = dz * mx - dx * mz, nz = dx * my - dy * mx;
        double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (n < 1.0E-5) return;
        float depth = (float) Math.sqrt(mx * mx + my * my + mz * mz);
        int at = open(depth, rgb, alpha * FxCurve.clamp01(muzzle ? (depth - .3F) / .4F : (depth - .8F) / 1.4F), FULL_BRIGHT);
        if (at < 0) return;
        double k = half / n;
        corner(at, 0, ax + nx * k, ay + ny * k, az + nz * k);
        corner(at, 1, bx + nx * k, by + ny * k, bz + nz * k);
        corner(at, 2, bx - nx * k, by - ny * k, bz - nz * k);
        corner(at, 3, ax - nx * k, ay - ny * k, az - nz * k);
        fireUv(at, cell, false, flip);
    }

    static void ringPart(KuvaFxGeometry.Ctx ctx, double x, double y, double z, double cos0, double sin0, double cos1, double sin1,
                         float r0, float r1, int rgb, float alpha, int light) {
        x -= ctx.cx;
        y -= ctx.cy;
        z -= ctx.cz;
        int at = open(900, rgb, alpha, light);
        if (at < 0) return;
        corner(at, 0, x + cos0 * r0, y, z + sin0 * r0);
        corner(at, 1, x + cos1 * r0, y, z + sin1 * r0);
        corner(at, 2, x + cos1 * r1, y, z + sin1 * r1);
        corner(at, 3, x + cos0 * r1, y, z + sin0 * r1);
        fireUv(at, RING, false, false);
    }

    /** 贴地的一块焦痕，{@code u}、{@code v} 是在整张焦痕里的位置（0~1） */
    static void floor(KuvaFxGeometry.Ctx ctx, double x0, double y, double z0, double x1, double z1,
                      float u0, float v0, float u1, float v1, boolean glow, int rgb, float alpha, int light) {
        int at = open(glow ? 999 : 1000, rgb, alpha, light);
        if (at < 0) return;
        y -= ctx.cy;
        corner(at, 0, x0 - ctx.cx, y, z0 - ctx.cz);
        corner(at, 1, x1 - ctx.cx, y, z0 - ctx.cz);
        corner(at, 2, x1 - ctx.cx, y, z1 - ctx.cz);
        corner(at, 3, x0 - ctx.cx, y, z1 - ctx.cz);
        float shift = glow ? .5F : 0;
        uv(at, ground, shift + u0 * .5F, v0, shift + u1 * .5F, v1);
    }

    private static int open(float depth, int rgb, float alpha, int light) {
        int a = Math.min(255, (int) (alpha * 255));
        if (a <= 2 || count >= MAX || fire == null) return -1;
        COLORS[count] = a << 24 | rgb & 0xFFFFFF;
        LIGHTS[count] = light;
        // 正浮点数的位序和大小一致，取反就是从远到近
        ORDER[count] = (long) (Integer.MAX_VALUE - Float.floatToRawIntBits(Math.max(0, depth))) << 32 | count;
        return count++ * STRIDE;
    }

    private static void corner(int at, int i, double x, double y, double z) {
        QUADS[at + i * 3] = (float) x;
        QUADS[at + i * 3 + 1] = (float) y;
        QUADS[at + i * 3 + 2] = (float) z;
    }

    private static void fireUv(int at, int cell, boolean flipU, boolean flipV) {
        float u = (cell & 7) / 8F + INSET, v = (cell >> 3) / 8F + INSET, w = 1 / 8F - 2 * INSET;
        uv(at, fire, flipU ? u + w : u, flipV ? v + w : v, flipU ? u : u + w, flipV ? v : v + w);
    }

    private static void uv(int at, TextureAtlasSprite sprite, float u0, float v0, float u1, float v1) {
        float u = sprite.getU0(), v = sprite.getV0(), du = sprite.getU1() - u, dv = sprite.getV1() - v;
        QUADS[at + 12] = u + u0 * du;
        QUADS[at + 13] = v + v0 * dv;
        QUADS[at + 14] = u + u1 * du;
        QUADS[at + 15] = v + v1 * dv;
    }

    static void flush(KuvaFxGeometry.Ctx ctx, MultiBufferSource.BufferSource buffers) {
        if (count == 0) return;
        RenderTarget weather = KuvaFxGeometry.weatherLayer();
        RenderType type = weather != null ? layered() : plain();
        Arrays.sort(ORDER, 0, count);
        VertexConsumer vc = buffers.getBuffer(type);
        for (int n = 0; n < count; n++) {
            int q = (int) ORDER[n], at = q * STRIDE, argb = COLORS[q], light = LIGHTS[q];
            for (int i = 0; i < 4; i++) {
                vc.addVertex(ctx.m, QUADS[at + i * 3], QUADS[at + i * 3 + 1], QUADS[at + i * 3 + 2])
                        .setUv(QUADS[at + (i == 0 || i == 3 ? 12 : 14)], QUADS[at + (i < 2 ? 13 : 15)])
                        .setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).setLight(light);
            }
        }
        buffers.endBatch(type);
        if (weather != null) weather.bindWrite(false);
        count = 0;
    }

    private static RenderType plain() {
        if (type == null) type = Types.create(false);
        return type;
    }

    private static RenderType layered() {
        if (layered == null) layered = Types.create(true);
        return layered;
    }

    private static final class Types extends RenderType {
        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                      boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
        }

        static RenderType create(boolean layered) {
            return RenderType.create(layered ? "kuvalich_blast_layered" : "kuvalich_blast", DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS,
                    1 << 16, false, false,
                    CompositeState.builder()
                            .setShaderState(new ShaderStateShard(() -> !layered && KuvaParticleShaders.soft() != null
                                    ? KuvaParticleShaders.soft() : GameRenderer.getParticleShader()))
                            .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_PARTICLES, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP)
                            .setWriteMaskState(layered ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                            .setOutputState(layered ? PARTICLES_TARGET : MAIN_TARGET)
                            .setCullState(NO_CULL)
                            .createCompositeState(false));
        }
    }
}
