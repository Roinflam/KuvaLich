package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import net.minecraft.client.Camera;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pers.roinflam.kuvalich.client.fx.script.KuvaEnergyFx;

public final class KuvaBeamOrigin {
    private KuvaBeamOrigin() {
    }

    public static void register() {
        KuvaEnergyFx.setEmitter(KuvaBeamOrigin::at);
        KuvaGunAudio.register();
        KuvaShellFx.register();
        NeoForge.EVENT_BUS.register(BrammaDraw.INPUT);
        NeoForge.EVENT_BUS.register(KuvaTwinInput.class);
    }

    static Vec3 at(Camera camera) {
        // TaCZ 已校正手持模型与世界视野之差。拷贝后再转到世界坐标，避免改到下一次绘制的偏移。
        Vector3f offset = new Vector3f(GunItemRendererWrapper.muzzleRenderOffset);
        if (!offset.isFinite() || offset.z > -0.09F || offset.lengthSquared() > 16) return null;
        // 手持模型向 -Z 看，屏幕右侧为 +X；1.21 的 Camera 也是 -Z 为前、+X 为右，不用翻轴。
        return camera.getPosition().add(new Vec3(offset.rotate(camera.rotation())));
    }
}
