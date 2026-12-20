package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

// TaCZ 1.2.0 起外层 render / renderFirstPersonArm 都转调带 MultiBufferSource 的重载，两层都挂了钩子，只让最外层生效。
public final class KuvaRenderNesting {
    private static int gunDepth;
    private static int armDepth;

    private KuvaRenderNesting() {
    }

    public static void gunEnter(BedrockGunModel model, PoseStack pose, ItemStack stack, ItemDisplayContext context) {
        if (gunDepth++ > 0) return;
        if (context.firstPerson()) {
            KuvaGunScale.applyToModel(stack, pose);
        } else {
            KuvaAkimbo.beforeModel(model, pose, context);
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
