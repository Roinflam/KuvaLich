// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的进世界接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityJoinLevelEvent;

/**
 * 玩家进世界：addPlayer 第一行，同 Forge（取消即 return）。登入、重生、换维度都经这里。
 * 后面走到的 PersistentEntitySectionManager.addEntity 跳过服务端玩家，不会发两次。只在服务端发。
 */
@Mixin(ServerLevel.class)
public abstract class MixinServerLevelJoin {

    @Inject(method = "addPlayer", at = @At("HEAD"), cancellable = true)
    private void kuvalich$playerJoinLevel(ServerPlayer player, CallbackInfo ci) {
        if (KuvaBus.post(new EntityJoinLevelEvent(player, (ServerLevel) (Object) this, false)).isCanceled()) {
            ci.cancel();
        }
    }
}
