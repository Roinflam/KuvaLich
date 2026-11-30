package pers.roinflam.kuvalich.client.gui.screens.inventory;

import net.minecraft.client.renderer.RenderHelper;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import pers.roinflam.kuvalich.mc112.gui.Ui;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.entity.EntityPlayerSP;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractWarframeModule;
import pers.roinflam.kuvalich.client.ephemera.EphemeraPreview;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.gui.requiem.GuiShapes;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.module.ModulePlacementValidator;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;

import java.util.ArrayList;
import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 安魂之战甲军械库界面，画成玄骸档案的另一页
 *
 * <ul>
 *   <li>左栏：玩家自己（战甲模组挂在玩家身上，不在哪件护甲上），垫一层背光、脚下一道细线，眼睛跟着鼠标；
 *       开场时人像从脚往头扫出来。下面是名字、一句说明和「装配概要」（已装配几个、模组等级合计、满级几张）；</li>
 *   <li>中栏：八张模组卡，没有上限、不画叉；电路从各卡流到人像旁边的节点；</li>
 *   <li>右栏：已装模组清单和属性加成；底部「[TAB] 模组图鉴」（见 {@link ArmoryPageScreen}）。</li>
 * </ul>
 *
 * <p>人像脚下一圈底座椭圆，一颗光点沿着绕；隔几秒一道扫描光从脚扫到头。
 * 没有武器格，装入时 {@code GuiFx} 只有格框亮起、没有流向武器的那道线；电路只是这边自己画的。</p>
 */
public class RequiemWarframeTableScreen extends ArmoryPageScreen<RequiemWarframeTableMenu> {

    /** 人像上那道扫描光隔多久扫一次、一趟多久 */
    private static final int SWEEP_PERIOD = 4200;
    private static final int SWEEP_MS = 1300;

    /** 版式：人像的倍数、脚底 y、胸口 y、电路终点（人像右边的节点） */
    private int figScale;
    private int feetY;
    private int chestY;
    private int nodeX;
    /** 幻纹格的卡心：卡的左边贴左栏左边线（和栏标题对齐），和人像头部同高 */
    private int ephX;
    private int ephY;
    /** 人像渲染出过错就不再画了，免得每帧刷一遍异常 */
    private boolean figureFailed;

    /** 幻纹卡下面的「调整外观」按钮，11×11，左边和卡对齐 */
    private static final int TUNE_GAP = 3;
    private static final int TUNE_H = 11;
    /** 面板压在物品图标（约 150～250）和手上那件之上 */
    private static final float PANEL_Z = 450.0F;
    private static final int HIDDEN = -10000;
    private final EphemeraTunePanel tune = new EphemeraTunePanel(this);
    private int tuneY;
    /** 面板开着时底下按鼠标在屏幕外画（不出悬停），人像的眼睛还跟着真鼠标 */
    private int figMx;
    private int figMy;
    /** 面板吃掉的那次按下，对应的拖动和松开也别落到底下的格子上 */
    private boolean swallowRelease;

    public RequiemWarframeTableScreen(RequiemWarframeTableMenu menu, InventoryPlayer playerInventory, Component title) {
        super(menu, playerInventory, title, -1, false);
    }

