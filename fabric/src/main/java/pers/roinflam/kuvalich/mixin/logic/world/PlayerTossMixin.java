package pers.roinflam.kuvalich.mixin.logic.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

@Mixin(Player.class)
public abstract class PlayerTossMixin implements InteractEvents.TossState {

    @Unique
    private int kuvalich$toss;

    @Override
    public int kuvalich$tossState() {
        return kuvalich$toss;
    }

    @Override
    public void kuvalich$setTossState(int state) {
        kuvalich$toss = state;
    }

    // Forge 把 drop(ItemStack, boolean) 整个换成了发扔物事件的那一套。只包它里面对三参 drop 的调用，
    // 不挂三参 drop 本身：死亡掉落、别的模组的假掉落也走三参，Forge 不发
    @WrapOperation(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity kuvalich$tossStack(Player self, ItemStack stack, boolean dropAround, boolean includeThrower,
                                          Operation<ItemEntity> original) {
        return InteractEvents.toss(self, () -> original.call(self, stack, dropAround, includeThrower));
    }
}
