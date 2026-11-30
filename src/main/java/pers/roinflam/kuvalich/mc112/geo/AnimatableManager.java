package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.manager.AnimationData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.20.1 GeckoLib 4 {@code AnimatableManager}：一个实例（一只实体、一种物品堆）的控制器和计时。
 * 底下是 GeckoLib 3 的 {@link AnimationData}，3 的动画处理直接拿它。
 */
public class AnimatableManager<T extends GeoAnimatable> {

    private final OrderedAnimationData data = new OrderedAnimationData();
    private final Map<DataTicket<?>, Object> extraData = new HashMap<>();
    private double lastUpdateTime;
    private boolean isFirstTick = true;
    private double firstTickTime = -1;

    public AnimatableManager(GeoAnimatable animatable) {
        this.data.setResetSpeedInTicks(animatable.getBoneResetTime());
        animatable.registerControllers(new ControllerRegistrar(this.data));
    }

    public AnimationData data() {
        return this.data;
    }

    /** 按登记先后排；后登记的控制器盖住前面的同一根骨骼。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, AnimationController<T>> getAnimationControllers() {
        return (Map) this.data.getAnimationControllers();
    }

    public void addController(AnimationController<?> controller) {
        this.data.addAnimationController(controller);
    }

    public void removeController(String name) {
        this.data.getAnimationControllers().remove(name);
    }

    public void clearSnapshotCache() {
        this.data.clearSnapshotCache();
    }

    public double getLastUpdateTime() {
        return this.lastUpdateTime;
    }

    public void updatedAt(double updateTime) {
        this.lastUpdateTime = updateTime;
    }

    public double getFirstTickTime() {
        return this.firstTickTime;
    }

    public void startedAt(double time) {
        this.firstTickTime = time;
    }

    public boolean isFirstTick() {
        return this.isFirstTick;
    }

    public void finishFirstTick() {
        this.isFirstTick = false;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public <D> D getData(DataTicket<D> dataTicket) {
        return (D) this.extraData.get(dataTicket);
    }

    public <D> void setData(DataTicket<D> dataTicket, D data) {
        this.extraData.put(dataTicket, data);
    }

    /** 1.20.1 {@code AnimatableManager.ControllerRegistrar}：登记控制器。 */
    public static final class ControllerRegistrar {
        private final AnimationData data;

        ControllerRegistrar(AnimationData data) {
            this.data = data;
        }

        public ControllerRegistrar add(AnimationController<?> controller) {
            this.data.addAnimationController(controller);
            return this;
        }

        public ControllerRegistrar add(AnimationController<?>... controllers) {
            for (AnimationController<?> controller : controllers) {
                this.data.addAnimationController(controller);
            }
            return this;
        }

        public ControllerRegistrar remove(String name) {
            this.data.getAnimationControllers().remove(name);
            return this;
        }
    }

    /**
     * GeckoLib 3 的控制器表是普通 HashMap，处理顺序按名字的哈希走；4 是按登记先后。
     * 本模组靠先后决定谁盖住谁（说话盖走路、出手盖说话），这里换成有序表。
     */
    @SuppressWarnings("rawtypes")
    static final class OrderedAnimationData extends AnimationData {
        private final LinkedHashMap<String, software.bernie.geckolib3.core.controller.AnimationController> controllers = new LinkedHashMap<>();

        @Override
        public software.bernie.geckolib3.core.controller.AnimationController addAnimationController(
                software.bernie.geckolib3.core.controller.AnimationController value) {
            return this.controllers.put(value.getName(), value);
        }

        @Override
        public HashMap<String, software.bernie.geckolib3.core.controller.AnimationController> getAnimationControllers() {
            return this.controllers;
        }
    }
}
