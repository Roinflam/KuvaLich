package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.util.BlockRenderLayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.nio.FloatBuffer;

/**
 * 1.12.2：物品的顶点自带颜色，GL 当前颜色乘不进去，{@code setShaderColor} 对物品不起作用。
 * 着色器颜色不是白色时，借光照贴图那个贴图单元做一次固定管线的贴图组合，把上一级的结果再乘一个常量颜色。
 * 那个单元在界面里本来关着，画完原样收回。
 */
final class ItemTint {

    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(4);

    private static boolean wasEnabled;
    private static int prevTexture;
    private static int prevMode;

    private ItemTint() {
    }

    /** 1.20.1 界面里方块物品（半透明的除外）用的是不混合的渲染类型，着色器颜色的透明度不起作用 */
    static float effectiveAlpha(ItemStack stack, float alpha) {
        if (alpha >= 1.0F || !(stack.getItem() instanceof ItemBlock)) {
            return alpha;
        }
        return ((ItemBlock) stack.getItem()).getBlock().getBlockLayer() == BlockRenderLayer.TRANSLUCENT ? alpha : 1.0F;
    }

    static boolean begin(float r, float g, float b, float a) {
        if (r >= 1.0F && g >= 1.0F && b >= 1.0F && a >= 1.0F) {
            return false;
        }
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        wasEnabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        prevTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        prevMode = GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE);
        GlStateManager.enableTexture2D();
        // 缓存和实际对不上时 GlStateManager 会跳过，直接再设一次
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        // 贴图本身不参与组合，只是这个单元要绑一张完整的贴图才算开着
        GlStateManager.bindTexture(TextureUtil.MISSING_TEXTURE.getGlTextureId());
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL13.GL_PREVIOUS);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL13.GL_PREVIOUS);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
        COLOR.clear();
        COLOR.put(r).put(g).put(b).put(a).flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, COLOR);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return true;
    }

    static void end() {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, prevMode);
        GlStateManager.bindTexture(prevTexture);
        if (!wasEnabled) {
            GlStateManager.disableTexture2D();
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}
