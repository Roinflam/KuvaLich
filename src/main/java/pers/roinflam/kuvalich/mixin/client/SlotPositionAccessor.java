package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 改写槽位的界面坐标：安魂系列的方块界面铺满整屏、按窗口大小排槽位，每次 init 都要重新摆
 *
 * <p>1.12.2 的 {@code Slot.xPos / yPos} 本来就是公开、非 final 的字段，可以直接赋值；留着这个访问器只是让调用点不用改。
 * 只在客户端用（服务端不看槽位坐标）。</p>
 */
@Mixin(Slot.class)
public interface SlotPositionAccessor {

    @Mutable
    @Accessor("xPos")
    void kuvalich$setX(int x);

    @Mutable
    @Accessor("yPos")
    void kuvalich$setY(int y);
}
