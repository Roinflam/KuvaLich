package pers.roinflam.kuvalich.mixin.client.platform;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 浮点坐标画字要和原版整数重载一样，不在批量绘制里就当场刷
@Mixin(GuiGraphics.class)
public interface GuiGraphicsInvoker {

    @Invoker("flushIfUnmanaged")
    void kuvalich$flushIfUnmanaged();
}
