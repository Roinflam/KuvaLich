package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

@Mixin(targets = "com.tacz.guns.compat.playeranimator.animation.AnimationManager", remap = false)
public abstract class MixinTwinPlayerAnimation {
    // 第三人称在 TaCZ 请求开火时选动作，比第一人称收到击发事件早。
    @ModifyVariable(method = "playOnceAnimation", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String kuvalich$arm(String original, AbstractClientPlayer shooter, GunDisplayInstance display,
                                       ResourceLocation layer, String clip) {
        var player = Minecraft.getInstance().player;
        if (shooter == player && "normal_fire_upper".equals(original) && KuvaTwinInput.equipped(player)) {
            return KuvaTwinInput.pendingLeft() ? "left_fire_upper" : "right_fire_upper";
        }
        return original;
    }
}
