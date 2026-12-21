package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.util.EnumSet;
import java.util.Set;

/** 赤毒枪第一人称手臂往肩膀方向接长，检视、装弹时手伸远了也看不到上臂的断口。 */
public final class KuvaArmExtension {
    // 每段取手臂贴图最靠肩的 4 行，逐段上下翻转，接缝两侧始终是同一行像素。
    private static final int ROWS = 4;
    // 离线逐帧扫过 19 把枪的全部动作，接 12 像素断口就已出画，这里留一倍余量给宽屏和动作过渡。
    private static final int SEGMENTS = 6;
    private static final float SLEEVE_GROW = 0.25F;
    private static final Set<Direction> SIDES = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> SIDES_AND_END = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN);
    private static final ModelPart.Cube[] CUBES = new ModelPart.Cube[16];

    private static boolean armed;

    private KuvaArmExtension() {
    }

    public static void begin() {
        armed = KuvaGun.of(KeepingItemRenderer.getRenderer().getCurrentItem()) != null;
    }

    public static void end() {
        armed = false;
    }

    public static void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                              ModelPart arm, ModelPart sleeve, boolean left) {
        if (!armed) return;
        armed = false;
        ResourceLocation skin = player.getSkin().texture();
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        pose.pushPose();
        arm.translateAndRotate(pose);
        // 翻转的段绕序是反的，两种材质都不能带背面剔除。
        draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(skin)), light, left, slim, false);
        if (sleeve.visible) draw(pose, buffer.getBuffer(RenderType.entityTranslucent(skin)), light, left, slim, true);
        pose.popPose();
    }

    private static void draw(PoseStack pose, VertexConsumer out, int light, boolean left, boolean slim, boolean sleeve) {
        float top = sleeve ? -2 - SLEEVE_GROW : -2;
        for (int i = 0; i < SEGMENTS; i++) {
            boolean flip = (i & 1) == 0;
            pose.pushPose();
            if (flip) {
                pose.translate(0, (top - ROWS * i) / 16F, 0);
                pose.scale(1, -1, 1);
            } else {
                pose.translate(0, (top - ROWS * (i + 1)) / 16F, 0);
            }
            cube(left, slim, sleeve, i == SEGMENTS - 1).compile(pose.last(), out, light, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
        }
    }

    private static ModelPart.Cube cube(boolean left, boolean slim, boolean sleeve, boolean last) {
        int key = (left ? 1 : 0) | (slim ? 2 : 0) | (sleeve ? 4 : 0) | (last ? 8 : 0);
        ModelPart.Cube cube = CUBES[key];
        if (cube == null) {
            // 和 PlayerModel 里四条手臂、袖子的方块定义一一对应，只是高度换成 4 行。
            int u = left ? (sleeve ? 48 : 32) : 40;
            int v = left ? 48 : (sleeve ? 32 : 16);
            float x = left ? -1 : (slim ? -2 : -3);
            float grow = sleeve ? SLEEVE_GROW : 0;
            cube = new ModelPart.Cube(u, v, x, 0, -2, slim ? 3 : 4, ROWS, 4, grow, 0, grow, false, 64, 64,
                    last ? SIDES_AND_END : SIDES);
            CUBES[key] = cube;
        }
        return cube;
    }
}
