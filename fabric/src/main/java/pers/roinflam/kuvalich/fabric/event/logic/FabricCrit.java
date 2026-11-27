package pers.roinflam.kuvalich.fabric.event.logic;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.CriticalHitEvent;

/**
 * 近战暴击判定，{@code Player.attack} 里的注入和平台接口的 {@code criticalHit} 都走这里。
 * 照 Forge 的 {@code ForgeHooks.getCriticalHit}：结果是 ALLOW，或 DEFAULT 且原版判了暴击，才用事件里的倍率。
 * 本模组的事件不开放改结果，恒为 DEFAULT，所以就是「原版暴击才算」。
 */
public final class FabricCrit {

    private FabricCrit() {
    }

    public static float criticalHit(Player player, Entity target, boolean vanillaCritical, float damageModifier) {
        CriticalHitEvent event = KuvaBus.post(new CriticalHitEvent(player, target, damageModifier, vanillaCritical));
        return vanillaCritical ? event.getDamageModifier() : 1.0F;
    }
}
