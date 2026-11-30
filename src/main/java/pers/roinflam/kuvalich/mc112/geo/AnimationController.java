package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * 1.20.1 GeckoLib 4 {@code AnimationController} 的同名替身，建在 GeckoLib 3 的控制器上。
 * <p>
 * 判定函数收到的是 {@link AnimationState}；{@link #setAnimation(RawAnimation)} 换片的判断照 4 的写法
 * （片段相同且没要求重载就不动），要换时才拼 {@link AnimationBuilder} 交给 3。
 * </p>
 */
public class AnimationController<T extends GeoAnimatable> extends software.bernie.geckolib3.core.controller.AnimationController<T> {

    @Nullable
    private Function<T, Double> speedHandler;
    @Nullable
    private RawAnimation currentRawAnimation;

    public AnimationController(T animatable, AnimationStateHandler<T> handler) {
        this(animatable, "base_controller", 0, handler);
    }

    public AnimationController(T animatable, String name, AnimationStateHandler<T> handler) {
        this(animatable, name, 0, handler);
    }

    public AnimationController(T animatable, String name, int transitionTickTime, AnimationStateHandler<T> handler) {
        super(animatable, name, transitionTickTime, event -> handler.handle(AnimationState.of(event)));
    }

    public AnimationController<T> transitionLength(int ticks) {
        this.transitionLengthTicks = ticks;
        return this;
    }

    /** 每次推进时间前问一次速度（1.20.1 同样是乘在从片段开头算起的时间上）。 */
    public AnimationController<T> setAnimationSpeedHandler(Function<T, Double> speedModFunction) {
        this.speedHandler = speedModFunction;
        return this;
    }

    public void forceAnimationReset() {
        markNeedsReload();
    }

    public void stop() {
        this.animationState = software.bernie.geckolib3.core.AnimationState.Stopped;
    }

    @Nullable
    public RawAnimation getCurrentRawAnimation() {
        return this.currentRawAnimation;
    }

    public boolean hasAnimationFinished() {
        return this.animationState == software.bernie.geckolib3.core.AnimationState.Stopped;
    }

    public void setAnimation(@Nullable RawAnimation rawAnimation) {
        if (rawAnimation == null || rawAnimation.getAnimationStages().isEmpty()) {
            stop();
            return;
        }
        if (!this.needsAnimationReload && rawAnimation.equals(this.currentRawAnimation)) {
            return;
        }
        IAnimatableModel<?> model = this.animatable.getAnimatableInstanceCache().model();
        AnimationBuilder builder = model == null ? null : rawAnimation.toBuilder(model, this.animatable);
        if (builder == null) {
            stop();
            return;
        }
        // 3 自己按队列内容判断要不要换；这里已经判过了，强制它换
        markNeedsReload();
        super.setAnimation(builder);
        this.currentRawAnimation = rawAnimation;
    }

    @Override
    protected double adjustTick(double tick) {
        if (this.speedHandler != null) {
            this.animationSpeed = this.speedHandler.apply(this.animatable);
        }
        return super.adjustTick(tick);
    }

    @FunctionalInterface
    public interface AnimationStateHandler<A extends GeoAnimatable> {
        PlayState handle(AnimationState<A> state);
    }

    /**
     * 1.20.1 {@code AnimationController.State} 的写法：{@code c.getAnimationState() == AnimationController.State.STOPPED}
     * 照写就行。1.12.2：{@code getAnimationState()} 是 GeckoLib 3 的枚举，没有 PAUSED。
     */
    public static final class State {
        public static final software.bernie.geckolib3.core.AnimationState RUNNING = software.bernie.geckolib3.core.AnimationState.Running;
        public static final software.bernie.geckolib3.core.AnimationState TRANSITIONING = software.bernie.geckolib3.core.AnimationState.Transitioning;
        public static final software.bernie.geckolib3.core.AnimationState STOPPED = software.bernie.geckolib3.core.AnimationState.Stopped;

        private State() {
        }
    }
}
