package pers.roinflam.kuvalich.client.tooltip;

import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;

// 1.12.2 没有提示框组件，照 1.20.1 的同名接口留一份，本模组自画的提示框按它量宽高、画
public interface ClientTooltipComponent {

    int getHeight();

    int getWidth(Font font);

    default void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffer) {
    }

    default void renderImage(Font font, int x, int y, GuiGraphics graphics) {
    }
}
