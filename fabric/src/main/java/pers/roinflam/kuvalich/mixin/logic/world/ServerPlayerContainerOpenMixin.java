package pers.roinflam.kuvalich.mixin.logic.world;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

import java.util.OptionalInt;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerContainerOpenMixin {

    // openMenu 里只有成功那条路会写 containerMenu，Forge 也是写完就发。带额外数据的 Fabric 界面同样走这里
    @Inject(method = "openMenu",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/server/level/ServerPlayer;containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;",
                    opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void kuvalich$menuOpened(MenuProvider provider, CallbackInfoReturnable<OptionalInt> cir) {
        InteractEvents.containerOpened((ServerPlayer) (Object) this);
    }

    // Forge 在 initMenu 之后、方法末尾发
    @Inject(method = "openHorseInventory", at = @At("TAIL"))
    private void kuvalich$horseOpened(AbstractHorse horse, Container container, CallbackInfo ci) {
        InteractEvents.containerOpened((ServerPlayer) (Object) this);
    }
}
