package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.mc112.text.FormattedText;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * 1.20.1 {@code GuiGraphics} 的同名替身。
 * <p>
 * 和 1.20.1 一样带一个 {@link PoseStack}：色块、贴图在 CPU 上乘它；文字、物品走原版画法，画之前把它乘进 GL。
 * 连着的色块攒成一批，遇到别的画法、改状态（{@link RenderSystem} 的方法）、改裁剪时先画掉，所以先后和调用顺序一致。
 * 1.12.2：1.20.1 的色块和字都要等 {@code flush} 才上屏、贴图和物品当场画，同一帧里贴图会跑到前面写的色块下面；
 * 这里一律按调用顺序画，{@link #drawManaged} 只是跑一遍再画掉攒着的。
 * </p>
 * <p>
 * 1.12.2 的界面投影深度只有 ±1000（1.20.1 是 ±10000），z 别超出这个范围。物品照 1.20.1 画在 z + 150。
 * </p>
 */
public final class GuiGraphics {

    private static final int TOOLTIP_BACKGROUND = 0xF0100010;
    private static final int TOOLTIP_BORDER_TOP = 0x505000FF;
    private static final int TOOLTIP_BORDER_BOTTOM = 0x5028007F;
    /** 1.20.1 提示框画在 z = 400。 */
    private static final float TOOLTIP_Z = 400.0F;

    private static final WorldVertexBufferUploader UPLOADER = new WorldVertexBufferUploader();
    @Nullable
    private static net.minecraft.client.renderer.BufferBuilder fills;
    private static boolean filling;

    private final Minecraft minecraft;
    private final PoseStack pose = new PoseStack();
    private final MultiBufferSource.BufferSource buffers;
    private final Deque<int[]> scissors = new ArrayDeque<>();
    private int guiWidth;
    private int guiHeight;
    private int scaleFactor;

    public GuiGraphics(@Nonnull Minecraft minecraft) {
        this(minecraft, MultiBufferSource.immediate());
    }

    public GuiGraphics(@Nonnull Minecraft minecraft, @Nonnull MultiBufferSource.BufferSource buffers) {
        this.minecraft = minecraft;
        this.buffers = buffers;
        updateResolution();
    }

    private void updateResolution() {
        ScaledResolution res = new ScaledResolution(minecraft);
        guiWidth = res.getScaledWidth();
        guiHeight = res.getScaledHeight();
        scaleFactor = res.getScaleFactor();
    }

    /** 一帧开始（界面基类调）：重新读缩放。 */
    public void begin() {
        updateResolution();
    }

    /** 一帧结束（界面基类调）：画掉攒着的，收掉没配对的裁剪和变换。 */
    public void end() {
        flush();
        if (!scissors.isEmpty()) {
            scissors.clear();
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        pose.popAll();
    }

    @Nonnull
    public PoseStack pose() {
        return pose;
    }

    @Nonnull
    public MultiBufferSource.BufferSource bufferSource() {
        return buffers;
    }

    @Nonnull
    public Minecraft minecraft() {
        return minecraft;
    }

    public int guiWidth() {
        return guiWidth;
    }

    public int guiHeight() {
        return guiHeight;
    }

    /** 1.20.1 {@code setColor}：就是 {@link RenderSystem#setShaderColor}。 */
    public void setColor(float r, float g, float b, float a) {
        RenderSystem.setShaderColor(r, g, b, a);
    }

    public void flush() {
        flushPending();
        buffers.endBatch();
    }

    public void drawManaged(@Nonnull Runnable task) {
        task.run();
        flush();
    }

    // 色块

    /** 把所有画布攒着的色块画出去。改 GL 状态、换画法之前调。 */
    public static void flushPending() {
        if (!filling) {
            return;
        }
        filling = false;
        net.minecraft.client.renderer.BufferBuilder b = fills;
        if (b == null) {
            return;
        }
        b.finishDrawing();
        if (b.getVertexCount() == 0) {
            b.reset();
            return;
        }
        GlStateSnapshot s = GlPresets.GUI.state().enter();
        try {
            UPLOADER.draw(b);
        } finally {
            s.restore();
        }
    }

    private static net.minecraft.client.renderer.BufferBuilder fills() {
        net.minecraft.client.renderer.BufferBuilder b = fills;
        if (b == null) {
            b = new net.minecraft.client.renderer.BufferBuilder(1 << 18);
            fills = b;
        }
        if (!filling) {
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            filling = true;
        }
        return b;
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        fill(x1, y1, x2, y2, 0, color);
    }

    /** 坐标反了自动交换，同 1.20.1。 */
    public void fill(int x1, int y1, int x2, int y2, int z, int color) {
        if (x1 < x2) {
            int t = x1;
            x1 = x2;
            x2 = t;
        }
        if (y1 < y2) {
            int t = y1;
            y1 = y2;
            y2 = t;
        }
        quad(pose.last().pose(), x1, y1, x2, y2, z, color, color);
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int colorFrom, int colorTo) {
        fillGradient(x1, y1, x2, y2, 0, colorFrom, colorTo);
    }

    /** 上下渐变（上 {@code colorFrom}、下 {@code colorTo}）。 */
    public void fillGradient(int x1, int y1, int x2, int y2, int z, int colorFrom, int colorTo) {
        // 顶点绕向要和 fill 一致（逆时针）：提示框画在物品后面时背面剔除是开着的，绕反了整块被剔掉
        quad(pose.last().pose(), x2, y2, x1, y1, z, colorFrom, colorTo);
    }

    public void hLine(int x1, int x2, int y, int color) {
        if (x2 < x1) {
            int t = x1;
            x1 = x2;
            x2 = t;
        }
        fill(x1, y, x2 + 1, y + 1, color);
    }

    public void vLine(int x, int y1, int y2, int color) {
        if (y2 < y1) {
            int t = y1;
            y1 = y2;
            y2 = t;
        }
        fill(x, y1 + 1, x + 1, y2, color);
    }

    public void renderOutline(int x, int y, int width, int height, int color) {
        fill(x, y, x + width, y + 1, color);
        fill(x, y + height - 1, x + width, y + height, color);
        fill(x, y + 1, x + 1, y + height - 1, color);
        fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** 输入框选中文字的反色块（1.20.1 {@code RenderType.guiTextHighlight}，逻辑运算 OR_REVERSE）。 */
    public void fillHighlight(int x1, int y1, int x2, int y2) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        if (minX == maxX || minY == maxY) {
            return;
        }
        flushPending();
        Matrix4f m = pose.last().pose();
        net.minecraft.client.renderer.BufferBuilder b = net.minecraft.client.renderer.Tessellator.getInstance().getBuffer();
        GlStateManager.color(0.0F, 0.0F, 1.0F, 1.0F);
        GlStateManager.disableTexture2D();
        GlStateManager.enableColorLogic();
        GlStateManager.colorLogicOp(GlStateManager.LogicOp.OR_REVERSE);
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        vertex(b, m, minX, maxY, 0, 0xFF0000FF);
        vertex(b, m, maxX, maxY, 0, 0xFF0000FF);
        vertex(b, m, maxX, minY, 0, 0xFF0000FF);
        vertex(b, m, minX, minY, 0, 0xFF0000FF);
        net.minecraft.client.renderer.Tessellator.getInstance().draw();
        GlStateManager.disableColorLogic();
        GlStateManager.enableTexture2D();
        RenderSystem.restoreGlColor();
    }

    /** 左上 (minX, minY) 到右下 (maxX, maxY)；{@code top} 是上沿颜色。 */
    private static void quad(Matrix4f m, float maxX, float maxY, float minX, float minY, float z, int top, int bottom) {
        net.minecraft.client.renderer.BufferBuilder b = fills();
        top = RenderSystem.modulate(top);
        bottom = RenderSystem.modulate(bottom);
        vertex(b, m, minX, minY, z, top);
        vertex(b, m, minX, maxY, z, bottom);
        vertex(b, m, maxX, maxY, z, bottom);
        vertex(b, m, maxX, minY, z, top);
    }

    private static void vertex(net.minecraft.client.renderer.BufferBuilder b, Matrix4f m, float x, float y, float z, int argb) {
        float tx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
        float ty = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
        float tz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
        b.pos(tx, ty, tz).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
    }

    /** 按当前 GL 矩阵画一个色块（不乘姿态），给字体的底色用。 */
    static void fillRaw(float x1, float y1, float x2, float y2, float z, int color) {
        quad(IDENTITY, Math.max(x1, x2), Math.max(y1, y2), Math.min(x1, x2), Math.min(y1, y2), z, color, color);
        flushPending();
    }

    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final GlPreset BLIT_ALPHA = GlPresets.spec().alphaFunc(GL11.GL_GREATER, 0.0F);

    // 贴图

    /** 256×256 贴图上取一块，同 1.20.1 {@code blit(rl, x, y, u, v, w, h)}。 */
    public void blit(@Nonnull ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        blit(texture, x, y, 0, (float) u, (float) v, width, height, 256, 256);
    }

    public void blit(@Nonnull ResourceLocation texture, int x, int y, int z, float u, float v, int width, int height,
                     int texWidth, int texHeight) {
        blit(texture, x, x + width, y, y + height, z, width, height, u, v, texWidth, texHeight);
    }

    public void blit(@Nonnull ResourceLocation texture, int x, int y, float u, float v, int width, int height,
                     int texWidth, int texHeight) {
        blit(texture, x, y, width, height, u, v, width, height, texWidth, texHeight);
    }

    /** 画到 width×height，取贴图上 (u, v) 起 uWidth×vHeight 那一块（可以拉伸）。 */
    public void blit(@Nonnull ResourceLocation texture, int x, int y, int width, int height, float u, float v,
                     int uWidth, int vHeight, int texWidth, int texHeight) {
        blit(texture, x, x + width, y, y + height, 0, uWidth, vHeight, u, v, texWidth, texHeight);
    }

    private void blit(ResourceLocation texture, int x1, int x2, int y1, int y2, int z, int uWidth, int vHeight,
                      float u, float v, int texWidth, int texHeight) {
        innerBlit(texture, x1, x2, y1, y2, z, u / texWidth, (u + uWidth) / texWidth, v / texHeight,
                (v + vHeight) / texHeight);
    }

    /** 图集里的一格（1.12.2 只有方块图集）。 */
    public void blit(int x, int y, int z, int width, int height, @Nonnull TextureAtlasSprite sprite) {
        innerBlit(TextureMap.LOCATION_BLOCKS_TEXTURE, x, x + width, y, y + height, z,
                sprite.getMinU(), sprite.getMaxU(), sprite.getMinV(), sprite.getMaxV());
    }

    /** 直接给贴图坐标（0~1）。 */
    public void innerBlit(@Nonnull ResourceLocation texture, int x1, int x2, int y1, int y2, int z,
                          float u0, float u1, float v0, float v1) {
        flushPending();
        minecraft.getTextureManager().bindTexture(texture);
        RenderSystem.restoreGlColor();
        GlStateManager.enableTexture2D();
        Matrix4f m = pose.last().pose();
        net.minecraft.client.renderer.BufferBuilder b = net.minecraft.client.renderer.Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        texVertex(b, m, x1, y1, z, u0, v0);
        texVertex(b, m, x1, y2, z, u0, v1);
        texVertex(b, m, x2, y2, z, u1, v1);
        texVertex(b, m, x2, y1, z, u1, v0);
        // 1.20.1 的 position_tex 只丢 a = 0，1.12.2 默认丢 a < 0.1
        GlStateSnapshot s = BLIT_ALPHA.enter();
        try {
            net.minecraft.client.renderer.Tessellator.getInstance().draw();
        } finally {
            s.restore();
        }
    }

    private static void texVertex(net.minecraft.client.renderer.BufferBuilder b, Matrix4f m, float x, float y, float z,
                                  float u, float v) {
        float tx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
        float ty = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
        float tz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
        b.pos(tx, ty, tz).tex(u, v).endVertex();
    }

    // 裁剪

    /** 和外层裁剪区取交集，可以嵌套；坐标是界面坐标，不跟姿态变换（同 1.20.1）。 */
    public void enableScissor(int x1, int y1, int x2, int y2) {
        int[] rect = {x1, y1, Math.max(x1, x2), Math.max(y1, y2)};
        int[] outer = scissors.peek();
        if (outer != null) {
            int left = Math.max(rect[0], outer[0]);
            int top = Math.max(rect[1], outer[1]);
            int right = Math.min(rect[2], outer[2]);
            int bottom = Math.min(rect[3], outer[3]);
            rect = new int[]{left, top, Math.max(left, right), Math.max(top, bottom)};
        }
        scissors.push(rect);
        applyScissor(rect);
    }

    public void disableScissor() {
        if (scissors.isEmpty()) {
            throw new IllegalStateException("Scissor stack underflow");
        }
        scissors.pop();
        applyScissor(scissors.peek());
    }

    public boolean containsPointInScissor(int x, int y) {
        int[] rect = scissors.peek();
        return rect == null || (x >= rect[0] && x < rect[2] && y >= rect[1] && y < rect[3]);
    }

    private void applyScissor(@Nullable int[] rect) {
        flush();
        if (rect == null) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            return;
        }
        int scale = scaleFactor;
        int x = rect[0] * scale;
        int y = minecraft.displayHeight - rect[3] * scale;
        int w = (rect[2] - rect[0]) * scale;
        int h = (rect[3] - rect[1]) * scale;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, y, Math.max(0, w), Math.max(0, h));
    }

    // 文字

    public int drawString(@Nonnull Font font, @Nullable String text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public int drawString(@Nonnull Font font, @Nullable String text, int x, int y, int color, boolean shadow) {
        return drawString(font, text, (float) x, (float) y, color, shadow);
    }

    public int drawString(@Nonnull Font font, @Nullable String text, float x, float y, int color, boolean shadow) {
        if (text == null) {
            return 0;
        }
        PoseStack.glPush(pose.last().pose());
        try {
            return font.draw(text, x, y, color, shadow);
        } finally {
            PoseStack.glPop();
        }
    }

    public int drawString(@Nonnull Font font, @Nonnull FormattedCharSequence text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public int drawString(@Nonnull Font font, @Nonnull FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        return drawString(font, text, (float) x, (float) y, color, shadow);
    }

    public int drawString(@Nonnull Font font, @Nonnull FormattedCharSequence text, float x, float y, int color,
                          boolean shadow) {
        PoseStack.glPush(pose.last().pose());
        try {
            return font.draw(text, x, y, color, shadow);
        } finally {
            PoseStack.glPop();
        }
    }

    public int drawString(@Nonnull Font font, @Nonnull Component text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public int drawString(@Nonnull Font font, @Nonnull Component text, int x, int y, int color, boolean shadow) {
        PoseStack.glPush(pose.last().pose());
        try {
            return font.draw(text, (float) x, (float) y, color, shadow);
        } finally {
            PoseStack.glPop();
        }
    }

    public void drawCenteredString(@Nonnull Font font, @Nonnull String text, int centerX, int y, int color) {
        drawString(font, text, centerX - font.width(text) / 2, y, color);
    }

    public void drawCenteredString(@Nonnull Font font, @Nonnull Component text, int centerX, int y, int color) {
        drawString(font, text.getVisualOrderText(), centerX - font.width(text) / 2, y, color);
    }

    public void drawCenteredString(@Nonnull Font font, @Nonnull FormattedCharSequence text, int centerX, int y, int color) {
        drawString(font, text, centerX - font.width(text) / 2, y, color);
    }

    public void drawWordWrap(@Nonnull Font font, @Nonnull FormattedText text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            drawString(font, line, x, y, color, false);
            y += 9;
        }
    }

    // 物品

    public void renderItem(@Nonnull ItemStack stack, int x, int y) {
        renderItem(minecraft.player, stack, x, y, 0);
    }

    public void renderItem(@Nonnull ItemStack stack, int x, int y, int seed) {
        renderItem(minecraft.player, stack, x, y, seed);
    }

    public void renderItem(@Nonnull ItemStack stack, int x, int y, int seed, int guiOffset) {
        renderItem(minecraft.player, stack, x, y, seed);
    }

    public void renderFakeItem(@Nonnull ItemStack stack, int x, int y) {
        renderItem(null, stack, x, y, 0);
    }

    public void renderFakeItem(@Nonnull ItemStack stack, int x, int y, int seed) {
        renderItem(null, stack, x, y, seed);
    }

    /** 1.12.2：没有「随机种子」这一说，{@code seed} 不用。 */
    public void renderItem(@Nullable EntityLivingBase entity, @Nonnull ItemStack stack, int x, int y, int seed) {
        if (stack.isEmpty()) {
            return;
        }
        flushPending();
        RenderItem ri = minecraft.getRenderItem();
        float z = ri.zLevel;
        boolean tinted = false;
        PoseStack.glPush(pose.last().pose());
        try {
            // 原版画在 z + 100，1.20.1 是 z + 150
            ri.zLevel = z + 50.0F;
            GlStateManager.enableDepth();
            RenderHelper.enableGUIStandardItemLighting();
            float[] c = RenderSystem.getShaderColor();
            tinted = ItemTint.begin(c[0], c[1], c[2], ItemTint.effectiveAlpha(stack, c[3]));
            ri.renderItemAndEffectIntoGUI(entity, stack, x, y);
        } finally {
            if (tinted) {
                ItemTint.end();
            }
            ri.zLevel = z;
            RenderHelper.disableStandardItemLighting();
            PoseStack.glPop();
            restoreAfterItem();
        }
    }

    public void renderItemDecorations(@Nonnull Font font, @Nonnull ItemStack stack, int x, int y) {
        renderItemDecorations(font, stack, x, y, null);
    }

    public void renderItemDecorations(@Nonnull Font font, @Nonnull ItemStack stack, int x, int y, @Nullable String text) {
        if (stack.isEmpty()) {
            return;
        }
        flushPending();
        RenderItem ri = minecraft.getRenderItem();
        float z = ri.zLevel;
        PoseStack.glPush(pose.last().pose());
        try {
            ri.zLevel = z + 50.0F;
            ri.renderItemOverlayIntoGUI(font.renderer(), stack, x, y, text);
        } finally {
            ri.zLevel = z;
            PoseStack.glPop();
            restoreAfterItem();
        }
    }

    /** 原版物品画法会开光照、开深度、关混合，画完收回到 1.20.1 画完物品时的样子。 */
    private static void restoreAfterItem() {
        GlStateManager.disableLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        RenderSystem.restoreGlColor();
    }

    // 提示框

    public void renderTooltip(@Nonnull Font font, @Nonnull Component text, int mouseX, int mouseY) {
        renderTooltip(font, Collections.singletonList(text.getVisualOrderText()), mouseX, mouseY);
    }

    public void renderComponentTooltip(@Nonnull Font font, @Nonnull List<? extends FormattedText> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> seq = new ArrayList<>(lines.size());
        for (FormattedText t : lines) {
            seq.add(t instanceof Component ? ((Component) t).getVisualOrderText() : Font.sequence(Font.glyphs(t)));
        }
        renderTooltip(font, seq, mouseX, mouseY);
    }

    /** 每个元素一行；位置照 1.20.1 默认：鼠标右上，放不下翻到左边、往上挪。 */
    public void renderTooltip(@Nonnull Font font, @Nonnull List<? extends FormattedCharSequence> lines, int mouseX, int mouseY) {
        if (lines.isEmpty()) {
            return;
        }
        int w = tooltipWidth(font, lines);
        int h = tooltipHeight(lines);
        int x = mouseX + 12;
        int y = mouseY - 12;
        if (x + w > guiWidth) {
            x = Math.max(mouseX - 12 - w, 4);
        }
        if (y + h + 3 > guiHeight) {
            y = guiHeight - h - 3;
        }
        renderTooltipAt(font, lines, x, y);
    }

    public static int tooltipWidth(@Nonnull Font font, @Nonnull List<? extends FormattedCharSequence> lines) {
        int w = 0;
        for (FormattedCharSequence line : lines) {
            w = Math.max(w, font.width(line));
        }
        return w;
    }

    /** 每行 10，只有一行时 8（同 1.20.1：第一行下面那 2 像素不算进框高）。 */
    public static int tooltipHeight(@Nonnull List<?> lines) {
        return lines.size() == 1 ? 8 : lines.size() * 10;
    }

    /** 文字左上角在 (x, y)，背景向外多出 3 像素、边框 1 像素，画在 z = 400。 */
    public void renderTooltipAt(@Nonnull Font font, @Nonnull List<? extends FormattedCharSequence> lines, int x, int y) {
        if (lines.isEmpty()) {
            return;
        }
        int w = tooltipWidth(font, lines);
        int h = tooltipHeight(lines);
        pose.pushPose();
        pose.translate(0.0F, 0.0F, TOOLTIP_Z);
        try {
            renderTooltipBackground(x, y, w, h, 0);
            int lineY = y;
            for (int i = 0; i < lines.size(); i++) {
                drawString(font, lines.get(i), x, lineY, 0xFFFFFFFF, true);
                lineY += 10 + (i == 0 ? 2 : 0);
            }
        } finally {
            pose.popPose();
        }
    }

    /** 原版提示框的底和边（1.20.1 {@code TooltipRenderUtil.renderTooltipBackground}）。 */
    public void renderTooltipBackground(int x, int y, int width, int height, int z) {
        int left = x - 3;
        int top = y - 3;
        int w = width + 6;
        int h = height + 6;
        fill(left, top - 1, left + w, top, z, TOOLTIP_BACKGROUND);
        fill(left, top + h, left + w, top + h + 1, z, TOOLTIP_BACKGROUND);
        fill(left, top, left + w, top + h, z, TOOLTIP_BACKGROUND);
        fill(left - 1, top, left, top + h, z, TOOLTIP_BACKGROUND);
        fill(left + w, top, left + w + 1, top + h, z, TOOLTIP_BACKGROUND);
        fillGradient(left, top + 1, left + 1, top + h - 1, z, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM);
        fillGradient(left + w - 1, top + 1, left + w, top + h - 1, z, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM);
        fillGradient(left, top, left + w, top + 1, z, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_TOP);
        fillGradient(left, top + h - 1, left + w, top + h, z, TOOLTIP_BORDER_BOTTOM, TOOLTIP_BORDER_BOTTOM);
    }

    /**
     * 物品的原版提示框：走 Forge 的 {@code GuiUtils.drawHoveringText}，提示框的四个事件照常发给别的模组
     * （本模组带面板的物品在 {@code RenderTooltipEvent.Pre} 里接手）。
     */
    public void renderTooltip(@Nonnull Font font, @Nonnull ItemStack stack, int mouseX, int mouseY) {
        if (stack.isEmpty()) {
            return;
        }
        renderVanillaTooltip(font, itemTooltipLines(minecraft, stack), stack, mouseX, mouseY);
    }

    /** 带 § 码的字符串行，按原版提示框画；{@code stack} 可以是空物品。 */
    public void renderVanillaTooltip(@Nonnull Font font, @Nonnull List<String> lines, @Nonnull ItemStack stack,
                                     int mouseX, int mouseY) {
        flush();
        FontRenderer itemFont = stack.isEmpty() ? null : stack.getItem().getFontRenderer(stack);
        PoseStack.glPush(pose.last().pose());
        try {
            GuiUtils.preItemToolTip(stack);
            GuiUtils.drawHoveringText(stack, lines, mouseX, mouseY, guiWidth, guiHeight, -1,
                    itemFont == null ? font.renderer() : itemFont);
            GuiUtils.postItemToolTip();
        } finally {
            PoseStack.glPop();
            restoreAfterItem();
        }
    }

    /** 同原版 {@code GuiScreen#getItemToolTip}：第一行按稀有度上色，其余灰色。 */
    @Nonnull
    public static List<String> itemTooltipLines(@Nonnull Minecraft minecraft, @Nonnull ItemStack stack) {
        List<String> lines = stack.getTooltip(minecraft.player,
                minecraft.gameSettings.advancedItemTooltips ? ITooltipFlag.TooltipFlags.ADVANCED : ITooltipFlag.TooltipFlags.NORMAL);
        for (int i = 0; i < lines.size(); i++) {
            if (i == 0) {
                lines.set(i, stack.getItem().getForgeRarity(stack).getColor() + lines.get(i));
            } else {
                lines.set(i, TextFormatting.GRAY + lines.get(i));
            }
        }
        return lines;
    }
}
