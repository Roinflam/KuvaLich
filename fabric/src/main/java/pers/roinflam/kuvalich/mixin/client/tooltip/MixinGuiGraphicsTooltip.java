package pers.roinflam.kuvalich.mixin.client.tooltip;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricTooltips;

import java.util.List;
import java.util.Optional;

@Mixin(GuiGraphics.class)
public abstract class MixinGuiGraphicsTooltip {

    @WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V"))
    private void kuvalich$itemTooltip(GuiGraphics self, Font font, List<Component> lines, Optional<TooltipComponent> image,
                                      int x, int y, Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        FabricTooltips.withStack(stack, () -> original.call(self, font, lines, image, x, y));
    }

    // 改组件列表和展开卡藏提示都在交给 renderTooltipInternal 之前：别的提示框模组常在 renderTooltipInternal 开头
    // 自己画完就取消，挂在里面的话走不到
    @WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderTooltipInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;)V"))
    private void kuvalich$gather(GuiGraphics self, Font font, List<ClientTooltipComponent> components, int x, int y,
                                 ClientTooltipPositioner positioner, Operation<Void> original,
                                 @Local(argsOnly = true) List<Component> lines,
                                 @Local(argsOnly = true) Optional<TooltipComponent> image) {
        List<ClientTooltipComponent> out = FabricTooltips.gather(components, lines, image);
        if (out == null || !out.isEmpty() && FabricTooltips.preCanceled()) {
            return;
        }
        original.call(self, font, out, x, y, positioner);
    }
}
