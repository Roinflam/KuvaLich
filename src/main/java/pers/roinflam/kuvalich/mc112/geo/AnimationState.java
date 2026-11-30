package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 1.20.1 GeckoLib 4 {@code AnimationState} 的同名替身。本身就是 GeckoLib 3 的 {@link AnimationEvent}，
 * 渲染器建一个、整轮动画处理里各控制器共用；附加数据按 {@link DataTicket} 存取。
 */
public class AnimationState<T extends GeoAnimatable> extends AnimationEvent<T> {

    private final Map<DataTicket<?>, Object> data = new HashMap<>();

    public AnimationState(T animatable, float limbSwing, float limbSwingAmount, float partialTick, boolean isMoving) {
        super(animatable, limbSwing, limbSwingAmount, partialTick, isMoving, new ArrayList<>());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static <A extends GeoAnimatable> AnimationState<A> of(AnimationEvent<A> event) {
        if (event instanceof AnimationState) {
            return (AnimationState<A>) event;
        }
        // GeckoLib 3 自己建的事件（本模组的渲染器不会走到这里）
        AnimationState<A> state = new AnimationState<>(event.getAnimatable(), event.getLimbSwing(),
                event.getLimbSwingAmount(), event.getPartialTick(), event.isMoving());
        state.animationTick = event.animationTick;
        state.setController(event.getController());
        return state;
    }

    @Override
    @SuppressWarnings("unchecked")
    public AnimationController<T> getController() {
        return (AnimationController<T>) super.getController();
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public <D> D getData(DataTicket<D> dataTicket) {
        return (D) this.data.get(dataTicket);
    }

    public <D> void setData(DataTicket<D> dataTicket, D value) {
        this.data.put(dataTicket, value);
    }

    public PlayState setAndContinue(RawAnimation animation) {
        getController().setAnimation(animation);
        return PlayState.CONTINUE;
    }

    public void setAnimation(RawAnimation animation) {
        getController().setAnimation(animation);
    }

    public boolean isCurrentAnimation(RawAnimation animation) {
        return Objects.equals(getController().getCurrentRawAnimation(), animation);
    }

    /** 定格段算作它前面那段（1.20.1 没有定格段，停在末帧时报的还是原段名）。 */
    public boolean isCurrentAnimationStage(String name) {
        if (getController().getCurrentAnimation() == null) {
            return false;
        }
        String current = getController().getCurrentAnimation().animationName;
        return current.equals(name) || current.equals(name + RawAnimation.HOLD_SUFFIX);
    }

    public void resetCurrentAnimation() {
        getController().forceAnimationReset();
    }
}
