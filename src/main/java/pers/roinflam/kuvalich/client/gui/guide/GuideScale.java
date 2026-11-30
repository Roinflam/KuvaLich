package pers.roinflam.kuvalich.client.gui.guide;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.gui.Window;
import pers.roinflam.kuvalich.mc112.render.VertexSorting;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.Screen;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.config.GuideDisplayConfig;
import pers.roinflam.kuvalich.platform.Services;

/**
 * 冒险指南自己的界面倍数（2026-10-13 起；挑法见 {@link GuideScaleMath}）
 *
 * <p>1.12.2：没有窗口倍数可改，界面倍数每次都由 {@code new ScaledResolution(mc)} 按 {@code gameSettings.guiScale} 现算。
 * 指南只在自己 {@code render()} 那一段把这个选项临时换成指南的倍数、按它重设正交投影，画完换回来：
 * 字、物品图标、提示框、裁剪、实体预览读到的倍数都一致，倍数总是整数，字不会糊。
 * 背后的 HUD 在界面之前画、toast 在界面之后画，都还是游戏倍数，不用另外处理；选项只在这一段里是改过的，不会写进 options.txt。
 * 鼠标事件按界面的 width / height 换算（{@code init()} 里改成了指南倍数下的尺寸），{@code render()} 收到的鼠标坐标是游戏倍数的，
 * 要用 {@link #mouseX} / {@link #mouseY} 重算。</p>
 *
 * <p>强制 Unicode 字体时 {@code ScaledResolution} 只用偶数倍（奇数往下取），中文语言也算强制 Unicode。</p>
 *
 * @author RoinFlam
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class GuideScale {

    /** 指南的倍数和游戏的不同 */
    private static boolean active;
    /** 指南用的倍数（active 时有效） */
    private static int applied;
    /** 正在画指南、选项被临时换成了指南的倍数 */
    private static boolean overriding;
    /** 换之前的选项值（overriding 时有效） */
    private static int savedOption;
    /** 投影是指南的，{@link #finish} 要换回来（render 里关书时选项已经在 removed 里还原了，投影还没有） */
    private static boolean projected;
    /** 投影矩阵的草稿（{@code RenderSystem.setProjectionMatrix} 会复制一份，可以复用） */
    private static final Matrix4f PROJECTION = new Matrix4f();

    private GuideScale() {
    }

    // ==================== 挑倍数 ====================

    /** 玩家设的界面大小选项（画指南时取换之前的） */
    private static int option(Minecraft mc) {
        return overriding ? savedOption : mc.gameSettings.guiScale;
    }

    /** 游戏实际用的倍数（和 {@code ScaledResolution} 同一个算法） */
    static int gameScale(Minecraft mc) {
        return Window.get().calculateScale(option(mc), mc.isUnicode());
    }

    /** 指南想用的倍数：读配置 → 自动挑 / 跟游戏 / 指定值夹到 [最小, 游戏倍数] */
    static int want(Minecraft mc) {
        return GuideScaleMath.resolve(GuideDisplayConfig.guiScale(), mc.displayWidth, mc.displayHeight,
                option(mc), gameScale(mc), mc.isUnicode());
    }

    /** 指南现在用的倍数 */
    static int current(Minecraft mc) {
        return active ? applied : gameScale(mc);
    }

    /** 可选的档不止一个（游戏倍数比最小档大）：「Aa」按钮画成可用 */
    static boolean adjustable(Minecraft mc) {
        int game = gameScale(mc);
        return GuideScaleMath.step(GuideScaleMath.min(game), 1, game, mc.isUnicode()) != GuideScaleMath.min(game);
    }

    /** 选项临时换成 scale 时 {@code ScaledResolution} 算出来的结果 */
    private static ScaledResolution resolutionAt(Minecraft mc, int scale) {
        int before = mc.gameSettings.guiScale;
        mc.gameSettings.guiScale = scale;
        try {
            return new ScaledResolution(mc);
        } finally {
            mc.gameSettings.guiScale = before;
        }
    }

    // ==================== 生效 / 还原 ====================

    /**
     * 指南 {@code init()} 第一行调：定倍数 → 校验算得出来 → 界面的 width / height 改成指南倍数下的尺寸
     */
    static void apply(Screen screen, Minecraft mc) {
        int game = gameScale(mc);
        int target = want(mc);
        ScaledResolution res = resolutionAt(mc, target);
        if (res.getScaleFactor() != target) {
            // ScaledResolution 被别的模组改过：放弃，指南照游戏倍数画
            GuideLog.warnOnce("scale:override", "界面倍数设不成 " + target + "（读回 " + res.getScaleFactor()
                    + "，可能有别的模组改写了 ScaledResolution），指南照游戏倍数画");
            res = resolutionAt(mc, option(mc));
            active = false;
        } else {
            active = target != game;
            applied = target;
        }
        screen.width = res.getScaledWidth();
        screen.height = res.getScaledHeight();
    }

    /** 指南 {@code removed()} 调；在 render 里关书时先把选项换回来，下一个界面 init 时读到的是游戏倍数 */
    static void restore(Minecraft mc) {
        if (overriding) {
            mc.gameSettings.guiScale = savedOption;
            overriding = false;
        }
        active = false;
    }

    /**
     * 调一档（「Aa」按钮、Ctrl + 滚轮、Ctrl − =）：写配置，调用方随后重建界面
     *
     * @param dir +1 字大一档（倍数 +1），−1 字小一档
     * @return 倍数变了（到头了返回 false）
     */
    static boolean step(Minecraft mc, int dir) {
        int now = current(mc);
        int next = GuideScaleMath.step(now, dir, gameScale(mc), mc.isUnicode());
        if (next == now) {
            return false;
        }
        GuideDisplayConfig.set(next);
        return true;
    }

    /**
     * 回到自动（Ctrl + 0）
     *
     * @return 倍数变了（配置照样改回自动，但倍数没变时不用重建）
     */
    static boolean reset(Minecraft mc) {
        int before = current(mc);
        GuideDisplayConfig.set(GuideScaleMath.AUTO);
        return want(mc) != before;
    }

    /** 「Aa」按钮悬停提示的第一行：界面大小：自动（×3）/ ×2（已指定）/ 跟游戏一样（×4） */
    static Component label(Minecraft mc) {
        int s = current(mc);
        int setting = GuideDisplayConfig.guiScale();
        String key = setting == GuideScaleMath.FOLLOW_GAME ? "kuvalich.guide.scale.game"
                : setting <= GuideScaleMath.AUTO ? "kuvalich.guide.scale.auto" : "kuvalich.guide.scale.fixed";
        return Component.translatable("kuvalich.guide.scale.title", Component.translatable(key, s));
    }

    // ==================== 画面 ====================

    /**
     * 指南 {@code render()} 开头调：选项换成指南的倍数、重设投影，GuiGraphics 重读倍数；和 {@link #finish} 成对
     */
    static void ensure(GuiGraphics g) {
        if (!active || overriding) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        g.flush();
        savedOption = mc.gameSettings.guiScale;
        overriding = true;
        mc.gameSettings.guiScale = applied;
        projection(mc, applied);
        projected = true;
        g.begin();
    }

    /** 指南 {@code render()} 末尾调（finally）：画掉攒着的，选项和投影换回游戏的 */
    static void finish(GuiGraphics g) {
        if (!projected) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        g.flush();
        if (overriding) {
            mc.gameSettings.guiScale = savedOption;
            overriding = false;
        }
        projected = false;
        projection(mc, new ScaledResolution(mc).getScaleFactor());
        g.begin();
    }

    /** 按倍数重设界面投影（同 {@code EntityRenderer.setupOverlayRendering} 那一段，不清深度） */
    private static void projection(Minecraft mc, int scale) {
        PROJECTION.setOrtho(0f, (float) mc.displayWidth / scale, (float) mc.displayHeight / scale, 0f,
                1000f, Services.client().guiFarPlane());
        RenderSystem.setProjectionMatrix(PROJECTION, VertexSorting.ORTHOGRAPHIC_Z);
    }

    /** 当前鼠标在指南坐标下的 x（同 {@code EntityRenderer} 给 drawScreen 的算法，只是换成界面的宽） */
    static int mouseX(Screen screen) {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.displayWidth <= 0 ? 0 : Mouse.getX() * screen.width / mc.displayWidth;
    }

    static int mouseY(Screen screen) {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.displayHeight <= 0 ? 0 : screen.height - Mouse.getY() * screen.height / mc.displayHeight - 1;
    }

    /** 兜底：倍数是指南的、当前界面却已经不是指南（有模组直接改 {@code currentScreen} 绕开了 displayGuiScreen）就还原 */
    @SubscribeEvent(order = 13)
    public static void onGuideScaleClientTick(ClientTickEvent.Post event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuideScreen)) {
            restore(mc);
        }
    }
}