    /** 人像跟着窗口高度放大：427×240 时约 30 倍（身高 54），再大也不超过 64 倍 */
    @Override
    protected void layoutLeft() {
        figScale = Mth.clamp(Math.round(height * 0.13F), 28, 64);
        feetY = hairY + 12 + figScale * 2;
        chestY = feetY - Math.round(figScale * 1.3F);
        nodeX = lx1 - 4;
        ephX = lx0 + CELL;
        // 和头部同高：放在胸口高度会被人像手里拿的东西压住（缩放 4 时卡右边离手只剩一两格）。
        // 1.64 = 头部中心离脚底的格数（模型 28 像素 × 0.9375 / 16）
        ephY = feetY - Math.round(figScale * 1.64F);
        // 图标在卡里的位置和模组卡一样
        place(menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT), ephX - 8, ephY - 10);
        tuneY = ephY + CELL_HH + TUNE_GAP;
        tune.layout(this.font, width, height, sepL);
    }

    private boolean tuneable() {
        ItemStack st = menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT).getStack();
        return st.getItem() instanceof EphemeraItem && EphemeraItem.getType(st) != null;
    }

    private void openTune() {
        if (tuneable()) {
            tune.open(menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT).getStack(), menu.windowId);
        }
    }

    @Override
    protected int[] extraTracked() {
        return new int[]{RequiemWarframeTableMenu.EPHEMERA_SLOT};
    }

    @Override
    protected Component otherReject(Slot slot, ItemStack carried) {
        return slot.slotNumber == RequiemWarframeTableMenu.EPHEMERA_SLOT
                ? Component.translatable("kuvalich.warframe_table.only_ephemera") : Component.empty();
    }

    /** 空的幻纹格悬停时说明这一格是做什么的；有东西时原版照常出物品说明 */
    @Override
    protected void renderPage(GuiGraphics g, int mx, int my, float partialTick) {
        if (tune.isOpen() && !tuneable()) {
            tune.close();
        }
        boolean panel = tune.isOpen();
        figMx = mx;
        figMy = my;
        super.renderPage(g, panel ? HIDDEN : mx, panel ? HIDDEN : my, partialTick);
        Slot hs = hoveredSlot();
        if (hs != null && hs.slotNumber == RequiemWarframeTableMenu.EPHEMERA_SLOT && !hs.getHasStack()
                && carried().isEmpty()) {
            g.renderComponentTooltip(this.font, Compat.listOf(
                    Component.translatable("kuvalich.warframe_table.ephemera_slot"),
                    Component.translatable("kuvalich.warframe_table.ephemera_slot.desc").withStyle(TextFormatting.GRAY)),
                    mx, my);
        }
        tune.flush(Ui.millis(), false);
        if (panel) {
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, PANEL_Z);
            // 人像、物品图标写过深度，清掉以后面板整块压在上面
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
            tune.render(g, mx, my, partialTick);
            g.flush();
            g.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (tune.isOpen()) {
            swallowRelease = true;
            return tune.mouseClicked(toCanvas(mx), toCanvas(my), button);
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (tune.isOpen()) {
            return tune.mouseDragged(toCanvas(mx));
        }
        return swallowRelease || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (tune.isOpen()) {
            swallowRelease = false;
            return tune.mouseReleased(toCanvas(mx));
        }
        if (swallowRelease) {
            swallowRelease = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return tune.isOpen() || super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (tune.isOpen()) {
            return tune.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (tune.isOpen()) {
            return tune.charTyped(c, modifiers);
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        tune.tick();
    }

    /** 还没发出去的那次赶在关菜单的包之前发，晚了服务端那边菜单已经关了 */
    @Override
    public void onClose() {
        // 滑条拖到一半按 Esc 的那一下也算数
        tune.close();
        tune.flush(Ui.millis(), true);
        super.onClose();
    }

    /**
     * 每张模组卡到人像旁节点的折线：和武器军械库一样先落到卡下面的横道（上面一排从两列之间的空隙往下走），
     * 横道往左走到中栏左边，沿分隔线内侧上到胸口高度，再往左接到节点
     */
    @Override
    protected int[] circuitPath(int i) {
        int x = modX[i];
        int y = modY[i];
        int vx = sepL + 6;
        if (i >= 4) {
            return new int[]{x, y + CELL_HH + 1, x, laneY, vx, laneY, vx, chestY, nodeX, chestY};
        }
        int gap = x - 15;
        return new int[]{x - CELL - 1, y, gap, y, gap, laneY, vx, laneY, vx, chestY, nodeX, chestY};
    }

    /** 光点到了节点：菱形亮一下 */
    @Override
    protected void drawCircuitEnd(GuiGraphics g, float x, float y, float flash, float eT) {
        float k = flash * eT;
        additive(g, () -> {
            GuiShapes.diamondFill(g, nodeX, chestY, 3.0F, 3.5F, GuiShapes.argb(FxPalette.KUVA_PALE, 0.7F * k));
            GuiShapes.ring(g, nodeX, chestY, 4.0F + 4.0F * (1.0F - flash), GuiShapes.pixels(g, lw()),
                    GuiShapes.argb(FxPalette.KUVA, 0.5F * k), 1.0F);
        });
    }

    // ==================== 规则（和菜单一致） ====================

    @Override
    protected boolean hasHost() {
        return true;
    }

    @Override
    protected int moduleLimit() {
        return ModulePlacementValidator.SLOT_COUNT;
    }

    @Override
    protected boolean acceptsModule(ItemStack stack) {
        return stack.getItem() instanceof AbstractWarframeModule;
    }

    @Override
    protected Component onlyModules() {
        return Component.translatable("kuvalich.warframe_table.only_modules");
    }

    @Override
    protected Component emptyDetail() {
        return Component.translatable("kuvalich.warframe_table.detail_empty");
    }

    // ==================== 左栏 ====================

    @Override
    protected void drawLeft(GuiGraphics g, int mx, int my, long now, long t, float eF, float eT) {
        drawTitle(g, this.title.getString(), lx0, lx1 - lx0, eF);
        hl(g, lx0, lx1, hairY, FxPalette.KUVA_PALE, 0.35F * eF);

        EntityPlayerSP p = Minecraft.getMinecraft().player;
        int top = figureTop(p);
        drawBacklight(g, lcx - 26, top - 8, 52, feetY - top + 16, 0.8F * eT);
        float lineW = GuiShapes.pixels(g, lw());
        GuiShapes.begin(g);
        int c = GuiShapes.argb(FxPalette.KUVA_PALE, 0.35F * eT);
        GuiShapes.hlineFade(g, lcx - 30, lcx, feetY + 1, lw(), c & 0x00FFFFFF, c);
        GuiShapes.hlineFade(g, lcx, lcx + 30, feetY + 1, lw(), c, c & 0x00FFFFFF);
        // 底座椭圆、人像到节点的虚线、节点；格里放着幻纹时底座换成它的预览，调外观时按面板上的值画。
        // 开场人像还没扫出来时先不画，免得幻纹比人先到
        float eS = phase(t, T_TEXT_IN, T_TEXT_DONE);
        EphemeraLook fx = tune.isOpen() ? tune.look()
                : tuneable() && eS >= 1.0F ? EphemeraLook.of(menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT).getStack()) : null;
        boolean preview = fx != null;
        if (!preview) {
            ellipse(g, lcx, feetY + 1, 24.0F, 5.0F, lineW, GuiShapes.argb(FxPalette.KUVA_PALE, 0.22F * eT));
            ellipse(g, lcx, feetY + 1, 18.0F, 3.5F, lineW, GuiShapes.argb(FxPalette.KUVA, 0.18F * eT));
        }
        int dash = GuiShapes.argb(FxPalette.KUVA_PALE, 0.18F * eT);
        float beamX0 = lcx + figScale * 0.4F;
        for (float x = beamX0; x < nodeX - 4; x += 4.0F) {
            GuiShapes.hairline(g, x, chestY, Math.min(x + 2.0F, nodeX - 4), chestY, lineW, dash);
        }
        GuiShapes.diamondOutline(g, nodeX, chestY, 3.0F, 3.5F, lineW, GuiShapes.argb(FxPalette.KUVA_PALE, 0.5F * eT));
        // 幻纹格连到人像头部左边的虚线
        float beamX1 = lcx - figScale * 0.3F;
        for (float x = ephX + CELL + 3; x < beamX1; x += 4.0F) {
            GuiShapes.hairline(g, x, ephY, Math.min(x + 2.0F, beamX1), ephY, lineW, dash);
        }
        GuiShapes.end();
        if (!preview) {
            drawEphemeraCard(g, mx, my, t);
        }
        float bodyH = p != null ? p.height : 1.8F;
        float bodyW = p != null ? p.width : 0.6F;
        if (preview) {
            // 光翼、涡幕会铺出左栏，按左栏裁掉；上沿裁到标题线下面，翎尖不压标题字
            clip(g, lx0, hairY + 1, lx1, height);
            EphemeraPreview.drawBack(g, fx, lcx, feetY, figScale, bodyW, bodyH, now);
            unclip(g);
        } else {
            // 底座上一颗光点绕着走（拖一小截尾巴）
            float orbit = (now % 3200L) / 3200.0F * Mth.TWO_PI;
            GuiShapes.additive(g, true);
            GuiShapes.begin(g);
            for (int k = 0; k < 5; k++) {
                float a = orbit - k * 0.12F;
                float ox = lcx + 24.0F * Mth.cos(a);
                float oy = feetY + 1 + 5.0F * Mth.sin(a);
                float s = k == 0 ? 1.0F : 0.5F;
                fill(g, ox - s, oy - s, ox + s, oy + s, k == 0 ? FxPalette.KUVA_PALE : FxPalette.KUVA,
                        (k == 0 ? 0.9F : 0.5F - k * 0.09F) * eT);
            }
            GuiShapes.end();
            GuiShapes.additive(g, false);
        }

        int fmx = preview ? figMx : mx;
        int fmy = preview ? figMy : my;
        if (p != null && eS > 0.0F && !figureFailed) {
            // 开场：从脚往头扫出来（扫描线在 drawLeftOverlay 里，要压在人像上面）
            if (eS < 1.0F) {
                clip(g, lx0 - 8, scanY(top, eS), lx1 + 8, feetY + 3);
                drawFigure(g, p, fmx, fmy);
                unclip(g);
            } else {
                drawFigure(g, p, fmx, fmy);
            }
        }
        if (preview) {
            // 前半圈和光点压在人像上面：人像画在 z 50 上下几十格
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 150.0F);
            clip(g, lx0, hairY + 1, lx1, height);
            EphemeraPreview.drawFront(g, lcx, feetY, figScale);
            unclip(g);
            // 预览调大以后会铺到幻纹格和调节按钮上，格子抬到预览前面画，不然被盖住
            g.pose().translate(0.0F, 0.0F, 50.0F);
            drawEphemeraCard(g, mx, my, t);
            g.pose().popPose();
        }

        int ty = feetY + 6;
        if (p != null) {
            // 预览环调大、调低以后会盖到名字上，名字抬到环的前面
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, preview ? 200.0F : 0.0F);
            textC(g, fit(p.getName(), lx1 - lx0), lcx, ty, FxPalette.BONE, 0.9F * eT);
            g.pose().popPose();
        }
        ty += 14;
        for (String line : wrapEven(Component.translatable("kuvalich.warframe_table.on_body").getString(), lx1 - lx0)) {
            text(g, line, lx0, ty, FxPalette.ASH, 0.5F * eT);
            ty += 10;
        }
        List<Info> info = new ArrayList<>();
        loadoutInfo(info);
        drawInfo(g, tr("kuvalich.armory.info.loadout"), info, ty + 6, eT, now);
    }

    /** 开场扫描线；之后隔几秒一道扫描光从脚扫到头 */
    @Override
    protected void drawLeftOverlay(GuiGraphics g, int mx, int my, long now, long t) {
        float eS = phase(t, T_TEXT_IN, T_TEXT_DONE);
        if (eS >= 1.0F && t > 1500) {
            long ph = now % SWEEP_PERIOD;
            if (ph < SWEEP_MS) {
                float u = ph / (float) SWEEP_MS;
                int y = scanY(figureTop(Minecraft.getMinecraft().player), u);
                float k = Mth.sin(u * Mth.PI);
                additive(g, () -> {
                    GuiShapes.hline(g, lcx - 22, lcx + 22, y, lw() * 3, GuiShapes.argb(FxPalette.KUVA, 0.14F * k));
                    GuiShapes.hline(g, lcx - 18, lcx + 18, y, lw(), GuiShapes.argb(FxPalette.KUVA_PALE, 0.3F * k));
                });
            }
            return;
        }
        if (eS <= 0.0F) {
            return;
        }
        int cy = scanY(figureTop(Minecraft.getMinecraft().player), eS);
        float a = 1.0F - eS * 0.5F;
        hl(g, lcx - 22, lcx + 22, cy, FxPalette.KUVA_PALE, 0.9F * a);
        additive(g, () -> GuiShapes.hline(g, lcx - 26, lcx + 26, cy, lw() * 3, GuiShapes.argb(FxPalette.KUVA, 0.5F * a)));
    }

    private void drawEphemeraCard(GuiGraphics g, int mx, int my, long t) {
        ItemStack st = menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT).getStack();
        int col = st.getItem() instanceof EphemeraItem ? EphemeraItem.getColor1(st) : FxPalette.KUVA_PALE;
        boolean hv = Math.abs(mx - ephX) <= CELL && Math.abs(my - ephY) <= CELL_HH;
        // 排在八张模组卡后面出场
        float e = phase(t, 600 + 50 * MODULES, 900 + 50 * MODULES);
        drawSingleCard(g, ephX, ephY, RequiemWarframeTableMenu.EPHEMERA_SLOT, st, col, hv, e);
        if (e > 0.0F && tuneable()) {
            drawTuneButton(g, mx, my, col, e);
        }
    }

    /**
     * 卡下面贴左边线的方形小按钮，画三道调节滑杆的图标，滑块用这件幻纹的主色。
     * 不做成和卡一样宽：这个高度正好是人像拿东西的那只手，宽了会被手里的物品压住
     */
    private void drawTuneButton(GuiGraphics g, int mx, int my, int col, float e) {
        int x0 = ephX - CELL;
        int x1 = x0 + TUNE_H;
        int y0 = tuneY;
        int y1 = tuneY + TUNE_H;
        boolean active = tune.isOpen();
        boolean hv = mx >= x0 && mx < x1 && my >= y0 && my < y1 && carried().isEmpty();
        GuiShapes.begin(g);
        fill(g, x0, y0, x1, y1, INK, 0.78F * e);
        if (hv || active) {
            fill(g, x0, y0, x1, y1, FxPalette.KUVA_PALE, 0.08F * e);
        }
        frame(g, x0, y0, x1, y1, col, (active ? 0.7F : hv ? 0.55F : 0.3F) * e);
        int line = hv || active ? FxPalette.BONE : FxPalette.ASH;
        // 三道线在 y0+3、+5、+7，滑块各高 3：图标占 (2,2)～(9,9)，在 11×11 的按钮里正好居中
        int[] knob = {3, 6, 4};
        for (int k = 0; k < 3; k++) {
            int ly = y0 + 3 + 2 * k;
            fill(g, x0 + 2, ly, x0 + 9, ly + 1, line, 0.8F * e);
            fill(g, x0 + knob[k], ly - 1, x0 + knob[k] + 2, ly + 2, col, e);
        }
        GuiShapes.end();
        hot(x0, y0, x1, y1, () -> Compat.listOf(Component.translatable("kuvalich.ephemera.tune.button"),
                Component.translatable("kuvalich.ephemera.tune.button.desc").withStyle(TextFormatting.GRAY)),
                this::openTune);
    }

    private int figureTop(EntityPlayerSP p) {
        float h = p != null ? p.height : 1.8F;
        return feetY - Math.round(h * figScale) - 4;
    }

    private int scanY(int top, float e) {
        return Math.round(feetY + 2 - (feetY + 2 - top) * e);
    }

    /**
     * 人像：原版物品栏那个画法，眼睛跟着鼠标。渲染半途抛异常会留下没弹掉的矩阵和实体光照，这里接住还原，
     * 之后不再画
     */
    private void drawFigure(GuiGraphics g, EntityPlayerSP p, int mx, int my) {
        float eye = p.getEyeHeight() * figScale;
        // 1.12.2 的人像只认 GL 矩阵：先把攒着的色块画掉，姿态乘进 GL；半途抛出时留下的是 GL 栈，按进来时的栈深弹回去
        g.flush();
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        PoseStack.glPush(g.pose().last().pose());
        try {
            GuiInventory.drawEntityOnScreen(lcx, feetY, figScale, lcx - mx, feetY - eye - my, p);
            PoseStack.glPop();
        } catch (Throwable e) {
            while (GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH) > depth) {
                GL11.glPopMatrix();
            }
            Minecraft.getMinecraft().getRenderManager().setRenderShadow(true);
            restoreAfterEntity();
            figureFailed = true;
        }
    }

    // drawEntityOnScreen 正常走完时自己做的收尾，照抄；它本身就直接调 GlStateManager
    private static void restoreAfterEntity() {
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}
