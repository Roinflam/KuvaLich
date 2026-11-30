package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.gui.GuiIngame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 指南改了窗口倍数后，HUD 那一段要把 {@code Gui} 记下的屏幕宽高改回游戏倍数下的（protected 字段）
 */
@Mixin(GuiIngame.class)
public interface GuiAccessor {

    @Accessor("screenWidth")
    void kuvalich$setScreenWidth(int width);

    @Accessor("screenHeight")
    void kuvalich$setScreenHeight(int height);
}
