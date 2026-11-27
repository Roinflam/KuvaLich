package pers.roinflam.kuvalich.mixin.client.tooltip;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricTooltips;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Optional;

// 悬停格子的提示：原版调的是不带物品的 renderTooltip，Forge 换成了带物品的重载，这里把格子里那个物品对象记上
// （展开卡按对象身份认物品）
@Mixin(AbstractContainerScreen.class)
public abstract class MixinContainerScreenTooltip {

    @Shadow
    @Nullable
    protected Slot hoveredSlot;

    @WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V"))
    private void kuvalich$slotTooltip(GuiGraphics g, Font font, List<Component> lines, Optional<TooltipComponent> image,
                                      int x, int y, Operation<Void> original) {
        Slot slot = hoveredSlot;
        if (slot == null) {
            original.call(g, font, lines, image, x, y);
            return;
        }
        FabricTooltips.withStack(slot.getItem(), () -> original.call(g, font, lines, image, x, y));
    }
}
