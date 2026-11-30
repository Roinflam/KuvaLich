package pers.roinflam.kuvalich.client.comm;

import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.render.BufferBuilder;
import pers.roinflam.kuvalich.mc112.render.BufferUploader;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.GlslProgram;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;

/**
 * 通讯窗的合成着色器 {@code kl_comm_composite}，以及肖像代码共用的「按自己的混合方式画一批」
 *
 * <p>1.12.2：没有着色器登记，程序自己建（GLSL 120，见 {@link GlslProgram}），第一次要用时才建。
 * 建不成（显卡不支持、编译或链接出错）时 {@link #composite()} 返回 null，肖像退回网格顶点羽化，
 * 日志由 {@link GlslProgram} 记一次，之后整局不再试。资源重载时扔掉重建，顺带作废肖像的离屏缓冲和假实体。</p>
 */
public final class CommShaders {

    /** 预乘 alpha 叠上去（缓冲里是预乘色） */
    public static final int BLEND_PREMULT = 0;
    /** 普通混合，往透明缓冲里画出来的就是预乘色 */
    public static final int BLEND_NORMAL = 1;
    /** 加法，只加颜色不动 alpha */
    public static final int BLEND_ADD = 2;

    private static final ResourceLocation VSH = KuvaIds.of(Reference.MOD_ID, "shaders/core/kl_comm_composite.vsh");
    private static final ResourceLocation FSH = KuvaIds.of(Reference.MOD_ID, "shaders/core/kl_comm_composite.fsh");

    // 1.20.1 的 position_color / position_tex_color 只丢 a = 0 的片元，1.12.2 默认丢 a < 0.1，淡烟和羽化边会整片没了
    private static final GlPreset[] BLENDS = {
            art(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA),
            art(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA),
            art(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE)
    };
    // 合成程序一个片元都不丢（a = 0 的预乘色照样叠），而固定管线的 alpha 测试在片元着色器之后照样生效，得关掉
    private static final GlPreset COMPOSITE = GlPresets.spec().blend(true)
            .blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            .alphaTest(false);

    @Nullable
    private static GlslProgram composite;
    private static boolean loaded;

    private CommShaders() {
    }

    private static GlPreset art(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        return GlPresets.spec().blend(true).blendFunc(srcRgb, dstRgb, srcAlpha, dstAlpha)
                .alphaTest(true).alphaFunc(GL11.GL_GREATER, 0.0F).lighting(false).fog(false);
    }

    /** 合成着色器；没建成时为 null（走退路） */
    @Nullable
    public static GlslProgram composite() {
        if (!loaded) {
            loaded = true;
            composite = GlslProgram.load(VSH, FSH);
        }
        return composite;
    }

    /** 资源重载：着色器文件、缓冲尺寸、贴图、模型都可能变了 */
    public static IResourceManagerReloadListener reloadListener() {
        return manager -> reload();
    }

    static void reload() {
        if (composite != null) {
            composite.close();
        }
        composite = null;
        loaded = false;
        CommPortraits.invalidate();
    }

    /** 用固定管线和指定混合方式画掉 builder 里的这一批（builder 已经 begin 并填好顶点） */
    static void draw(BufferBuilder builder, int blend) {
        BufferBuilder.RenderedBuffer rendered = builder.end();
        GlStateSnapshot s = BLENDS[blend == BLEND_PREMULT || blend == BLEND_ADD ? blend : BLEND_NORMAL].enter();
        try {
            BufferUploader.draw(rendered);
        } finally {
            s.restore();
        }
    }

    /**
     * 用合成程序画掉这一批，混合是预乘。调用前程序已经 {@code use()}、uniform 和两个采样器都设好了；
     * 画完换回固定管线
     */
    static void drawComposite(BufferBuilder builder) {
        BufferBuilder.RenderedBuffer rendered = builder.end();
        GlStateSnapshot s = COMPOSITE.enter();
        try {
            BufferUploader.draw(rendered);
        } finally {
            s.restore();
            GlslProgram.release();
        }
    }
}
