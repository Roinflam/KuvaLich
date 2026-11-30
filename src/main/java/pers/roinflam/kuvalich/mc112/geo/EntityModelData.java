package pers.roinflam.kuvalich.mc112.geo;

/** 1.20.1 GeckoLib 4 的 {@code EntityModelData}（record）：头相对身体的偏转和俯仰，单位度，正负号照 4。 */
public final class EntityModelData {

    private final boolean isSitting;
    private final boolean isChild;
    private final float netHeadYaw;
    private final float headPitch;

    public EntityModelData(boolean isSitting, boolean isChild, float netHeadYaw, float headPitch) {
        this.isSitting = isSitting;
        this.isChild = isChild;
        this.netHeadYaw = netHeadYaw;
        this.headPitch = headPitch;
    }

    public boolean isSitting() {
        return this.isSitting;
    }

    public boolean isChild() {
        return this.isChild;
    }

    public float netHeadYaw() {
        return this.netHeadYaw;
    }

    public float headPitch() {
        return this.headPitch;
    }
}
