package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.client.resource.pojo.display.ammo.AmmoParticle;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

public final class SobekDisplay {
    private SobekDisplay() {
    }

    public static boolean local(EntityKineticBullet pellet) {
        var gun = pellet.getGunId();
        if (gun == null || !"kuvalich".equals(gun.getNamespace()) || !"kuva_sobek".equals(gun.getPath())) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && pellet.getOwner() == mc.player && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson() && KuvaGun.of(mc.player.getMainHandItem()) == KuvaGun.SOBEK;
    }

    // 主弹共用的火焰也沿眼位发出。只换掉本机首段，远端和其他枪包走原粒子逻辑。
    public static boolean sparks(EntityKineticBullet pellet, AmmoParticle style) {
        if (pellet.tickCount > 1 || style.getParticleOptions() != ParticleTypes.FLAME
                || style.getCount() != 2 || !local(pellet)) return false;
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        if (pellet.distanceToSqr(eye) > 24 * 24) return false;
        for (int i = 0; i < style.getCount(); i++) {
            Vec3 p = pellet.position().add(pellet.getDeltaMovement().scale(pellet.getRandom().nextDouble()));
            Vec3 correction = offset(p);
            if (correction == null) continue;
            p = p.add(correction);
            if (p.distanceToSqr(eye) <= 9) continue;
            var spark = mc.particleEngine.createParticle(style.getParticleOptions(), p.x, p.y, p.z, 0, 0, 0);
            if (spark != null) spark.setLifetime(style.getLifeTime());
        }
        return true;
    }

    // 弹体初始位置在眼睛处。只修正本机近段的画面，沿视线的距离和远端落点不变。
    @javax.annotation.Nullable
    public static Vec3 offset(Vec3 point) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition();
        Vec3 forward = new Vec3(camera.getLookVector());
        Vec3 sight = point.subtract(eye);
        double depth = sight.dot(forward);
        if (depth >= 24) return Vec3.ZERO;
        Vec3 muzzle = KuvaBeamOrigin.at(camera);
        if (muzzle == null) return depth < 2 ? null : Vec3.ZERO;
        Vec3 gun = muzzle.subtract(eye);
        double start = gun.dot(forward);
        if (start <= 0 || depth < start) return null;
        double t = (depth - start) / (24 - start);
        double blend = 1 - t * t * (3 - 2 * t);
        return gun.subtract(sight).add(forward.scale(depth - start)).scale(blend);
    }
}
