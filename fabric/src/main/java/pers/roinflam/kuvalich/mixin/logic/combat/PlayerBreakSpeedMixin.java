package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;

/**
 * 挖掘速度事件，两端都发。Forge 在 {@code getDigSpeed} 末尾发、带坐标；原版这里拿不到坐标，传 null（两个监听都不读）。
 * 取消时返回 -1，同 Forge。
 */
@Mixin(Player.class)
public abstract class PlayerBreakSpeedMixin {

    // getDestroySpeed 只有一个 freturn（偏移 186）
    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float kuvalich$breakSpeed(float speed, BlockState state) {
        PlayerEvent.BreakSpeed event = KuvaBus.post(new PlayerEvent.BreakSpeed((Player) (Object) this, state, speed, null));
        return event.isCanceled() ? -1.0F : event.getNewSpeed();
    }
}
