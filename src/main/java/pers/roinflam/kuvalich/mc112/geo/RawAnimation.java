package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 1.20.1 GeckoLib 4 {@code RawAnimation} 的同名替身：只记片段名和循环方式，两端都能建；
 * 真正交给 GeckoLib 3 的 {@link AnimationBuilder} 由控制器在客户端换片时才拼。
 */
public final class RawAnimation {

    /** 定格段的后缀，资源脚本给每段 hold_on_last_frame 的片段补一段只有末帧、循环的 {@code <名>_hold}。 */
    public static final String HOLD_SUFFIX = "_hold";

    private final List<Stage> stages = new ArrayList<>();
    private final List<Stage> view = Collections.unmodifiableList(stages);

    private RawAnimation() {
    }

    public static RawAnimation begin() {
        return new RawAnimation();
    }

    /** 播一遍，循环方式照动画文件里写的。 */
    public RawAnimation thenPlay(String animationName) {
        return then(animationName, LoopType.DEFAULT);
    }

    public RawAnimation thenLoop(String animationName) {
        return then(animationName, LoopType.LOOP);
    }

    public RawAnimation thenPlayAndHold(String animationName) {
        return then(animationName, LoopType.HOLD_ON_LAST_FRAME);
    }

    public RawAnimation thenPlayXTimes(String animationName, int times) {
        for (int i = 0; i < times; i++) {
            then(animationName, i == times - 1 ? LoopType.DEFAULT : LoopType.PLAY_ONCE);
        }
        return this;
    }

    public RawAnimation then(String animationName, LoopType loopType) {
        this.stages.add(new Stage(animationName, loopType));
        return this;
    }

    public List<Stage> getAnimationStages() {
        return this.view;
    }

    public int getStageCount() {
        return this.stages.size();
    }

    /**
     * 拼成 GeckoLib 3 的播放队列。要停在末帧的片段（显式 {@code thenPlayAndHold}，或文件里是 hold_on_last_frame、
     * 补过定格段的 {@code thenPlay}）后面接上定格段循环：3.0.31 播一次就回默认姿态，不接会弹回去。
     *
     * @return 有哪段在模型的动画文件里找不到时返回 null（1.20.1 这时停掉控制器）
     */
    @Nullable
    AnimationBuilder toBuilder(IAnimatableModel<?> model, IAnimatable animatable) {
        AnimationBuilder builder = new AnimationBuilder();
        for (Stage stage : this.stages) {
            if (model.getAnimation(stage.animationName, animatable) == null) {
                return null;
            }
            boolean holdSegment = (stage.loopType == LoopType.HOLD_ON_LAST_FRAME || stage.loopType == LoopType.DEFAULT)
                    && model.getAnimation(stage.holdName, animatable) != null;
            if (holdSegment) {
                builder.addAnimation(stage.animationName, ILoopType.EDefaultLoopTypes.PLAY_ONCE);
                builder.addAnimation(stage.holdName, ILoopType.EDefaultLoopTypes.LOOP);
                continue;
            }
            switch (stage.loopType) {
                case LOOP:
                    builder.addAnimation(stage.animationName, ILoopType.EDefaultLoopTypes.LOOP);
                    break;
                case PLAY_ONCE:
                    builder.addAnimation(stage.animationName, ILoopType.EDefaultLoopTypes.PLAY_ONCE);
                    break;
                case HOLD_ON_LAST_FRAME:
                    // 没补定格段的照 3.0.31 自己的处理，播完回默认姿态
                    builder.addAnimation(stage.animationName, ILoopType.EDefaultLoopTypes.HOLD_ON_LAST_FRAME);
                    break;
                default:
                    // 循环方式留空：GeckoLib 3 用文件里读到的
                    builder.addAnimation(stage.animationName);
                    break;
            }
        }
        return builder;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof RawAnimation)) {
            return false;
        }
        return this.stages.equals(((RawAnimation) obj).stages);
    }

    @Override
    public int hashCode() {
        return this.stages.hashCode();
    }

    @Override
    public String toString() {
        return "RawAnimation" + this.stages;
    }

    /** 1.20.1 {@code Animation.LoopType} 里的四种。 */
    public enum LoopType {
        DEFAULT,
        PLAY_ONCE,
        HOLD_ON_LAST_FRAME,
        LOOP
    }

    public static final class Stage {
        private final String animationName;
        private final LoopType loopType;
        private final String holdName;

        Stage(String animationName, LoopType loopType) {
            this.animationName = Objects.requireNonNull(animationName, "animationName");
            this.loopType = loopType;
            this.holdName = animationName + HOLD_SUFFIX;
        }

        public String animationName() {
            return this.animationName;
        }

        public LoopType loopType() {
            return this.loopType;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Stage)) {
                return false;
            }
            Stage other = (Stage) obj;
            return this.loopType == other.loopType && this.animationName.equals(other.animationName);
        }

        @Override
        public int hashCode() {
            return 31 * this.animationName.hashCode() + this.loopType.hashCode();
        }

        @Override
        public String toString() {
            return this.animationName + "/" + this.loopType;
        }
    }
}
