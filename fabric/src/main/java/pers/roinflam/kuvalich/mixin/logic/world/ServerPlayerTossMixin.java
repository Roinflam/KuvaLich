package pers.roinflam.kuvalich.mixin.logic.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTossMixin {

    // 按 Q 扔手上那格：Forge 在 removeFromSelected 之后发扔物事件，这里包住它随后那次三参 drop
    @WrapOperation(method = "drop(Z)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity kuvalich$tossSelected(ServerPlayer self, ItemStack stack, boolean dropAround, boolean includeThrower,
                                             Operation<ItemEntity> original) {
        return InteractEvents.toss(self, () -> original.call(self, stack, dropAround, includeThrower));
    }

    // 三参 drop 里唯一一次 addFreshEntity。有标记时先发事件，取消就不加；统计照记，和 Forge 一样
    @WrapOperation(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean kuvalich$addTossed(Level level, Entity entity, Operation<Boolean> original) {
        if (entity instanceof ItemEntity item && !InteractEvents.allowTossed((ServerPlayer) (Object) this, item)) {
            return false;
        }
        return original.call(level, entity);
    }
}
