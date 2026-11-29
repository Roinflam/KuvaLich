package pers.roinflam.kuvalich.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1.20.1 那版的 renderEntityInInventoryFollowsMouse：脚底落在 (x, y)，lookX / lookY 是中心减鼠标的偏移。
 * 1.21.1 的同名方法改成按框算中心、除实体缩放、还开裁剪，界面里的人像和图鉴里的生物会挪位置、被裁掉，
 * 所以照旧的算法摆好姿势，只借原版的 renderEntityInInventory 画。
 */
public final class EntityFigure {
    private EntityFigure() {
    }

    public static void renderFollowingLook(GuiGraphics g, int x, int y, int scale, float lookX, float lookY, LivingEntity entity) {
        float yaw = (float) Math.atan(lookX / 40.0F);
        float pitch = (float) Math.atan(lookY / 40.0F);
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf camera = new Quaternionf().rotateX(pitch * 20.0F * ((float) Math.PI / 180F));
        pose.mul(camera);
        float bodyRot = entity.yBodyRot;
        float yRot = entity.getYRot();
        float xRot = entity.getXRot();
        float headRotO = entity.yHeadRotO;
        float headRot = entity.yHeadRot;
        entity.yBodyRot = 180.0F + yaw * 20.0F;
        entity.setYRot(180.0F + yaw * 40.0F);
        entity.setXRot(-pitch * 20.0F);
        entity.yHeadRot = entity.getYRot();
        entity.yHeadRotO = entity.getYRot();
        try {
            InventoryScreen.renderEntityInInventory(g, x, y, scale, new Vector3f(), pose, camera, entity);
        } finally {
            entity.yBodyRot = bodyRot;
            entity.setYRot(yRot);
            entity.setXRot(xRot);
            entity.yHeadRotO = headRotO;
            entity.yHeadRot = headRot;
        }
    }
}
