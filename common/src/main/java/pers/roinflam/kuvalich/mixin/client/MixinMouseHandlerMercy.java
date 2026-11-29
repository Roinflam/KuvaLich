package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.MouseHandler;
import net.minecraft.util.SmoothDouble;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.mercy.MercyClient;

/**
 * 处决时锁住鼠标转视角。目标是原版类，写 Mojmap 名，不带 remap = false。
 *
 * <p>{@code turnPlayer} 每帧把攒下的鼠标位移转成视角变化；处决期间开头直接取消，并把攒下的位移清零，
 * 免得交还那一刻一下子甩出去。</p>
 *
 * <p>平滑镜头（电影视角）拿「距上次处理过了多久」当插值步长。这个时刻由外层 {@code handleAccumulatedMovement}
 * 在调 {@code turnPlayer} 之前就记好了，取消不影响它；平滑镜头里攒着的余量要清掉，不然交还后会接着转
 * （关着平滑镜头时原版每帧本来就在清）。</p>
 */
@Mixin(MouseHandler.class)
public abstract class MixinMouseHandlerMercy {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Shadow
    @Final
    private SmoothDouble smoothTurnX;

    @Shadow
    @Final
    private SmoothDouble smoothTurnY;

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$lockDuringMercy(double movementTime, CallbackInfo ci) {
        if (MercyClient.isActive()) {
            this.accumulatedDX = 0.0D;
            this.accumulatedDY = 0.0D;
            this.smoothTurnX.reset();
            this.smoothTurnY.reset();
            ci.cancel();
        }
    }
}
