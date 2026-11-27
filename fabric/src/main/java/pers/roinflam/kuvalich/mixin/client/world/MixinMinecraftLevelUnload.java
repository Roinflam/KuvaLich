package pers.roinflam.kuvalich.mixin.client.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 客户端世界卸载，位置照 Forge：换世界时 {@code setLevel} 一开头、旧世界还在；断开时 {@code clearLevel} 里
 * {@code updateScreenAndTick} 之后、等内置服务端关掉之前。两处都只在有旧世界时发。
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftLevelUnload {

    @Shadow
    @Nullable
    public ClientLevel level;

    @Inject(method = "setLevel(Lnet/minecraft/client/multiplayer/ClientLevel;)V", at = @At("HEAD"))
    private void kuvalich$beforeSetLevel(ClientLevel newLevel, CallbackInfo ci) {
        if (level != null) {
            FabricClientEvents.onLevelUnload(level);
        }
    }

    @Inject(method = "clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;updateScreenAndTick(Lnet/minecraft/client/gui/screens/Screen;)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$afterScreenCleared(Screen nextScreen, CallbackInfo ci) {
        if (level != null) {
            FabricClientEvents.onLevelUnload(level);
        }
    }
}
