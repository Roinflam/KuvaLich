package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.EntityLiving;
import pers.roinflam.kuvalich.mc112.entity.MobSpawnType;
import net.minecraft.tileentity.MobSpawnerBaseLogic;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;

/** Forge：MobSpawnEvent；NeoForge 1.21.1：MobSpawnEvent。 */
public abstract class MobSpawnEvent extends EntityEvent {

    private final WorldServer level;
    private final double x;
    private final double y;
    private final double z;

    protected MobSpawnEvent(EntityLiving mob, WorldServer level, double x, double y, double z) {
        super(mob);
        this.level = level;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public EntityLiving getEntity() {
        return (EntityLiving) super.getEntity();
    }

    public WorldServer getLevel() {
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
        private final MobSpawnerBaseLogic spawner;
        private Result result = Result.DEFAULT;

        public PositionCheck(EntityLiving mob, WorldServer level, MobSpawnType spawnType, @Nullable MobSpawnerBaseLogic spawner) {
            super(mob, level, mob.posX, mob.posY, mob.posZ);
            this.spawnType = spawnType;
            this.spawner = spawner;
        }

        public MobSpawnType getSpawnType() {
            return spawnType;
        }

        @Nullable
        public MobSpawnerBaseLogic getSpawner() {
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
