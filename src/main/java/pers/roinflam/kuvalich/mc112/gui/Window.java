package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

/**
 * 顶替 {@code Minecraft.getWindow()} 里读尺寸和界面倍数的那几个方法，写成 {@code Window.get().getGuiScale()}。
 * 1.12.2：没有窗口对象，每次现算；也没有改界面倍数的入口，改倍数要自己重设投影。
 */
public final class Window {

    private static final Window INSTANCE = new Window();

    private Window() {
    }

    public static Window get() {
        return INSTANCE;
    }

    /** 帧缓冲宽（像素）。 */
    public int getWidth() {
        return Minecraft.getMinecraft().displayWidth;
    }

    public int getHeight() {
        return Minecraft.getMinecraft().displayHeight;
    }

    /** 1.12.2 窗口大小和帧缓冲一样。 */
    public int getScreenWidth() {
        return getWidth();
    }

    public int getScreenHeight() {
        return getHeight();
    }

    public double getGuiScale() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }

    public int getGuiScaledWidth() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaledWidth();
    }

    public int getGuiScaledHeight() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaledHeight();
    }

    /**
     * 按设置算界面倍数，照 1.12.2 的 {@code ScaledResolution}：设置 0 是自动，往上加到放不下 320×240 为止。
     * 1.12.2：Unicode 字体时奇数倍往下取偶（1 倍除外），1.20.1 是往上。
     */
    public int calculateScale(int setting, boolean forceUnicode) {
        int w = getWidth();
        int h = getHeight();
        int limit = setting == 0 ? 1000 : setting;
        int scale = 1;
        while (scale < limit && w / (scale + 1) >= 320 && h / (scale + 1) >= 240) {
            ++scale;
        }
        if (forceUnicode && scale % 2 != 0 && scale != 1) {
            --scale;
        }
        return scale;
    }
}
