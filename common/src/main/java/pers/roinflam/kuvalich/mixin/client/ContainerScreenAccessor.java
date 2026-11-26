package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.Nullable;

/**
 * 容器界面的左上角和鼠标下的格子。Forge 上有 {@code getGuiLeft} 这类公开方法，原版只有 protected 字段
 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {

    @Accessor("leftPos")
    int kuvalich$leftPos();

    @Accessor("topPos")
    int kuvalich$topPos();

    @Nullable
    @Accessor("hoveredSlot")
    Slot kuvalich$hoveredSlot();
}
