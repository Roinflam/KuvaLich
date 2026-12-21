package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.mc112.damage.DamageTags;
import pers.roinflam.kuvalich.mc112.damage.DamageTypes;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;

@EventBusSubscriber
public final class MeleeSlamEvents {
    private MeleeSlamEvents() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof EntityPlayerMP player) MeleeSlam.tick(player);
    }

    // 落地伤害先于玩家 tick 末尾的范围结算。其它伤害照常处理。
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void landing(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player && DamageTags.isType(event.getSource(), DamageTypes.FALL)
                && MeleeSlam.protects(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player) MeleeSlam.clear(player);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player) MeleeSlam.clear(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player) MeleeSlam.clear(player);
    }
}
