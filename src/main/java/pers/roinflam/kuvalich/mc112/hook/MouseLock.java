package pers.roinflam.kuvalich.mc112.hook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.MouseFilter;
import net.minecraft.util.MouseHelper;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.function.BooleanSupplier;

/**
 * 锁住鼠标转视角：把 {@code mc.mouseHelper} 换成自己的子类，锁着的时候每帧读完位移就清零。
 * <p>
 * 1.12.2 的平滑镜头（电影视角）把位移攒在 {@code EntityRenderer} 里，每 tick 滤一次、每帧按滤过的量转，
 * 光清位移的话锁住以后还会按惯性转一阵，交还时也会甩一下；所以锁着的每一帧把那几个余量也清掉。
 * </p>
 * <p>
 * 别的模组也会换这个对象。{@link #install} 只在当前还是原版类时才换，换不了返回 false，
 * 调用方自己退到每帧把视角拧回去。
 * </p>
 */
public final class MouseLock {

    @Nullable
    private static BooleanSupplier condition;
    @Nullable
    private static Field smoothYaw;
    @Nullable
    private static Field smoothPitch;
    @Nullable
    private static Field smoothFilterX;
    @Nullable
    private static Field smoothFilterY;
    @Nullable
    private static Field filterXAxis;
    @Nullable
    private static Field filterYAxis;
    private static boolean fieldsLooked;

    private MouseLock() {
    }

    /**
     * @param locked 每帧问一次，true 时清掉这一帧的位移
     * @return 已经装上（含之前装过）为 true；当前对象被别的模组换过时为 false
     */
    public static boolean install(@Nonnull BooleanSupplier locked) {
        Minecraft mc = Minecraft.getMinecraft();
        condition = locked;
        MouseHelper current = mc.mouseHelper;
        if (current instanceof Locking) {
            return true;
        }
        if (current != null && current.getClass() != MouseHelper.class) {
            return false;
        }
        mc.mouseHelper = new Locking();
        return true;
    }

    public static boolean installed() {
        return Minecraft.getMinecraft().mouseHelper instanceof Locking;
    }

    public static boolean isLocked() {
        BooleanSupplier c = condition;
        return c != null && c.getAsBoolean();
    }

    /** 清掉平滑镜头里攒着的转动量。字段找不到时只清位移，不报错。 */
    public static void clearSmoothing() {
        EntityRenderer er = Minecraft.getMinecraft().entityRenderer;
        if (er == null) {
            return;
        }
        lookUpFields();
        setFloat(smoothYaw, er);
        setFloat(smoothPitch, er);
        setFloat(smoothFilterX, er);
        setFloat(smoothFilterY, er);
        resetFilter(filterXAxis, er);
        resetFilter(filterYAxis, er);
    }

    private static void lookUpFields() {
        if (fieldsLooked) {
            return;
        }
        fieldsLooked = true;
        smoothYaw = Reflect.fieldOrNull(EntityRenderer.class, "smoothCamYaw", "field_78496_H");
        smoothPitch = Reflect.fieldOrNull(EntityRenderer.class, "smoothCamPitch", "field_78497_I");
        smoothFilterX = Reflect.fieldOrNull(EntityRenderer.class, "smoothCamFilterX", "field_78498_J");
        smoothFilterY = Reflect.fieldOrNull(EntityRenderer.class, "smoothCamFilterY", "field_78499_K");
        filterXAxis = Reflect.fieldOrNull(EntityRenderer.class, "mouseFilterXAxis", "field_78527_v");
        filterYAxis = Reflect.fieldOrNull(EntityRenderer.class, "mouseFilterYAxis", "field_78526_w");
        if (smoothYaw == null || smoothPitch == null || smoothFilterX == null || smoothFilterY == null
                || filterXAxis == null || filterYAxis == null) {
            LogUtil.warn("MouseLock: smooth camera fields not found, smoothing remainder is not cleared");
        }
    }

    private static void setFloat(@Nullable Field f, Object target) {
        if (f != null) {
            Reflect.set(f, target, 0.0F);
        }
    }

    private static void resetFilter(@Nullable Field f, Object target) {
        if (f != null) {
            Object filter = Reflect.get(f, target);
            if (filter instanceof MouseFilter) {
                ((MouseFilter) filter).reset();
            }
        }
    }

    private static final class Locking extends MouseHelper {
        @Override
        public void mouseXYChange() {
            super.mouseXYChange();
            if (isLocked()) {
                deltaX = 0;
                deltaY = 0;
                clearSmoothing();
            }
        }
    }
}
