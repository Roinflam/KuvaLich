package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.nio.FloatBuffer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 本模组自建的渲染类型在 1.12.2 的样子：每种是一段进出成对的 GL 状态（{@link GlPreset}）加顶点格式。
 * <p>
 * 用法一：交给 {@link MultiBufferSource}，它在 {@code endBatch} 时自己进出。
 * 用法二：手画时 {@code GlStateSnapshot s = GlPresets.FX_ADD.state().enter(); ……; s.restore();}。
 * 只包住真正画的那一小段，不碰矩阵。每种进入时改哪些、退出时还原哪些，都只限下面写到的那几项；
 * 没写到的（绑定的贴图、矩阵、颜色写掩码）进出都不动。
 * </p>
 * <p>
 * 1.20.1 里三个自制着色器（加法粒子、柔和粒子、加法几何）只是为了「低透明度的片元不丢、雾里熄灭」，
 * 这里用关 alpha 测试和临时把雾色设成黑来做：加色混合下黑雾等于随距离熄灭。
 * </p>
 */
public final class GlPresets {

    private static final int SRC_ALPHA = GL11.GL_SRC_ALPHA;
    private static final int ONE = GL11.GL_ONE;
    private static final int ZERO = GL11.GL_ZERO;
    private static final int ONE_MINUS_SRC_ALPHA = GL11.GL_ONE_MINUS_SRC_ALPHA;

