// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的登入登出接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.logic.FabricLogicEvents;

/**
 * 登入 / 登出。自己注入，位置和 NeoForge 对齐（Fabric API 的 JOIN / LEAVE 发的位置不一样，DISCONNECT 又漏掉局域网主机关服那条路），
 * 登入在 placeNewPlayer 最后（已加入世界），登出在 remove 第一行（存盘之前）。
 */
@Mixin(PlayerList.class)
public abstract class MixinPlayerListLife {

    @Inject(method = "placeNewPlayer", at = @At("TAIL"))
    private void kuvalich$loggedIn(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
                                   CallbackInfo ci) {
        FabricLogicEvents.loggedIn(player);
    }

    @Inject(method = "remove(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("HEAD"))
    private void kuvalich$loggedOut(ServerPlayer player, CallbackInfo ci) {
        FabricLogicEvents.loggedOut(player);
    }
}
