package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import javax.annotation.Nonnull;
import java.nio.FloatBuffer;

/**
 * 一次 GL 状态快照。
 * <p>
 * 记的是真实的 GL 状态（{@code glIsEnabled} / {@code glGet*}），不是 {@code GlStateManager} 的缓存：
 * {@code RenderWorldLastEvent} 也有别的模组订阅，进来时的状态不能当成定值。
 * 还原只改预设动过的那几项，而且一律走 {@code GlStateManager}（光照贴图走 {@code EntityRenderer}），
 * 不用 {@code glPushAttrib / glPopAttrib}：那两个绕过 {@code GlStateManager} 的缓存，缓存和真实状态一错位，
 * 后面别人调 {@code GlStateManager.enableX} 会被当成「已经开着」跳过。
 * </p>
 */
public final class GlStateSnapshot {

    static final int FOG = 1;
    static final int LIGHTING = 1 << 1;
    static final int ALPHA_TEST = 1 << 2;
    static final int BLEND = 1 << 3;
    static final int CULL = 1 << 4;
    static final int TEXTURE = 1 << 5;
    static final int DEPTH_TEST = 1 << 6;
    static final int DEPTH_MASK = 1 << 7;
    static final int SHADE_MODEL = 1 << 8;
    static final int DEPTH_FUNC = 1 << 9;
    static final int BLEND_FUNC = 1 << 10;
    static final int LIGHTMAP = 1 << 11;
    static final int COLOR = 1 << 12;
    static final int ALPHA_FUNC = 1 << 13;
    static final int CULL_FACE = 1 << 14;
    static final int FOG_COLOR = 1 << 15;
    static final int ALL = (1 << 16) - 1;

    private static final FloatBuffer FLOATS = BufferUtils.createFloatBuffer(16);

    private final int changed;
    private boolean fog;
    private boolean lighting;
    private boolean alphaTest;
    private boolean blend;
    private boolean cull;
    private boolean texture;
    private boolean depthTest;
    private boolean depthMask;
    private int shadeModel;
    private int depthFunc;
    private int blendSrcRgb;
    private int blendDstRgb;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private int alphaFunc;
    private float alphaRef;
    private boolean lightmap;
    private int cullFace;
    private final float[] color = new float[4];
    private final float[] fogColor = new float[4];

    private GlStateSnapshot(int changed) {
        this.changed = changed;
        // 只查要还原的项：glGet 是同步调用，粒子、特效每帧要进出好几次
        if ((changed & FOG) != 0) {
            fog = GL11.glIsEnabled(GL11.GL_FOG);
        }
        if ((changed & LIGHTING) != 0) {
            lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        }
        if ((changed & ALPHA_TEST) != 0) {
            alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        }
        if ((changed & BLEND) != 0) {
            blend = GL11.glIsEnabled(GL11.GL_BLEND);
        }
        if ((changed & CULL) != 0) {
            cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        }
        if ((changed & TEXTURE) != 0) {
            texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        }
        if ((changed & DEPTH_TEST) != 0) {
            depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        }
        if ((changed & DEPTH_MASK) != 0) {
            depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        }
        if ((changed & SHADE_MODEL) != 0) {
            shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
        }
        if ((changed & DEPTH_FUNC) != 0) {
            depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        }
        if ((changed & BLEND_FUNC) != 0) {
            blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        }
        if ((changed & ALPHA_FUNC) != 0) {
            alphaFunc = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
            alphaRef = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
        }
        if ((changed & LIGHTMAP) != 0) {
            // 光照贴图在第二个贴图单元上，查完切回默认单元
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            lightmap = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
        if ((changed & CULL_FACE) != 0) {
            cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        }
        if ((changed & COLOR) != 0) {
            read(GL11.GL_CURRENT_COLOR, color);
        }
        if ((changed & FOG_COLOR) != 0) {
            read(GL11.GL_FOG_COLOR, fogColor);
        }
    }

    private static void read(int name, float[] out) {
        FLOATS.clear();
        GL11.glGetFloat(name, FLOATS);
        for (int i = 0; i < 4; i++) {
            out[i] = FLOATS.get(i);
        }
    }

    @Nonnull
    static GlStateSnapshot capture(int changedMask) {
        return new GlStateSnapshot(changedMask);
    }

    /** 把预设改过的项还原成快照里的值。 */
    public void restore() {
        int c = changed;
        if ((c & FOG) != 0) {
            if (fog) {
                GlStateManager.enableFog();
            } else {
                GlStateManager.disableFog();
            }
        }
        if ((c & FOG_COLOR) != 0) {
            FLOATS.clear();
            FLOATS.put(fogColor).flip();
            GL11.glFog(GL11.GL_FOG_COLOR, FLOATS);
        }
        if ((c & LIGHTING) != 0) {
            if (lighting) {
                GlStateManager.enableLighting();
            } else {
                GlStateManager.disableLighting();
            }
        }
        if ((c & ALPHA_FUNC) != 0) {
            GlStateManager.alphaFunc(alphaFunc, alphaRef);
        }
        if ((c & ALPHA_TEST) != 0) {
            if (alphaTest) {
                GlStateManager.enableAlpha();
            } else {
                GlStateManager.disableAlpha();
            }
        }
        if ((c & BLEND_FUNC) != 0) {
            GlStateManager.tryBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        }
        if ((c & BLEND) != 0) {
            if (blend) {
                GlStateManager.enableBlend();
            } else {
                GlStateManager.disableBlend();
            }
        }
        if ((c & CULL_FACE) != 0) {
            GlStateManager.cullFace(cullFace == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT
                    : cullFace == GL11.GL_FRONT_AND_BACK ? GlStateManager.CullFace.FRONT_AND_BACK
                    : GlStateManager.CullFace.BACK);
        }
        if ((c & CULL) != 0) {
            if (cull) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
        }
        if ((c & TEXTURE) != 0) {
            if (texture) {
                GlStateManager.enableTexture2D();
            } else {
                GlStateManager.disableTexture2D();
            }
        }
        if ((c & DEPTH_FUNC) != 0) {
            GlStateManager.depthFunc(depthFunc);
        }
        if ((c & DEPTH_TEST) != 0) {
            if (depthTest) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
        }
        if ((c & DEPTH_MASK) != 0) {
            GlStateManager.depthMask(depthMask);
        }
        if ((c & SHADE_MODEL) != 0) {
            GlStateManager.shadeModel(shadeModel);
        }
        if ((c & LIGHTMAP) != 0) {
            if (lightmap) {
                Minecraft.getMinecraft().entityRenderer.enableLightmap();
            } else {
                Minecraft.getMinecraft().entityRenderer.disableLightmap();
            }
        }
        if ((c & COLOR) != 0) {
            GlStateManager.color(color[0], color[1], color[2], color[3]);
        }
    }
}
