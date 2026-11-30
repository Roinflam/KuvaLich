package pers.roinflam.kuvalich.mc112.geo;

/**
 * 1.20.1 GeckoLib 4 {@code CoreGeoBone}：骨骼的位移、旋转、缩放、支点。
 * 单位和正负号两个版本一样：旋转是弧度，x、y 两轴相对 Blockbench 取反；位移是像素。
 */
public interface CoreGeoBone {

    String getName();

    CoreGeoBone getParent();

    float getRotX();

    float getRotY();

    float getRotZ();

    float getPosX();

    float getPosY();

    float getPosZ();

    float getScaleX();

    float getScaleY();

    float getScaleZ();

    void setRotX(float xRot);

    void setRotY(float yRot);

    void setRotZ(float zRot);

    default void updateRotation(float xRot, float yRot, float zRot) {
        setRotX(xRot);
        setRotY(yRot);
        setRotZ(zRot);
    }

    void setPosX(float posX);

    void setPosY(float posY);

    void setPosZ(float posZ);

    default void updatePosition(float posX, float posY, float posZ) {
        setPosX(posX);
        setPosY(posY);
        setPosZ(posZ);
    }

    void setScaleX(float scaleX);

    void setScaleY(float scaleY);

    void setScaleZ(float scaleZ);

    default void updateScale(float scaleX, float scaleY, float scaleZ) {
        setScaleX(scaleX);
        setScaleY(scaleY);
        setScaleZ(scaleZ);
    }

    float getPivotX();

    float getPivotY();

    float getPivotZ();

    void setPivotX(float pivotX);

    void setPivotY(float pivotY);

    void setPivotZ(float pivotZ);

    default void updatePivot(float pivotX, float pivotY, float pivotZ) {
        setPivotX(pivotX);
        setPivotY(pivotY);
        setPivotZ(pivotZ);
    }

    boolean isHidden();

    void setHidden(boolean hidden);

    boolean isHidingChildren();

    void setChildrenHidden(boolean hideChildren);
}
