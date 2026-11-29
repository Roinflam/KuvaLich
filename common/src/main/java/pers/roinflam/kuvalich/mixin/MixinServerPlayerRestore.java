package pers.roinflam.kuvalich.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.data.CommonPlayerData;

/**
 * 死亡重生、从末地回来时把模组数据搬到新玩家对象上。放在 {@code restoreFrom} 末尾，和 1.20.1 Fabric 版挂的
 * {@code ServerPlayerEvents.COPY_FROM} 同一个位置；原版只复制自己的字段，不搬的话新对象上是白板，下一次存档就写进盘。
 */
@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayerRestore {

    // keepEverything：没死（从末地回来）
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void kuvalich$copyModData(ServerPlayer oldPlayer, boolean keepEverything, CallbackInfo ci) {
        CommonPlayerData.restore(oldPlayer, (ServerPlayer) (Object) this, keepEverything);
    }
}
