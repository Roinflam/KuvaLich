// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的出世界接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;

/**
 * 实体离开服务端世界：ServerLevel$EntityCallbacks.onTrackingEnd 末尾，同 Forge（也发在最后）。
 * 下线、重生换掉旧玩家、换维度、普通实体被移除都经这里。不用 Fabric API 的 ENTITY_UNLOAD：它在方法开头。
 * 赤毒实体的 kuvaRemovedFromWorld 排在事件前面，Forge 也是先调 onRemovedFromWorld 再发离开世界。
 * <p>
 * 外层 ServerLevel 是编译器生成的合成字段，Mojmap 不给它起名，开发和正式环境都叫中间名 field_26936
 * （Fabric API 自己在同一处的 mixin 也这么取）。
 * </p>
 */
@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks")
public abstract class MixinServerEntityCallbacksLeave {

    @SuppressWarnings("ShadowTarget")
    @Shadow
    @Final
    ServerLevel field_26936;

    @Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void kuvalich$entityLeaveLevel(Entity entity, CallbackInfo ci) {
        if (entity instanceof AbstractKuva kuva) {
            kuva.kuvaRemovedFromWorld();
        }
        KuvaBus.post(new EntityLeaveLevelEvent(entity, field_26936));
    }
}
