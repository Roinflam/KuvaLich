package pers.roinflam.kuvalich.mc112.geo.client;

import pers.roinflam.kuvalich.mc112.geo.CoreGeoBone;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.core.snapshot.BoneSnapshot;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 1.20.1 GeckoLib 4 {@code GeoBone}。包着 GeckoLib 3 的骨骼：动画写的位移、旋转、缩放、隐藏都落在底下那根上，
 * 这里只是换成 4 的方法名；立方体在烘焙时拷成 4 的写法。
 */
public final class GeoBone implements CoreGeoBone, IBone {

    private final software.bernie.geckolib3.geo.render.built.GeoBone raw;
    @Nullable
    private final GeoBone parent;
    private final List<GeoBone> children = new ArrayList<>();
    private final List<GeoCube> cubes = new ArrayList<>();

    GeoBone(software.bernie.geckolib3.geo.render.built.GeoBone raw, @Nullable GeoBone parent) {
        this.raw = raw;
        this.parent = parent;
        for (software.bernie.geckolib3.geo.render.built.GeoCube cube : raw.childCubes) {
            this.cubes.add(GeoCube.of(cube));
        }
    }

    void addChild(GeoBone child) {
        this.children.add(child);
    }

    /** GeckoLib 3 那根骨骼。 */
    public software.bernie.geckolib3.geo.render.built.GeoBone raw() {
        return this.raw;
    }

    @Override
    public String getName() {
        return this.raw.name;
    }

    @Override
    @Nullable
    public GeoBone getParent() {
        return this.parent;
    }

    public List<GeoBone> getChildBones() {
        return Collections.unmodifiableList(this.children);
    }

    /** 和 4 一样可以原地换立方体（玄骸板甲烘焙后收圆角）。 */
    public List<GeoCube> getCubes() {
        return this.cubes;
    }

    @Override
    public float getRotX() {
        return this.raw.getRotationX();
    }

    @Override
    public float getRotY() {
        return this.raw.getRotationY();
    }

    @Override
    public float getRotZ() {
        return this.raw.getRotationZ();
    }

    @Override
    public float getPosX() {
        return this.raw.getPositionX();
    }

    @Override
    public float getPosY() {
        return this.raw.getPositionY();
    }

    @Override
    public float getPosZ() {
        return this.raw.getPositionZ();
    }

    @Override
    public float getScaleX() {
        return this.raw.getScaleX();
    }

    @Override
    public float getScaleY() {
        return this.raw.getScaleY();
    }

    @Override
    public float getScaleZ() {
        return this.raw.getScaleZ();
    }

    @Override
    public void setRotX(float xRot) {
        this.raw.setRotationX(xRot);
    }

    @Override
    public void setRotY(float yRot) {
        this.raw.setRotationY(yRot);
    }

    @Override
    public void setRotZ(float zRot) {
        this.raw.setRotationZ(zRot);
    }

    @Override
    public void setPosX(float posX) {
        this.raw.setPositionX(posX);
    }

    @Override
    public void setPosY(float posY) {
        this.raw.setPositionY(posY);
    }

    @Override
    public void setPosZ(float posZ) {
        this.raw.setPositionZ(posZ);
    }

    @Override
    public void setScaleX(float scaleX) {
        this.raw.setScaleX(scaleX);
    }

    @Override
    public void setScaleY(float scaleY) {
        this.raw.setScaleY(scaleY);
    }

    @Override
    public void setScaleZ(float scaleZ) {
        this.raw.setScaleZ(scaleZ);
    }

    @Override
    public float getPivotX() {
        return this.raw.getPivotX();
    }

    @Override
    public float getPivotY() {
        return this.raw.getPivotY();
    }

    @Override
    public float getPivotZ() {
        return this.raw.getPivotZ();
    }

    @Override
    public void setPivotX(float pivotX) {
        this.raw.setPivotX(pivotX);
    }

    @Override
    public void setPivotY(float pivotY) {
        this.raw.setPivotY(pivotY);
    }

    @Override
    public void setPivotZ(float pivotZ) {
        this.raw.setPivotZ(pivotZ);
    }

    @Override
    public boolean isHidden() {
        return this.raw.isHidden();
    }

    @Override
    public void setHidden(boolean hidden) {
        this.raw.setHidden(hidden);
    }

    @Override
    public boolean isHidingChildren() {
        return this.raw.childBonesAreHiddenToo();
    }

    @Override
    public void setChildrenHidden(boolean hideChildren) {
        this.raw.hideChildBonesToo = hideChildren;
    }

    // ---- GeckoLib 3 的骨骼接口，原样转给底下那根 ----

    @Override
    public float getRotationX() {
        return this.raw.getRotationX();
    }

    @Override
    public float getRotationY() {
        return this.raw.getRotationY();
    }

    @Override
    public float getRotationZ() {
        return this.raw.getRotationZ();
    }

    @Override
    public float getPositionX() {
        return this.raw.getPositionX();
    }

    @Override
    public float getPositionY() {
        return this.raw.getPositionY();
    }

    @Override
    public float getPositionZ() {
        return this.raw.getPositionZ();
    }

    @Override
    public void setRotationX(float value) {
        this.raw.setRotationX(value);
    }

    @Override
    public void setRotationY(float value) {
        this.raw.setRotationY(value);
    }

    @Override
    public void setRotationZ(float value) {
        this.raw.setRotationZ(value);
    }

    @Override
    public void setPositionX(float value) {
        this.raw.setPositionX(value);
    }

    @Override
    public void setPositionY(float value) {
        this.raw.setPositionY(value);
    }

    @Override
    public void setPositionZ(float value) {
        this.raw.setPositionZ(value);
    }

    @Override
    public boolean cubesAreHidden() {
        return this.raw.cubesAreHidden();
    }

    @Override
    public boolean childBonesAreHiddenToo() {
        return this.raw.childBonesAreHiddenToo();
    }

    @Override
    public void setCubesHidden(boolean hidden) {
        this.raw.setCubesHidden(hidden);
    }

    @Override
    public void setHidden(boolean selfHidden, boolean skipChildRendering) {
        this.raw.setHidden(selfHidden, skipChildRendering);
    }

    @Override
    public void setModelRendererName(String modelRendererName) {
        this.raw.setModelRendererName(modelRendererName);
    }

    @Override
    public void saveInitialSnapshot() {
        this.raw.saveInitialSnapshot();
    }

    @Override
    public BoneSnapshot getInitialSnapshot() {
        return this.raw.getInitialSnapshot();
    }

    @Override
    public String toString() {
        return "GeoBone[" + getName() + "]";
    }
}
