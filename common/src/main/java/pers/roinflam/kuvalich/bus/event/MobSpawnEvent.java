package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

/** Forge：MobSpawnEvent；NeoForge 1.21.1：MobSpawnEvent。 */
public abstract class MobSpawnEvent extends EntityEvent {

    private final ServerLevelAccessor level;
    private final double x;
    private final double y;
    private final double z;

    protected MobSpawnEvent(Mob mob, ServerLevelAccessor level, double x, double y, double z) {
        super(mob);
        this.level = level;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public Mob getEntity() {
        return (Mob) super.getEntity();
    }

    public ServerLevelAccessor getLevel() {
        return level;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    /**
     * Forge：MobSpawnEvent.PositionCheck；NeoForge 1.21.1：MobSpawnEvent.PositionCheck。
     * Forge 的结果是通用的 {@code Event.Result}（ALLOW / DEFAULT / DENY），这里照 NeoForge 用自己的 {@link Result}。
     */
    public static class PositionCheck extends MobSpawnEvent {

        private final MobSpawnType spawnType;
        @Nullable
        private final BaseSpawner spawner;
        private Result result = Result.DEFAULT;

        public PositionCheck(Mob mob, ServerLevelAccessor level, MobSpawnType spawnType, @Nullable BaseSpawner spawner) {
            super(mob, level, mob.getX(), mob.getY(), mob.getZ());
            this.spawnType = spawnType;
            this.spawner = spawner;
        }

        public MobSpawnType getSpawnType() {
            return spawnType;
        }

        @Nullable
        public BaseSpawner getSpawner() {
            return spawner;
        }

        public Result getResult() {
            return result;
        }

        public void setResult(Result result) {
            this.result = result;
        }

        /** SUCCEED 不管落点规则直接算过，FAIL 直接算不过，DEFAULT 照原版判。 */
        public enum Result {
            SUCCEED,
            DEFAULT,
            FAIL
        }
    }
}
