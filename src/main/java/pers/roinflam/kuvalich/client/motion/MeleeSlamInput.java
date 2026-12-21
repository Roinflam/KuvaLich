package pers.roinflam.kuvalich.client.motion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.math.RayTraceResult;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.MeleeSlamPacket;
import pers.roinflam.kuvalich.platform.KuvaNet;

import java.lang.ref.WeakReference;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MeleeSlamInput {
    private static WeakReference<EntityPlayerSP> owner = new WeakReference<>(null);
    private static WeaponTrait pending;
    private static int waitUntil;
    private static boolean consumeHold;

    private MeleeSlamInput() {}

    private static void select(EntityPlayerSP player) {
        if (owner.get() == player) return;
        owner = new WeakReference<>(player);
        waitUntil = 0;
        consumeHold = false;
        pending = null;
    }

    public static boolean request(EntityPlayerSP player) {
        if (player == null || !MeleeSlam.canStart(player)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != player || mc.getRenderViewEntity() != player || mc.currentScreen != null
                || mc.playerController == null || mc.playerController.getIsHittingBlock()
                || MercyClient.isActive() || !KuvaNet.ready()) return false;
        // 空中准星正对着够得到的实体时照常普攻，不吞成下坠。
        if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY) return false;
        select(player);
        if (player.ticksExisted < waitUntil) return false;
        pending = WeaponTrait.of(player.getHeldItemMainhand().getItem());
        if (pending == null) return false;
        consumeHold = true;
        waitUntil = player.ticksExisted + 5;
        return true;
    }

    public static boolean blockDigging(EntityPlayerSP player, boolean held) {
        if (!held || player != owner.get()) consumeHold = false;
        return consumeHold;
    }

    // 玩家位置和本帧的俯角先随原版移动包送达，服务端再核对重击请求。
    @SubscribeEvent
    public static void afterMovement(ClientTickEvent.Post event) {
        if (pending == null) return;
        WeaponTrait trait = pending;
        pending = null;
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player != null && player == owner.get() && player.isEntityAlive() && !player.isHandActive()
                && WeaponTrait.of(player.getHeldItemMainhand().getItem()) == trait && KuvaNet.ready()) {
            KuvaNet.toServer(new MeleeSlamPacket(trait.id));
        }
    }

    public static void onPhase(KuvaFxPacket p) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null || player.getEntityId() != p.entityId()) return;
        int phase = p.a >>> 8;
        WeaponTrait trait = WeaponTrait.byId(p.a & 255);
        if (trait == null || phase > 2) return;
        select(player);
        waitUntil = player.ticksExisted + (phase == 0 ? 26 : 10);
        if (WeaponTrait.of(player.getHeldItemMainhand().getItem()) == trait) {
            FirstPersonMelee.onSlam(trait, phase);
        }
    }
}
