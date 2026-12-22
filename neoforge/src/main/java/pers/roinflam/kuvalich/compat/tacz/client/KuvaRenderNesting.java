package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

// TaCZ 1.2.0 起外层 render / renderFirstPersonArm 都转调带 MultiBufferSource 的重载，两层都挂了钩子，只让最外层生效。
public final class KuvaRenderNesting {
    // 枪包里的发光壳平时缩成二十分之一，亮的那几帧由动画放大 20 倍。
    private static final float GLOW = 20;
    private static final String[] GLOWS = {"flare", "flare_jaw", "flare_0", "flare_1", "flare_2", "flare_3", "flare_top", "flare_low",
            "flare_l_0", "flare_l_1", "flare_r_0", "flare_r_1", "pair_flare"};

    private static int gunDepth;
    private static int armDepth;

    private KuvaRenderNesting() {
    }

    public static void gunEnter(BedrockGunModel model, PoseStack pose, ItemStack stack, ItemDisplayContext context) {
        if (gunDepth++ > 0) return;
        if (context.firstPerson()) {
            capGlow(model);
            KuvaGunScale.applyToModel(stack, pose);
        } else {
            KuvaAkimbo.beforeModel(model, pose, context);
        }
    }

    // 射速快过发光那几十毫秒时，TaCZ 会把前后两发的缩放乘在一起，不封顶就是一圈糊满屏的光环。
    private static void capGlow(BedrockGunModel model) {
        for (String name : GLOWS) {
            BedrockPart part = model.getNode(name + "_illuminated");
            if (part == null || part.xScale <= GLOW) continue;
            part.xScale = part.yScale = part.zScale = GLOW;
        }
    }

    public static void gunExit() {
        if (gunDepth > 0 && --gunDepth == 0) KuvaAkimbo.afterModel();
    }

    public static void armEnter(PoseStack pose, HumanoidArm hand) {
        if (armDepth++ > 0) return;
        KuvaGunScale.applyToArm(pose, hand);
        KuvaArmExtension.begin();
    }

    public static void armExit() {
        if (armDepth > 0 && --armDepth == 0) KuvaArmExtension.end();
    }
}
