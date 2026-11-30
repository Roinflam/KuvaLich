package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;
import org.lwjgl.BufferUtils;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 自建的 GLSL 120 程序（顶替 1.20.1 的 {@code ShaderInstance}，只给通讯窗合成用）。
 * <p>
 * 顶点走固定管线的内建量（{@code gl_Vertex} / {@code gl_MultiTexCoord0} / {@code gl_Color} /
 * {@code gl_ModelViewProjectionMatrix}），所以 {@link Tesselator} 喂的 POSITION_TEX_COLOR 顶点可以直接画；
 * uniform 没有默认值，每帧自己设。只在 HUD 阶段用：世界渲染阶段 OptiFine 的光影程序还在用，
 * 画完一定 {@link #release()}（{@code glUseProgram(0)}）。
 * </p>
 * <p>
 * {@link #load} 失败（不支持着色器、编译或链接出错）时返回 null 并记一次日志，同一对源文件之后不再试，
 * 调用方按 null 走退路。
 * </p>
 */
public final class GlslProgram {

    private static final Map<String, Boolean> FAILED = new HashMap<>();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer VEC = BufferUtils.createFloatBuffer(4);

    private final int program;
    private final Map<String, Integer> uniforms = new HashMap<>();
    private boolean closed;

    private GlslProgram(int program) {
        this.program = program;
    }

    /** 着色器这台机器上能不能用（1.12.2 的设置里关了着色器也算不能用）。 */
    public static boolean supported() {
        return OpenGlHelper.shadersSupported;
    }

    /**
     * 读、编译、链接一个程序。
     *
     * @param vertex   顶点着色器，如 {@code kuvalich:shaders/core/kl_comm_composite.vsh}
     * @param fragment 片元着色器
     * @return 失败时 null
     */
    @Nullable
    public static GlslProgram load(@Nonnull ResourceLocation vertex, @Nonnull ResourceLocation fragment) {
        String key = vertex + "|" + fragment;
        if (FAILED.containsKey(key) || !supported()) {
            return null;
        }
        int vs = 0;
        int fs = 0;
        int prog = 0;
        try {
            vs = compile(vertex, OpenGlHelper.GL_VERTEX_SHADER);
            fs = compile(fragment, OpenGlHelper.GL_FRAGMENT_SHADER);
            prog = OpenGlHelper.glCreateProgram();
            OpenGlHelper.glAttachShader(prog, vs);
            OpenGlHelper.glAttachShader(prog, fs);
            OpenGlHelper.glLinkProgram(prog);
            if (OpenGlHelper.glGetProgrami(prog, OpenGlHelper.GL_LINK_STATUS) == 0) {
                throw new IOException("链接失败：" + OpenGlHelper.glGetProgramInfoLog(prog, 32768));
            }
            // 链接完着色器对象就可以删了，程序里留着一份
            OpenGlHelper.glDeleteShader(vs);
            OpenGlHelper.glDeleteShader(fs);
            return new GlslProgram(prog);
        } catch (IOException | RuntimeException e) {
            FAILED.put(key, Boolean.TRUE);
            LogUtil.warn("着色器 " + key + " 建不起来，改走退路：" + e.getMessage());
            if (vs != 0) {
                OpenGlHelper.glDeleteShader(vs);
            }
            if (fs != 0) {
                OpenGlHelper.glDeleteShader(fs);
            }
            if (prog != 0) {
                OpenGlHelper.glDeleteProgram(prog);
            }
            return null;
        }
    }

    private static int compile(ResourceLocation location, int type) throws IOException {
        String source;
        try (IResource res = Minecraft.getMinecraft().getResourceManager().getResource(location);
             InputStream in = res.getInputStream()) {
            source = IOUtils.toString(in, StandardCharsets.UTF_8);
        }
        byte[] bytes = source.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buf = BufferUtils.createByteBuffer(bytes.length);
        buf.put(bytes).flip();
        int shader = OpenGlHelper.glCreateShader(type);
        OpenGlHelper.glShaderSource(shader, buf);
        OpenGlHelper.glCompileShader(shader);
        if (OpenGlHelper.glGetShaderi(shader, OpenGlHelper.GL_COMPILE_STATUS) == 0) {
            String log = OpenGlHelper.glGetShaderInfoLog(shader, 32768);
            OpenGlHelper.glDeleteShader(shader);
            throw new IOException(location + " 编译失败：" + log);
        }
        return shader;
    }

    public void use() {
        OpenGlHelper.glUseProgram(program);
    }

    /** 换回固定管线。 */
    public static void release() {
        OpenGlHelper.glUseProgram(0);
    }

    /** uniform 位置，没有（被编译器优化掉也算）时 -1，设值时跳过。 */
    public int uniform(@Nonnull String name) {
        Integer loc = uniforms.get(name);
        if (loc == null) {
            loc = OpenGlHelper.glGetUniformLocation(program, name);
            uniforms.put(name, loc);
        }
        return loc;
    }

    /** 下面这些要在 {@link #use()} 之后调。 */
    public void set1i(String name, int v) {
        int loc = uniform(name);
        if (loc >= 0) {
            OpenGlHelper.glUniform1i(loc, v);
        }
    }

    public void set1f(String name, float v) {
        setf(name, 1, v, 0, 0, 0);
    }

    public void set2f(String name, float x, float y) {
        setf(name, 2, x, y, 0, 0);
    }

    public void set3f(String name, float x, float y, float z) {
        setf(name, 3, x, y, z, 0);
    }

    public void set4f(String name, float x, float y, float z, float w) {
        setf(name, 4, x, y, z, w);
    }

    private void setf(String name, int n, float x, float y, float z, float w) {
        int loc = uniform(name);
        if (loc < 0) {
            return;
        }
        VEC.clear();
        VEC.put(x);
        if (n > 1) {
            VEC.put(y);
        }
        if (n > 2) {
            VEC.put(z);
        }
        if (n > 3) {
            VEC.put(w);
        }
        VEC.flip();
        switch (n) {
            case 1:
                OpenGlHelper.glUniform1(loc, VEC);
                break;
            case 2:
                OpenGlHelper.glUniform2(loc, VEC);
                break;
            case 3:
                OpenGlHelper.glUniform3(loc, VEC);
                break;
            default:
                OpenGlHelper.glUniform4(loc, VEC);
                break;
        }
    }

    public void setMatrix(String name, pers.roinflam.kuvalich.mc112.math.Matrix4f m) {
        int loc = uniform(name);
        if (loc < 0) {
            return;
        }
        MATRIX.clear();
        m.get(MATRIX);
        MATRIX.rewind();
        OpenGlHelper.glUniformMatrix4(loc, false, MATRIX);
    }

    public void close() {
        if (!closed) {
            closed = true;
            OpenGlHelper.glDeleteProgram(program);
        }
    }

    public boolean isClosed() {
        return closed;
    }
}
