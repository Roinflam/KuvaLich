package pers.roinflam.kuvalich.client.motion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.entity.Entities;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.render.Camera;

import java.util.Random;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.client.renderer.GhoulsawBlade;

/** 咬合时粒子从锯盘外缘甩出，磨削声由命中事件按连击段数播放。 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class SawBite {
    private static final Random RANDOM = new Random();
    private static final int HOT = 0xFFE08A, AMBER = 0xFF7A1A, EMBER = 0xD93A1A, CHIP = 0x3A2B27;

    private SawBite() {}

    @SubscribeEvent
    public static void afterTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        EntityLivingBase target = FirstPersonMelee.bitten();
        float bite = player == null || mc.isGamePaused() ? 0 : FirstPersonMelee.biting(player);
        if (bite < .1F || target == null || Entities.isRemoved(target) || target.world != player.world) {
            return;
        }
        Camera camera = Camera.main();
        Vec3d look = vec(camera.getLookVector()), up = vec(camera.getUpVector());
        Vec3d right = vec(camera.getLeftVector()).scale(-1);
        Vec3d aim = look, fling = up, out = right.scale(-1);
        Vector3f rim = new Vector3f(), flow = new Vector3f(), away = new Vector3f();
        if (GhoulsawBlade.rim(rim, flow, away)) {
            // 手里的东西固定按 70° 视野画，世界按设置里的视野画，同一个屏幕位置要换算一下。
            double wide = Math.tan(Math.toRadians(mc.gameSettings.fovSetting * .5)) / Math.tan(Math.toRadians(35));
            aim = look.add(right.scale(rim.x / -rim.z * wide)).add(up.scale(rim.y / -rim.z * wide)).normalize();
            fling = right.scale(flow.x).add(up.scale(flow.y)).add(look.scale(-flow.z));
            out = right.scale(away.x).add(up.scale(away.y)).add(look.scale(-away.z));
        }
        Vec3d at = contact(camera.getPosition(), target, aim);

        boolean down = FirstPersonMelee.sawDownstroke();
        int sparks = 4 + Math.round(5 * bite);
        for (int i = 0; i < sparks; i++) {
            // 第二段正切方向被前臂挡住，大半火花沿下缘向外反弹。
            float fan = down && i % 4 != 0 ? 108 + RANDOM.nextFloat() * 23 : RANDOM.nextFloat() * 75;
            fan *= Mth.DEG_TO_RAD;
            double speed = .2 + .28 * RANDOM.nextDouble();
            Vec3d v = fling.scale(speed * Mth.cos(fan)).add(out.scale(speed * Mth.sin(fan))).add(look.scale(-.04))
                    .add(spread(.05));
            if (down && fan > Mth.HALF_PI) {
                v = v.subtract(look.scale(v.dotProduct(look))).normalize().scale(speed).subtract(look.scale(.08));
            }
            KuvaParticles.spark(at.x, at.y, at.z).vel(v.x, v.y, v.z).gravity(.03F).drag(.9F)
                    .color(HOT).color2(AMBER).alpha(1).size(.45F, .1F).sizeCurve(FxCurve.OUT_CUBIC)
                    .orient(KuvaParticles.Orient.VELOCITY).life(5 + RANDOM.nextInt(6)).tier(FxTier.C).spawn();
        }
        // 火花是加法混合，亮背景上发虚，所以碎屑里掺几粒烧红的；剩下的慢、暗、往下掉。
        for (int i = 0, n = 3 + RANDOM.nextInt(2); i < n; i++) {
            boolean hot = i < 2;
            float fan = RANDOM.nextFloat() * 80 * Mth.DEG_TO_RAD;
            double speed = hot ? .12 + .14 * RANDOM.nextDouble() : .05 + .07 * RANDOM.nextDouble();
            Vec3d v = fling.scale(speed * Mth.cos(fan)).add(out.scale(speed * Mth.sin(fan))).add(look.scale(-.04))
                    .add(spread(.05));
            KuvaParticles.shard(at.x, at.y, at.z).vel(v.x, v.y + .04, v.z).gravity(.045F).drag(.93F)
                    .color(hot ? HOT : i == 2 ? EMBER : CHIP).color2(hot ? AMBER : CHIP).alpha(.95F)
                    .size(hot ? .07F : .09F, hot ? .03F : .05F).spin(.5F)
                    .life((hot ? 5 : 8) + RANDOM.nextInt(6)).tier(FxTier.C).spawn();
        }
        Vec3d flash = at.add(out.scale(.06));
        KuvaParticles.glow(flash.x, flash.y, flash.z).color(HOT).color2(AMBER).alpha(.6F + .3F * bite)
                .size(.26F + .1F * RANDOM.nextFloat(), .14F).life(2).tier(FxTier.C).spawn();
    }

    // 视线打在目标包围盒上的那一点，往回收一点免得埋进模型里；偏出去了就取面前差不多远的位置。
    private static Vec3d contact(Vec3d eye, EntityLivingBase target, Vec3d aim) {
        RayTraceResult hit = target.getEntityBoundingBox().calculateIntercept(eye, eye.add(aim.scale(6)));
        double reach = hit != null ? hit.hitVec.distanceTo(eye) - .1
                : Math.sqrt(Boxes.distanceToSqr(target.getEntityBoundingBox(), eye)) + .15;
        return eye.add(aim.scale(Mth.clamp(reach, .7, 4.5)));
    }

    private static Vec3d vec(Vector3f v) {
        return new Vec3d(v.x, v.y, v.z);
    }

    private static Vec3d spread(double amount) {
        return new Vec3d((RANDOM.nextDouble() - .5) * 2 * amount, (RANDOM.nextDouble() - .5) * 2 * amount,
                (RANDOM.nextDouble() - .5) * 2 * amount);
    }
}
