package pers.roinflam.kuvalich.client.motion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.network.play.client.CPacketAnimation;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.mc112.entity.Entities;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * 第一人称近战的伤害跟着动作走：点击时只记下目标，武器落到目标上那一刻才把攻击发给服务端。
 * 点击和落点之间不重置冷却，服务端按落点那一刻的蓄力算伤害，冷却也从落点起算。
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MeleeStrike {
    // 受击闪红要等服务端回包，提前一 tick 发出去，闪红和落点才对得上。
    private static final double LEAD = 1;

    private static final ArrayDeque<Blow> BLOWS = new ArrayDeque<>(2);
    private static WeakReference<EntityPlayerSP> owner = new WeakReference<>(null);

    private MeleeStrike() {}

    private static final class Blow {
        final int id, slot;
        final Item item;
        EntityLivingBase target;
        double reach;

        Blow(int id, EntityPlayerSP player) {
            this.id = id;
            this.slot = player.inventory.currentItem;
            this.item = player.getHeldItemMainhand().getItem();
        }

        void aimAt(EntityLivingBase entity, EntityPlayerSP player) {
            target = entity;
            // 预备期间双方都可能挪动，留半格余量。
            reach = Math.max(3, Math.sqrt(Boxes.distanceToSqr(entity.getEntityBoundingBox(), player.getPositionEyes(1.0F)))) + .5;
        }
    }

    /** 左键点在实体上时调用。返回 true 表示这一下接下了，攻击留到落点再发。 */
    public static boolean defer(EntityPlayerSP player) {
        Minecraft mc = Minecraft.getMinecraft();
        if (player == null || mc.player != player || mc.playerController == null || player.isSpectator()
                || MercyClient.isActive() || !pointsAtEntity(mc)
                || !(mc.objectMouseOver.entityHit instanceof EntityLivingBase target) || !target.isEntityAlive()) return false;
        if (owner.get() != player) {
            BLOWS.clear();
            owner = new WeakReference<>(player);
        }
        Blow pending = BLOWS.peek();
        int id = FirstPersonMelee.press(player, target, pending == null ? null : pending.target);
        if (id == 0) return false;
        for (Iterator<Blow> it = BLOWS.iterator(); it.hasNext();) {
            Blow blow = it.next();
            if (blow.id == id) {
                // 已经排着一下了，只跟着准星换目标。
                blow.aimAt(target, player);
                return true;
            }
            // 攻速高到上一下还没落就被这一下顶掉时，上一下当场结算，不吞。
            if (Double.isNaN(FirstPersonMelee.strikeTime(blow.id))) {
                it.remove();
                land(mc, player, blow);
            }
        }
        Blow blow = new Blow(id, player);
        blow.aimAt(target, player);
        BLOWS.add(blow);
        return true;
    }

    /** 武器还没落下时又点了一下空处或方块：原版会把冷却清零，等于白白削掉还在路上的那一下，所以不放行。 */
    public static boolean swallow(EntityPlayerSP player) {
        if (BLOWS.isEmpty() || player == null || owner.get() != player) return false;
        return !pointsAtEntity(Minecraft.getMinecraft());
    }

    @SubscribeEvent
    public static void afterTick(ClientTickEvent.Post event) {
        if (BLOWS.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || player != owner.get() || !player.isEntityAlive() || player.isSpectator()
                || mc.currentScreen != null || mc.playerController == null || MercyClient.isActive()) {
            BLOWS.clear();
            return;
        }
        while (!BLOWS.isEmpty()) {
            Blow blow = BLOWS.peek();
            double due = FirstPersonMelee.strikeTime(blow.id);
            if (Double.isNaN(due) || player.inventory.currentItem != blow.slot
                    || player.getHeldItemMainhand().getItem() != blow.item) {
                BLOWS.poll();
                continue;
            }
            if (due > player.ticksExisted + LEAD) return;
            BLOWS.poll();
            land(mc, player, blow);
        }
    }

    private static void land(Minecraft mc, EntityPlayerSP player, Blow blow) {
        EntityLivingBase target = aim(mc, player, blow);
        if (target == null) return;
        FirstPersonMelee.connect(blow.id, target);
        mc.playerController.attackEntity(player, target);
        // 只发挥手包，不调 swing：本地再挥一下会被当成新的一次出手。别人看到的挥手和伤害同时出现。
        player.connection.sendPacket(new CPacketAnimation(EnumHand.MAIN_HAND));
    }

    private static boolean pointsAtEntity(Minecraft mc) {
        return mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY;
    }

    // 落点时准星下有活物就打它，否则打点击时那个，前提是它还活着、还够得到、还在面前。
    private static EntityLivingBase aim(Minecraft mc, EntityPlayerSP player, Blow blow) {
        if (pointsAtEntity(mc) && mc.objectMouseOver.entityHit instanceof EntityLivingBase seen
                && seen.isEntityAlive()) return seen;
        EntityLivingBase first = blow.target;
        if (first == null || !first.isEntityAlive() || Entities.isRemoved(first) || first.world != player.world) return null;
        Vec3d eye = player.getPositionEyes(1.0F);
        double distance = Math.sqrt(Boxes.distanceToSqr(first.getEntityBoundingBox(), eye));
        if (distance > blow.reach) return null;
        Vec3d toward = first.getEntityBoundingBox().getCenter().subtract(eye);
        return distance < 1 || toward.normalize().dotProduct(player.getLookVec()) >= .5 ? first : null;
    }
}
