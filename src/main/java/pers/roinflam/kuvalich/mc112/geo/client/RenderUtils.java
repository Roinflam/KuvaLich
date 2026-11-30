package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.geo.CoreGeoBone;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Axis;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.mc112.math.Vector3f;

/** 1.20.1 GeckoLib 4 {@code RenderUtils} 里按骨骼、立方体摆矩阵的那几个，算法照 4 逐行搬。 */
public final class RenderUtils {

    private RenderUtils() {
    }

    public static void translateMatrixToBone(PoseStack poseStack, CoreGeoBone bone) {
        poseStack.translate(-bone.getPosX() / 16f, bone.getPosY() / 16f, bone.getPosZ() / 16f);
    }

    public static void rotateMatrixAroundBone(PoseStack poseStack, CoreGeoBone bone) {
        if (bone.getRotZ() != 0) {
            poseStack.mulPose(Axis.ZP.rotation(bone.getRotZ()));
        }
        if (bone.getRotY() != 0) {
            poseStack.mulPose(Axis.YP.rotation(bone.getRotY()));
        }
        if (bone.getRotX() != 0) {
            poseStack.mulPose(Axis.XP.rotation(bone.getRotX()));
        }
    }

    public static void rotateMatrixAroundCube(PoseStack poseStack, GeoCube cube) {
        Vec3d rotation = cube.rotation();
        poseStack.mulPose(new Quaternionf().rotationZ((float) rotation.z));
        poseStack.mulPose(new Quaternionf().rotationY((float) rotation.y));
        poseStack.mulPose(new Quaternionf().rotationX((float) rotation.x));
    }

    public static void scaleMatrixForBone(PoseStack poseStack, CoreGeoBone bone) {
        poseStack.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
    }

    public static void translateToPivotPoint(PoseStack poseStack, GeoCube cube) {
        Vec3d pivot = cube.pivot();
        poseStack.translate((float) pivot.x / 16f, (float) pivot.y / 16f, (float) pivot.z / 16f);
    }

    public static void translateToPivotPoint(PoseStack poseStack, CoreGeoBone bone) {
        poseStack.translate(bone.getPivotX() / 16f, bone.getPivotY() / 16f, bone.getPivotZ() / 16f);
    }

    public static void translateAwayFromPivotPoint(PoseStack poseStack, GeoCube cube) {
        Vec3d pivot = cube.pivot();
        poseStack.translate(-(float) pivot.x / 16f, -(float) pivot.y / 16f, -(float) pivot.z / 16f);
    }

    public static void translateAwayFromPivotPoint(PoseStack poseStack, CoreGeoBone bone) {
        poseStack.translate(-bone.getPivotX() / 16f, -bone.getPivotY() / 16f, -bone.getPivotZ() / 16f);
    }

    public static void translateAndRotateMatrixForBone(PoseStack poseStack, CoreGeoBone bone) {
        translateToPivotPoint(poseStack, bone);
        rotateMatrixAroundBone(poseStack, bone);
    }

    public static void prepMatrixForBone(PoseStack poseStack, CoreGeoBone bone) {
        translateMatrixToBone(poseStack, bone);
        translateToPivotPoint(poseStack, bone);
        rotateMatrixAroundBone(poseStack, bone);
        scaleMatrixForBone(poseStack, bone);
        translateAwayFromPivotPoint(poseStack, bone);
    }

    public static void fixInvertedFlatCube(GeoCube cube, Vector3f normal) {
        Vec3d size = cube.size();
        if (normal.x() < 0 && (size.y == 0 || size.z == 0)) {
            normal.mul(-1, 1, 1);
        }
        if (normal.y() < 0 && (size.x == 0 || size.z == 0)) {
            normal.mul(1, -1, 1);
        }
        if (normal.z() < 0 && (size.x == 0 || size.y == 0)) {
            normal.mul(1, 1, -1);
        }
    }

    /** 真实时间折成的刻数（一秒 20 刻）。 */
    public static double getCurrentTick() {
        return Minecraft.getSystemTime() / 50d;
    }
}
