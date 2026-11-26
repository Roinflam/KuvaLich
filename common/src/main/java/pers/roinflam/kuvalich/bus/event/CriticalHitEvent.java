package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Forge：CriticalHitEvent；NeoForge 1.21.1：CriticalHitEvent（倍率改叫 getDamageMultiplier）。
 * 成员照 Forge 1.20.1 的名字；Forge 那边「这一击算不算暴击」走事件结果，本模组监听不改它，这里不开口子。
 */
public class CriticalHitEvent extends PlayerEvent {

    private final Entity target;
    private final float oldDamageModifier;
    private final boolean vanillaCritical;
    private float damageModifier;

    public CriticalHitEvent(Player player, Entity target, float damageModifier, boolean vanillaCritical) {
        super(player);
        this.target = target;
        this.damageModifier = damageModifier;
        this.oldDamageModifier = damageModifier;
        this.vanillaCritical = vanillaCritical;
    }

    public Entity getTarget() {
        return target;
    }

    public float getDamageModifier() {
        return damageModifier;
    }

    public void setDamageModifier(float damageModifier) {
        this.damageModifier = damageModifier;
    }

    public float getOldDamageModifier() {
        return oldDamageModifier;
    }

    public boolean isVanillaCritical() {
        return vanillaCritical;
    }
}
