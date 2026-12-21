package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.functional.MuzzleFlashRender;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.resource.pojo.model.BonesItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.util.ArrayList;
import java.util.List;

/**
 * 双持的枪模型里两把枪是一个整体，第三人称默认整个挂在右手上。
 * 这里把主手那一遍的副枪藏掉，再在左手上单独画一遍副枪，两把各跟各的手。
 */
public final class KuvaAkimbo {
    private static final String PARTNER = "partner";
    private static final String PAIR = "pair_";
    private static final List<BedrockPart> HIDDEN = new ArrayList<>();

    private static boolean split;
    private static boolean partnerPass;

    private KuvaAkimbo() {
    }

    public static void begin(LivingEntity entity) {
        // 左撇子时 TaCZ 不画主手枪，副手拿着东西时左手也腾不出来，这两种情况保持两把都在右手。
        split = entity.getMainArm() == HumanoidArm.RIGHT && entity.getOffhandItem().isEmpty()
                && KuvaGun.of(entity.getMainHandItem()) == KuvaGun.TWIN_STUBBAS;
    }

    public static void finish(ArmedModel model, LivingEntity entity, PoseStack pose, MultiBufferSource buffer, int light) {
        if (!split) return;
        split = false;
        ItemStack stack = entity.getMainHandItem();
        pose.pushPose();
        // 和 ItemInHandLayer 给左手物品的变换一致，只是仍按右手的显示环境交给 TaCZ（它不画左手环境）。
        model.translateToHand(HumanoidArm.LEFT, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-1 / 16F, 0.125F, -0.625F);
        boolean self = MuzzleFlashRender.isSelf;
        MuzzleFlashRender.isSelf = entity == Minecraft.getInstance().player;
        partnerPass = true;
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()
                    .renderItem(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffer, light);
        } finally {
            partnerPass = false;
            MuzzleFlashRender.isSelf = self;
        }
        pose.popPose();
    }

    public static void beforeModel(BedrockGunModel model, PoseStack pose, ItemDisplayContext context) {
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || !(split || partnerPass)) return;
        BedrockPart root = model.getNode("root");
        BedrockPart partner = model.getNode(PARTNER);
        if (root == null || partner == null) return;
        for (BedrockPart child : root.children) {
            if (child.name != null && child.name.startsWith("mag_extended")) {
                for (BedrockPart trim : child.children) {
                    hide(trim, (trim.name != null && trim.name.startsWith(PARTNER)) != partnerPass);
                }
            } else {
                hide(child, (child == partner || "kick_left".equals(child.name)) != partnerPass);
            }
        }
        if (partnerPass) shiftToGrip(model, partner, pose);
    }

    public static void afterModel() {
        for (BedrockPart part : HIDDEN) part.visible = true;
        HIDDEN.clear();
    }

    private static void hide(BedrockPart part, boolean hide) {
        if (hide && part.visible) {
            part.visible = false;
            HIDDEN.add(part);
        }
    }

    // 副枪的每根骨头都叫 pair_<主枪骨名>，两者轴点之差就是副枪相对主枪的摆放偏移，挪回去让它的握把落在手上。
    private static void shiftToGrip(BedrockGunModel model, BedrockPart partner, PoseStack pose) {
        for (BedrockPart child : partner.children) {
            if (child.name == null || !child.name.startsWith(PAIR)) continue;
            BonesItem pair = model.getBone(child.name);
            BonesItem main = model.getBone(child.name.substring(PAIR.length()));
            if (pair == null || main == null) continue;
            List<Float> a = pair.getPivot();
            List<Float> b = main.getPivot();
            // 模型空间 y 朝下，x、z 与文件一致。
            pose.translate((b.get(0) - a.get(0)) / 16F, (a.get(1) - b.get(1)) / 16F, (b.get(2) - a.get(2)) / 16F);
            return;
        }
    }
}
