package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.util.math.Vec3d;

import javax.annotation.Nullable;

// 1.20.1 里它是 RandomStrollGoal 的子类，按 instanceof RandomStrollGoal 删目标时会一起删掉，所以不直接继承
// EntityAIWanderAvoidWater，选点照它（也就是 1.20.1 的写法）写一遍
public class WaterAvoidingRandomStrollGoal extends RandomStrollGoal {

    public static final float PROBABILITY = 0.001F;
    protected final float probability;

    public WaterAvoidingRandomStrollGoal(EntityCreature mob, double speedModifier) {
        this(mob, speedModifier, PROBABILITY);
    }

    public WaterAvoidingRandomStrollGoal(EntityCreature mob, double speedModifier, float probability) {
        super(mob, speedModifier);
        this.probability = probability;
    }

    @Nullable
    @Override
    protected Vec3d getPosition() {
        if (this.entity.isInWater()) {
            Vec3d pos = RandomPositionGenerator.getLandPos(this.entity, 15, 7);
            return pos == null ? super.getPosition() : pos;
        }
        return this.entity.getRNG().nextFloat() >= this.probability
                ? RandomPositionGenerator.getLandPos(this.entity, 10, 7) : super.getPosition();
    }
}
