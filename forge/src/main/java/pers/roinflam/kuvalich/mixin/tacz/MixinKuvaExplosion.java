package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.util.ExplodeUtil;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pers.roinflam.kuvalich.module.weapon.KuvaShot;

@Mixin(value = ExplodeUtil.class, remap = false)
public abstract class MixinKuvaExplosion {
    // 两版 TaCZ 在这里把伤害来源传成 null。让同一发多重射击的主爆各走一次原有爆炸判定。
    @ModifyArg(index = 3, method = "createExplosion", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/block/ProjectileExplosion;<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFFZLnet/minecraft/world/level/Explosion$BlockInteraction;)V"))
    private static DamageSource kuvalich$source(Level level, Entity owner, Entity projectile, DamageSource source,
                                               ExplosionDamageCalculator calculator, double x, double y, double z,
                                               float damage, float radius, boolean knockback, Explosion.BlockInteraction mode) {
        if (source == null && owner instanceof Player player && !KuvaShot.weapon(projectile).isEmpty()) {
            return new KuvaShot.Hit(player.damageSources().explosion(projectile, player), false);
        }
        return source;
    }
}
