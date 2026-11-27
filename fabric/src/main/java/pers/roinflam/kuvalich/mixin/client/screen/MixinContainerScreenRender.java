package pers.roinflam.kuvalich.mixin.client.screen;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.gui.screens.inventory.ArchivePageScreen;
import pers.roinflam.kuvalich.fabric.event.client.FabricScreens;

@Mixin(AbstractContainerScreen.class)
public abstract class MixinContainerScreenRender {

    // 同 Forge 的位置：标签画完，坐标还平移在界面左上角
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            shift = At.Shift.AFTER))
    private void kuvalich$foreground(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        FabricScreens.containerForeground((AbstractContainerScreen<?>) (Object) this, g);
    }

    // ArchivePageScreen 在 Forge 上靠软覆写 getSlotColor 返回 0 把悬停高亮画成透明，原版没有这个口子，这里直接不画
    @WrapWithCondition(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
    private boolean kuvalich$slotHighlight(GuiGraphics g, int x, int y, int offset) {
        return !((Object) this instanceof ArchivePageScreen<?>);
    }
}