    /**
     * 界面色块（1.20.1 {@code RenderType.gui()}）。进：关贴图、开混合（SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE,
     * ONE_MINUS_SRC_ALPHA）、alpha 测试只丢全透明、平滑着色、深度 LEQUAL；退：这几项还原。
     */
    public static final RenderType GUI = RenderType.create("gui", DefaultVertexFormats.POSITION_COLOR, Mode.QUADS, 256,
            spec().texture(false).blend(true).blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)
                    .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.0F).smooth().depthFunc(GL11.GL_LEQUAL));

    /**
     * 1.20.1 {@code RenderType.lightning()}。进：关贴图、关雾、关光照、关 alpha 测试、加色混合（SRC_ALPHA, ONE）、
     * 只写颜色不写深度、深度 LEQUAL、平滑着色；退：这几项还原。
     */
    public static final RenderType LIGHTNING = RenderType.create("lightning", DefaultVertexFormats.POSITION_COLOR,
            Mode.QUADS, 256, colorGeometry(true, false));

    /** 幻纹的加色批（kuvalich_ephemera_add）。粒子格式、方块图集、光照贴图开、加色、只写颜色、不剔除、关 alpha 测试、黑雾。 */
    public static final RenderType EPHEMERA_ADD = RenderType.create("kuvalich_ephemera_add",
            DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP, Mode.QUADS, 8192, particleState(true, true));

    /** 幻纹的半透明批（kuvalich_ephemera_translucent）。同上，混合换成半透明，雾照常。 */
    public static final RenderType EPHEMERA_TRANSLUCENT = RenderType.create("kuvalich_ephemera_translucent",
            DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP, Mode.QUADS, 8192, particleState(false, true));

    /** 特效几何的加色批（kuvalich_fx_add）：纯色、加色、只写颜色、不剔除、关 alpha 测试、黑雾。 */
    public static final RenderType FX_ADD = RenderType.create("kuvalich_fx_add", DefaultVertexFormats.POSITION_COLOR,
            Mode.QUADS, 8192, colorGeometry(true, true));

    /** 特效几何的半透明批（kuvalich_fx_translucent）：纯色、半透明、只写颜色、不剔除、关雾（1.20.1 用闪电着色器，没有雾）。 */
    public static final RenderType FX_TRANSLUCENT = RenderType.create("kuvalich_fx_translucent",
            DefaultVertexFormats.POSITION_COLOR, Mode.QUADS, 8192, colorGeometry(false, false));

    /** 玄骸状态特效的加色批（kuvalich_state_add），状态同 {@link #FX_ADD}。 */
    public static final RenderType STATE_ADD = RenderType.create("kuvalich_state_add", DefaultVertexFormats.POSITION_COLOR,
            Mode.QUADS, 4096, colorGeometry(true, true));

    /** 玄骸状态特效的半透明批（kuvalich_state_translucent），状态同 {@link #FX_TRANSLUCENT}。 */
    public static final RenderType STATE_TRANSLUCENT = RenderType.create("kuvalich_state_translucent",
            DefaultVertexFormats.POSITION_COLOR, Mode.QUADS, 4096, colorGeometry(false, false));

    /**
     * 外轮廓壳（kuvalich_rim_hull）。1.20.1 是实体格式 + 发光半透明实体着色器 + 白贴图 + 剔正面。
     * 进：开贴图（调用方绑白贴图）、关光照、关光照贴图、半透明混合、剔除开且剔正面、只写颜色、alpha 测试只丢全透明；
     * 退：这几项还原，剔除面改回进入前的。格式用 POSITION_TEX_COLOR_NORMAL（1.12.2 没有覆盖层坐标）。
     */
    public static final RenderType RIM_HULL = RenderType.create("kuvalich_rim_hull",
            DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL, Mode.QUADS, 256,
            spec().texture(true).lighting(false).lightmap(false).blend(true)
                    .blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)
                    .cull(true).cullFace(GL11.GL_FRONT).depthTest(true).depthFunc(GL11.GL_LEQUAL).depthMask(false)
                    .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.0F).smooth());

    /** 磁力条带的加色批（kuvalich_magnetic_bands_add）：纯色、加色、只写颜色、不剔除、关雾（1.20.1 的纯色着色器没有雾）。 */
    public static final RenderType BANDS_ADD = RenderType.create("kuvalich_magnetic_bands_add",
            DefaultVertexFormats.POSITION_COLOR, Mode.QUADS, 2048, colorGeometry(true, false));

    /** 磁力条带的半透明批（kuvalich_magnetic_bands）。 */
    public static final RenderType BANDS_TRANSLUCENT = RenderType.create("kuvalich_magnetic_bands",
            DefaultVertexFormats.POSITION_COLOR, Mode.QUADS, 2048, colorGeometry(false, false));

    /**
     * 自制粒子的加色批（粒子渲染类型 ADDITIVE）。粒子格式、开贴图（不绑，粒子自己绑）、光照贴图开、加色、
     * 不写深度、关 alpha 测试、黑雾。
     */
    public static final RenderType PARTICLE_ADD = RenderType.create("kuvalich_particle_add",
            DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP, Mode.QUADS, 8192, particleState(true, false));

    /** 自制粒子的柔和批（粒子渲染类型 SOFT）：同上，混合换成半透明，雾照常。 */
    public static final RenderType PARTICLE_SOFT = RenderType.create("kuvalich_particle_soft",
            DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP, Mode.QUADS, 8192, particleState(false, false));

    /**
     * 实体顶点格式：位置、颜色、贴图、光照贴图、法线（1.20.1 {@code NEW_ENTITY} 去掉覆盖层坐标；
     * 1.12.2 没有受击变红那张覆盖贴图，{@code overlayCoords} 写进来直接丢掉）。
     */
    public static final VertexFormat ENTITY = new VertexFormat()
            .addElement(DefaultVertexFormats.POSITION_3F)
            .addElement(DefaultVertexFormats.COLOR_4UB)
            .addElement(DefaultVertexFormats.TEX_2F)
            .addElement(DefaultVertexFormats.TEX_2S)
            .addElement(DefaultVertexFormats.NORMAL_3B)
            .addElement(DefaultVertexFormats.PADDING_1B);

    /** 1.20.1 原版那几种带贴图的实体渲染类型。 */
    public enum EntityKind {
        /** 进：绑贴图、开贴图、关混合、alpha 测试 GREATER 0.1、不剔除、开光照和光照贴图、写深度、平滑着色；退：这几项还原。 */
        CUTOUT_NO_CULL,
        /** 进：同上，混合开（半透明），alpha 测试只丢全透明；退：这几项还原。 */
        TRANSLUCENT,
        /** 进：绑贴图、半透明混合、不剔除、关光照和光照贴图（不受明暗影响）、不写深度、alpha 测试只丢全透明；退：这几项还原。 */
        TRANSLUCENT_EMISSIVE,
        /** 进：绑贴图、加色混合（ONE, ONE）、剔除开、关光照和光照贴图、不写深度、关 alpha 测试、黑雾；退：这几项还原。 */
        EYES
    }

    private static final Map<EntityKind, Map<ResourceLocation, RenderType>> ENTITY_TYPES = new EnumMap<>(EntityKind.class);

    private GlPresets() {
    }

    /** 同一张贴图返回同一个对象，{@link MultiBufferSource} 才能攒进同一批。 */
    @Nonnull
    static RenderType entity(@Nonnull EntityKind kind, @Nonnull ResourceLocation texture) {
        return ENTITY_TYPES.computeIfAbsent(kind, k -> new HashMap<>())
                .computeIfAbsent(texture, t -> RenderType.create("entity_" + kind.name().toLowerCase(Locale.ROOT) + "[" + t + "]",
                        ENTITY, Mode.QUADS, 256, entityState(kind, t)));
    }

    private static Spec entityState(EntityKind kind, ResourceLocation texture) {
        Spec s = spec().bind(texture).texture(true).depthTest(true).depthFunc(GL11.GL_LEQUAL).smooth().white();
        switch (kind) {
            case CUTOUT_NO_CULL:
                return s.blend(false).alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.1F).cull(false)
                        .lighting(true).lightmap(true).depthMask(true);
            case TRANSLUCENT:
                return s.blend(true).blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)
                        .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.0F).cull(false)
                        .lighting(true).lightmap(true).depthMask(true);
            case TRANSLUCENT_EMISSIVE:
                return s.blend(true).blendFunc(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)
                        .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.0F).cull(false)
                        .lighting(false).lightmap(false).depthMask(false);
            default:
                return s.blend(true).blendFunc(ONE, ONE, ONE, ONE).alphaTest(false).cull(true)
                        .lighting(false).lightmap(false).depthMask(false).blackFog();
        }
    }

    /** 只记下当前状态、不设任何东西；{@code restore()} 会把记下的每一项都写回去。 */
    @Nonnull
    public static GlStateSnapshot capture() {
        return GlStateSnapshot.capture(GlStateSnapshot.ALL);
    }

    /** 自己拼一套状态，没调到的项进出都不动。 */
    @Nonnull
    public static Spec spec() {
        return new Spec();
    }

    private static Spec colorGeometry(boolean additive, boolean blackFog) {
        Spec s = spec().texture(false).lighting(false).lightmap(false).alphaTest(false).blend(true)
                .blendFunc(SRC_ALPHA, additive ? ONE : ONE_MINUS_SRC_ALPHA, ONE, additive ? ONE : ONE_MINUS_SRC_ALPHA)
                .cull(false).depthTest(true).depthFunc(GL11.GL_LEQUAL).depthMask(false).smooth().white();
        return blackFog ? s.blackFog() : s.fog(false);
    }

    private static Spec particleState(boolean additive, boolean blockAtlas) {
        Spec s = spec().texture(true).lighting(false).lightmap(true).alphaTest(false).blend(true)
                .blendFunc(SRC_ALPHA, additive ? ONE : ONE_MINUS_SRC_ALPHA, ONE, additive ? ONE : ONE_MINUS_SRC_ALPHA)
                .cull(false).depthTest(true).depthFunc(GL11.GL_LEQUAL).depthMask(false).white();
        if (blockAtlas) {
            s.bindBlockAtlas();
        }
        return additive ? s.blackFog() : s;
    }

    /** 状态的具体内容：每一项为 null 表示不动。 */
    public static final class Spec implements GlPreset {

        private static final FloatBuffer FOG = BufferUtils.createFloatBuffer(16);

        @Nullable
        private Boolean fog;
        @Nullable
        private Boolean lighting;
        @Nullable
        private Boolean alphaTest;
        @Nullable
        private Boolean blend;
        @Nullable
        private Boolean cull;
        @Nullable
        private Boolean texture;
        @Nullable
        private Boolean depthTest;
        @Nullable
        private Boolean depthMask;
        @Nullable
        private Boolean lightmap;
        @Nullable
        private Integer shadeModel;
        @Nullable
        private Integer depthFunc;
        @Nullable
        private Integer cullFace;
        @Nullable
        private int[] blendFunc;
        @Nullable
        private Integer alphaFunc;
        private float alphaRef;
        @Nullable
        private float[] fogColor;
        private boolean white;
        private boolean bindAtlas;
        @Nullable
        private ResourceLocation bindTexture;
        private int mask;

        private Spec() {
        }

        public Spec fog(boolean v) {
            fog = v;
            mask |= GlStateSnapshot.FOG;
            return this;
        }

        /** 雾照开，雾色临时换成黑：加色混合下等于随雾熄灭。 */
        public Spec blackFog() {
            fogColor = new float[]{0.0F, 0.0F, 0.0F, 1.0F};
            mask |= GlStateSnapshot.FOG_COLOR;
            return this;
        }

        public Spec lighting(boolean v) {
            lighting = v;
            mask |= GlStateSnapshot.LIGHTING;
            return this;
        }

        public Spec alphaTest(boolean v) {
            alphaTest = v;
            mask |= GlStateSnapshot.ALPHA_TEST;
            return this;
        }

        public Spec alphaFunc(int func, float ref) {
            alphaFunc = func;
            alphaRef = ref;
            mask |= GlStateSnapshot.ALPHA_FUNC;
            return this;
        }

        public Spec blend(boolean v) {
            blend = v;
            mask |= GlStateSnapshot.BLEND;
            return this;
        }

        public Spec blendFunc(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
            blendFunc = new int[]{srcRgb, dstRgb, srcAlpha, dstAlpha};
            mask |= GlStateSnapshot.BLEND_FUNC;
            return this;
        }

        public Spec cull(boolean v) {
            cull = v;
            mask |= GlStateSnapshot.CULL;
            return this;
        }

        /** {@code GL_FRONT} / {@code GL_BACK}。负缩放会翻转面朝向，要剔哪一面在这里定，别在调用点各自开关。 */
        public Spec cullFace(int face) {
            cullFace = face;
            mask |= GlStateSnapshot.CULL_FACE;
            return this;
        }

        public Spec texture(boolean v) {
            texture = v;
            mask |= GlStateSnapshot.TEXTURE;
            return this;
        }

        /** 绑方块图集。绑定的贴图不还原：谁要画贴图都会自己先绑。 */
        public Spec bindBlockAtlas() {
            bindAtlas = true;
            return this;
        }

        /** 进入时绑这张贴图，同 {@link #bindBlockAtlas()} 不还原。 */
        public Spec bind(@Nonnull ResourceLocation texture) {
            bindTexture = texture;
            return this;
        }

        public Spec smooth() {
            shadeModel = GL11.GL_SMOOTH;
            mask |= GlStateSnapshot.SHADE_MODEL;
            return this;
        }

        public Spec depthTest(boolean v) {
            depthTest = v;
            mask |= GlStateSnapshot.DEPTH_TEST;
            return this;
        }

        public Spec depthFunc(int func) {
            depthFunc = func;
            mask |= GlStateSnapshot.DEPTH_FUNC;
            return this;
        }

        public Spec depthMask(boolean v) {
            depthMask = v;
            mask |= GlStateSnapshot.DEPTH_MASK;
            return this;
        }

        public Spec lightmap(boolean v) {
            lightmap = v;
            mask |= GlStateSnapshot.LIGHTMAP;
            return this;
        }

        /** 当前颜色设成白（固定管线下没有逐顶点颜色时会乘上它）。 */
        public Spec white() {
            white = true;
            mask |= GlStateSnapshot.COLOR;
            return this;
        }

        @Override
        public GlStateSnapshot enter() {
            GlStateSnapshot snapshot = GlStateSnapshot.capture(mask);
            if (fog != null) {
                if (fog) {
                    GlStateManager.enableFog();
                } else {
                    GlStateManager.disableFog();
                }
            }
            if (fogColor != null) {
                FOG.clear();
                FOG.put(fogColor).flip();
                GL11.glFog(GL11.GL_FOG_COLOR, FOG);
            }
            if (lighting != null) {
                if (lighting) {
                    GlStateManager.enableLighting();
                } else {
                    GlStateManager.disableLighting();
                }
            }
            if (alphaFunc != null) {
                GlStateManager.alphaFunc(alphaFunc, alphaRef);
            }
            if (alphaTest != null) {
                if (alphaTest) {
                    GlStateManager.enableAlpha();
                } else {
                    GlStateManager.disableAlpha();
                }
            }
            if (blendFunc != null) {
                GlStateManager.tryBlendFuncSeparate(blendFunc[0], blendFunc[1], blendFunc[2], blendFunc[3]);
            }
            if (blend != null) {
                if (blend) {
                    GlStateManager.enableBlend();
                } else {
                    GlStateManager.disableBlend();
                }
            }
            if (cullFace != null) {
                GlStateManager.cullFace(cullFace == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT : GlStateManager.CullFace.BACK);
            }
            if (cull != null) {
                if (cull) {
                    GlStateManager.enableCull();
                } else {
                    GlStateManager.disableCull();
                }
            }
            if (texture != null) {
                if (texture) {
                    GlStateManager.enableTexture2D();
                } else {
                    GlStateManager.disableTexture2D();
                }
            }
            if (bindAtlas) {
                Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            } else if (bindTexture != null) {
                Minecraft.getMinecraft().getTextureManager().bindTexture(bindTexture);
            }
            if (depthFunc != null) {
                GlStateManager.depthFunc(depthFunc);
            }
            if (depthTest != null) {
                if (depthTest) {
                    GlStateManager.enableDepth();
                } else {
                    GlStateManager.disableDepth();
                }
            }
            if (depthMask != null) {
                GlStateManager.depthMask(depthMask);
            }
            if (shadeModel != null) {
                GlStateManager.shadeModel(shadeModel);
            }
            if (lightmap != null) {
                if (lightmap) {
                    Minecraft.getMinecraft().entityRenderer.enableLightmap();
                } else {
                    Minecraft.getMinecraft().entityRenderer.disableLightmap();
                }
            }
            if (white) {
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            }
            return snapshot;
        }
    }
}
