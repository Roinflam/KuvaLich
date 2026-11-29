package pers.roinflam.kuvalich.mixin.client.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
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
 * 客户端世界卸载，三处位置照 NeoForge：换世界时 {@code setLevel} 一开头、旧世界还在；断开时 {@code disconnect} 里
 * {@code updateScreenAndTick} 之后、等内置服务端关掉之前；回配置阶段时 {@code clearClientLevel} 里
 * {@code updateScreenAndTick} 之前。都只在有旧世界时发。
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftLevelUnload {

    @Shadow
    @Nullable
    public ClientLevel level;

    @Inject(method = "setLevel(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/gui/screens/ReceivingLevelScreen$Reason;)V",
            at = @At("HEAD"))
    private void kuvalich$beforeSetLevel(ClientLevel newLevel, ReceivingLevelScreen.Reason reason, CallbackInfo ci) {
        kuvalich$unload();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;updateScreenAndTick(Lnet/minecraft/client/gui/screens/Screen;)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$afterScreenCleared(Screen nextScreen, boolean keepResourcePacks, CallbackInfo ci) {
        kuvalich$unload();
    }

    @Inject(method = "clearClientLevel(Lnet/minecraft/client/gui/screens/Screen;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;updateScreenAndTick(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private void kuvalich$beforeConfigScreen(Screen nextScreen, CallbackInfo ci) {
        kuvalich$unload();
    }

    private void kuvalich$unload() {
        if (level != null) {
            FabricClientEvents.onLevelUnload(level);
        }
    }
}
