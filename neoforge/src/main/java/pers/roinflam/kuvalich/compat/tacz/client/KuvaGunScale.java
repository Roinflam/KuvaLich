package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import com.tacz.guns.client.animation.screen.RefitTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

// 空战武器比主武器大一圈。TaCZ 的显示配置只管第三人称、掉落物和展示框的缩放，
// 第一人称在这里把枪体放大，两条手臂再缩回原粗细，手仍然落在握把上。
public final class KuvaGunScale {
    private KuvaGunScale() {
    }

    private record Spec(float scale, float pivotY, float pivotZ) {
    }

    // 轴点（模型文件坐标）取枪身中线、右手握点的前后位置、枪身顶面往上一点：
    // 放大后枪管仍压在准星下方，多出来的体积主要朝下、朝前长。
    private static final Spec GRATTLER = new Spec(1.3F, 14F, 2.27F);
    private static final Spec AYANGA = new Spec(1.4F, 14.5F, 3.23F);

    private static Spec spec(ItemStack stack) {
        KuvaGun gun = KuvaGun.of(stack);
        if (gun == KuvaGun.GRATTLER) return GRATTLER;
        if (gun == KuvaGun.AYANGA) return AYANGA;
        return null;
    }

    // 开镜和改装界面按原大小画：机瞄、瞄具的视点都是照原模型对的，放大会把它们带偏。
    private static float current(Spec spec) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        float keep = 1 - Mth.clamp(RefitTransform.getOpeningProgress(), 0, 1);
        if (player != null) {
            keep *= 1 - Mth.clamp(IClientPlayerGunOperator.fromLocalPlayer(player).getClientAimingProgress(mc.getTimer().getGameTimeDeltaPartialTick(true)), 0, 1);
        }
        return 1 + (spec.scale - 1) * keep;
    }

    public static void applyToModel(ItemStack stack, PoseStack pose) {
        Spec spec = spec(stack);
        if (spec == null) return;
        float scale = current(spec);
        // 模型空间 y 朝下，根骨原点在文件坐标 24 像素高处。
        float y = 1.5F - spec.pivotY / 16F;
        float z = spec.pivotZ / 16F;
        pose.translate(0, y, z);
        pose.scale(scale, scale, scale);
        pose.translate(0, -y, -z);
    }

    public static void applyToArm(PoseStack pose, HumanoidArm arm) {
        Spec spec = spec(KeepingItemRenderer.getRenderer().getCurrentItem());
        if (spec == null) return;
        // 这里的局部坐标里手臂宽 4～8、长 0～12，手骨轴点（拳心）在 (±6, 11)。
        float x = (arm == HumanoidArm.LEFT ? 6 : -6) / 16F;
        float y = 11 / 16F;
        float inverse = 1 / current(spec);
        pose.translate(x, y, 0);
        pose.scale(inverse, inverse, inverse);
        pose.translate(-x, -y, 0);
    }
}
