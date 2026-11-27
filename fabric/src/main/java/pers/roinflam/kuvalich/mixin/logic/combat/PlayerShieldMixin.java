package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.item.weapon.ArcaTitron;
import pers.roinflam.kuvalich.item.weapon.KuvaShildeg;
import pers.roinflam.kuvalich.item.weapon.PrismaVeritux;
import pers.roinflam.kuvalich.item.weapon.SanctiMagistar;

/**
 * 破盾：Forge 在 {@code Player.blockUsingShield} 里把原版的 {@code attacker.canDisableShield()} 换成了
 * 主手物品的 {@code canDisableShield(主手, 盾, 持盾者, 攻击者)}，默认实现就是原版那句。
 * 本模组有四把武器写了同名方法（不带 @Override，Forge 上是覆写），Fabric 上没人调，这里接上；
 * 别的物品照原版。新加写了 canDisableShield 的武器要补进下面的判断。
 * {@code Mob.maybeDisableShield} Forge 没改，这里也不动。
 */
@Mixin(Player.class)
public abstract class PlayerShieldMixin {

    // blockUsingShield 里只有这一次调用（偏移 6）
    @WrapOperation(method = "blockUsingShield",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;canDisableShield()Z"))
    private boolean kuvalich$canDisableShield(LivingEntity attacker, Operation<Boolean> original) {
        Player self = (Player) (Object) this;
        ItemStack weapon = attacker.getMainHandItem();
        Item item = weapon.getItem();
        if (item instanceof ArcaTitron w) {
            return w.canDisableShield(weapon, self.getUseItem(), self, attacker);
        }
        if (item instanceof KuvaShildeg w) {
            return w.canDisableShield(weapon, self.getUseItem(), self, attacker);
        }
        if (item instanceof PrismaVeritux w) {
            return w.canDisableShield(weapon, self.getUseItem(), self, attacker);
        }
        if (item instanceof SanctiMagistar w) {
            return w.canDisableShield(weapon, self.getUseItem(), self, attacker);
        }
        return original.call(attacker);
    }
}
