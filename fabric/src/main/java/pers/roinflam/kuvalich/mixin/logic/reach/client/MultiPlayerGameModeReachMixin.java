package pers.roinflam.kuvalich.mixin.logic.reach.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeReachMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    // 原版返回创造 5.0、其余 4.5，Forge 换成方块交互距离（创造 +0.5）。加的是差值，别的模组在返回值上改过的不丢
    @ModifyReturnValue(method = "getPickRange", at = @At("RETURN"))
    private float kuvalich$blockReach(float range) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return range;
        }
        double vanilla = player.isCreative() ? 5.0 : 4.5;
        return Math.max(0.0F, range + (float) (FabricAttributes.blockReach(player) - vanilla));
    }
}
