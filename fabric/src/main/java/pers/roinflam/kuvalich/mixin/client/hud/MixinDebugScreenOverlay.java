package pers.roinflam.kuvalich.mixin.client.hud;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricHud;

import java.util.List;

// F3 左栏：在 drawGameInformation 拿到原版的行之后、画之前交给监听加行（Forge 的 DebugText 改的也是这一栏）
@Mixin(DebugScreenOverlay.class)
public abstract class MixinDebugScreenOverlay {

    @ModifyExpressionValue(method = "drawGameInformation(Lnet/minecraft/client/gui/GuiGraphics;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;getGameInformation()Ljava/util/List;"))
    private List<String> kuvalich$debugLeft(List<String> left, @Local(argsOnly = true) GuiGraphics g) {
        return FabricHud.debugLeft(g, left);
    }
}
