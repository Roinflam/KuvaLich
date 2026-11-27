package pers.roinflam.kuvalich.mixin.logic.combat;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;

/** 玩家 tick 结束的事件，两端都发（客户端只有本地玩家走到）。开始那个在别的类里。 */
@Mixin(Player.class)
public abstract class PlayerTickEndMixin {

    // Player.tick 只有一个 return（偏移 387），Forge 的 onPlayerPostTick 就在它前面
    @Inject(method = "tick", at = @At("TAIL"))
    private void kuvalich$playerTickEnd(CallbackInfo ci) {
        KuvaBus.post(new PlayerTickEvent.Post((Player) (Object) this));
    }
}
