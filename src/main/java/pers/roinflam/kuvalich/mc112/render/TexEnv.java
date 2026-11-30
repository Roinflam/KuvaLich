package pers.roinflam.kuvalich.mc112.render;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import javax.annotation.Nonnull;
import java.nio.FloatBuffer;

/**
 * 当前贴图单元的贴图环境（模式、组合参数、常量色）快照。
 * <p>
 * 1.12.2 原版画受伤变红的生物时会把第 0、1 两个单元切成 GL_COMBINE，而且只设它自己用到的几个参数，
 * 光照贴图那个单元的第二路透明度来源一直沿用默认值。所以改过组合参数的地方只还原模式不够：
 * 下回原版再切成 GL_COMBINE，留下的参数就生效了（透明度被常量顶掉，粒子、影子、生物身上的透明像素全画实）。
 * </p>
 */
public final class TexEnv {

    private static final int[] PARAMS = {
            GL11.GL_TEXTURE_ENV_MODE,
            GL13.GL_COMBINE_RGB, GL13.GL_COMBINE_ALPHA,
            GL13.GL_SOURCE0_RGB, GL13.GL_SOURCE1_RGB, GL13.GL_SOURCE2_RGB,
            GL13.GL_SOURCE0_ALPHA, GL13.GL_SOURCE1_ALPHA, GL13.GL_SOURCE2_ALPHA,
            GL13.GL_OPERAND0_RGB, GL13.GL_OPERAND1_RGB, GL13.GL_OPERAND2_RGB,
            GL13.GL_OPERAND0_ALPHA, GL13.GL_OPERAND1_ALPHA, GL13.GL_OPERAND2_ALPHA,
    };
    private static final FloatBuffer FLOATS = BufferUtils.createFloatBuffer(16);

    private final int[] values = new int[PARAMS.length];
    private final float[] color = new float[4];
    private final float rgbScale;
    private final float alphaScale;

    private TexEnv() {
        for (int i = 0; i < PARAMS.length; i++) {
            values[i] = GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, PARAMS[i]);
        }
        FLOATS.clear();
        GL11.glGetTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, FLOATS);
        for (int i = 0; i < 4; i++) {
            color[i] = FLOATS.get(i);
        }
        rgbScale = GL11.glGetTexEnvf(GL11.GL_TEXTURE_ENV, GL13.GL_RGB_SCALE);
        alphaScale = GL11.glGetTexEnvf(GL11.GL_TEXTURE_ENV, GL11.GL_ALPHA_SCALE);
    }

    /** 记下当前活动贴图单元的环境。 */
    @Nonnull
    public static TexEnv capture() {
        return new TexEnv();
    }

    /** 写回当前活动贴图单元（调用方负责切回记录时的那个单元）。 */
    public void restore() {
        // 模式放最后：先把参数摆好再切模式
        for (int i = 1; i < PARAMS.length; i++) {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, PARAMS[i], values[i]);
        }
        FLOATS.clear();
        FLOATS.put(color).flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, FLOATS);
        GL11.glTexEnvf(GL11.GL_TEXTURE_ENV, GL13.GL_RGB_SCALE, rgbScale);
        GL11.glTexEnvf(GL11.GL_TEXTURE_ENV, GL11.GL_ALPHA_SCALE, alphaScale);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, PARAMS[0], values[0]);
    }
}
