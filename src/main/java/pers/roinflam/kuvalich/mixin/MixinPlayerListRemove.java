package pers.roinflam.kuvalich.mixin;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.world.inventory.RequiemMenuLogoutGuard;

/**
 * 下线时赶在部分混合端服务端收光标之前处理安魂界面，见 {@link RequiemMenuLogoutGuard}。MCP 名，由 Mixin 重映射。
 * 1.12.2 纯 Forge 下 playerLoggedOut 第一句就发下线事件、比存档早，事件那边已经够了；这处只给混合端兜底，挂不上不要紧
 */
@Mixin(PlayerList.class)
public abstract class MixinPlayerListRemove {

    @Inject(method = "playerLoggedOut(Lnet/minecraft/entity/player/EntityPlayerMP;)V", at = @At("HEAD"))
    private void kuvalich$beforeRemove(EntityPlayerMP player, CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinPlayerListRemove.beforeRemove");
        }
        // 这里抛出去整个移除就断了，人会一直挂在在线名单里
        try {
            RequiemMenuLogoutGuard.beforeRemove(player);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError vm) {
                throw vm;
            }
            LogUtil.error("下线前关闭 " + player.getGameProfile().getName() + " 的安魂界面出错", t);
        }
    }
}
