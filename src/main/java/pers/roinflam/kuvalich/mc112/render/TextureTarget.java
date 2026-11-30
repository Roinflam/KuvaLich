package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;

import javax.annotation.Nonnull;

/**
 * 1.20.1 {@code TextureTarget} 的同名替身，包住 1.12.2 的 {@link Framebuffer}。
 * <p>
 * 显卡或设置不支持帧缓冲时 {@link #available()} 为 false，各调用点自己走退路（E.3 不超采样、E.6 直接画）；
 * 这时构造照样不抛异常，但画进去的东西不会留下。
 * </p>
 */
public final class TextureTarget {

    public int width;
    public int height;
    public int viewWidth;
    public int viewHeight;
    private final boolean useDepth;
    private final Framebuffer fb;
    private float clearR;
    private float clearG;
    private float clearB;
    private float clearA;

    public TextureTarget(int width, int height, boolean useDepth, boolean onOsx) {
        this.useDepth = useDepth;
        this.fb = new Framebuffer(Math.max(1, width), Math.max(1, height), useDepth);
        sync();
    }

    /** 这台机器上帧缓冲能不能用。 */
    public static boolean available() {
        return OpenGlHelper.isFramebufferEnabled();
    }

    private void sync() {
        width = fb.framebufferTextureWidth;
        height = fb.framebufferTextureHeight;
        viewWidth = fb.framebufferWidth;
        viewHeight = fb.framebufferHeight;
    }

    public void resize(int width, int height, boolean onOsx) {
        if (width == viewWidth && height == viewHeight) {
            return;
        }
        fb.createBindFramebuffer(Math.max(1, width), Math.max(1, height));
        sync();
    }

    /** 绑成写入目标；{@code setViewport} 为 true 时视口设成缓冲大小。 */
    public void bindWrite(boolean setViewport) {
        fb.bindFramebuffer(setViewport);
    }

    /** 写完换回主画面。 */
    public void unbindWrite() {
        fb.unbindFramebuffer();
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
    }

    public void bindRead() {
        fb.bindFramebufferTexture();
    }

    public void unbindRead() {
        fb.unbindFramebufferTexture();
    }

    public int getColorTextureId() {
        return fb.framebufferTexture;
    }

    public void setClearColor(float r, float g, float b, float a) {
        clearR = r;
        clearG = g;
        clearB = b;
        clearA = a;
        fb.setFramebufferColor(r, g, b, a);
    }

    /** 清成清屏色（带深度的连深度一起清）。清完解绑，同 1.20.1，要接着画先 {@link #bindWrite}。 */
    public void clear(boolean onOsx) {
        fb.setFramebufferColor(clearR, clearG, clearB, clearA);
        fb.framebufferClear();
    }

    /** 采样过滤，{@code GL_NEAREST} / {@code GL_LINEAR}。 */
    public void setFilterMode(int glFilter) {
        fb.setFramebufferFilter(glFilter);
    }

    public boolean useDepth() {
        return useDepth;
    }

    public void destroyBuffers() {
        fb.deleteFramebuffer();
    }

    @Nonnull
    public Framebuffer unwrap() {
        return fb;
    }

    /** 顶替 {@code Minecraft.getMainRenderTarget().bindWrite(true)}。 */
    public static void bindMainWrite() {
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
    }
}
