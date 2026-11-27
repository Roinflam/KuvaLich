// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的进世界接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityJoinLevelEvent;

/**
 * 玩家以外的实体进世界：addEntity(T, boolean) 第一行，同 Forge（取消返回 false，在登记 UUID 之前）。
 * 新生成（第二参 false）、读区块和世界生成（true）都经这一处，第二参就是 loadedFromDisk。
 * 服务端玩家跳过：addPlayer 开头已经发过，Forge 那边改调的是不发事件的版本。这个管理器只在服务端用。
 * <p>
 * 加成功之后转调赤毒实体的 kuvaAddedToWorld，对应 Forge 在同一处之后调的 Entity#onAddedToWorld
 * （新生成、读区块、世界生成三条路都是）。在场名单、幼体补种子靠它。
 * </p>
 */
@Mixin(PersistentEntitySectionManager.class)
public abstract class MixinEntitySectionManagerJoin<T extends EntityAccess> {

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void kuvalich$entityJoinLevel(T access, boolean loadedFromDisk, CallbackInfoReturnable<Boolean> cir) {
        if (access instanceof Entity entity && !(entity instanceof ServerPlayer)
                && KuvaBus.post(new EntityJoinLevelEvent(entity, entity.level(), loadedFromDisk)).isCanceled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "addEntity", at = @At("RETURN"))
    private void kuvalich$addedToWorld(T access, boolean loadedFromDisk, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && access instanceof AbstractKuva kuva) {
            kuva.kuvaAddedToWorld();
        }
    }
}
