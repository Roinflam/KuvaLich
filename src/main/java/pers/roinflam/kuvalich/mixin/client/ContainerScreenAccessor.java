package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.Nullable;

/**
 * 容器界面的左上角和鼠标下的格子。Forge 上有 {@code getGuiLeft} 这类公开方法，原版只有 protected 字段
 */
@Mixin(GuiContainer.class)
public interface ContainerScreenAccessor {

    @Accessor("guiLeft")
    int kuvalich$leftPos();

    @Accessor("guiTop")
    int kuvalich$topPos();

    @Nullable
    @Accessor("hoveredSlot")
    Slot kuvalich$hoveredSlot();
}
