package pers.roinflam.kuvalich.platform;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 登记实体的刷怪落点规则。
 * 1.12.2：落点类型进 EntitySpawnPlacementRegistry；条件挂在刷怪检查事件上，只有自然生成、区块生成和刷怪笼会问，
 * 刷怪蛋、命令、发射器根本不检查。条件返回 false 就拦下，返回 true 还要过实体自己的 getCanSpawnHere（原版亮度、难度）。
 */
public interface SpawnRuleSink {

    <T extends EntityLiving> void register(Class<T> type, EntityLiving.SpawnPlacementType placement, SpawnCheck<T> check);

    @FunctionalInterface
    interface SpawnCheck<T extends EntityLiving> {
        boolean test(T mob, World world, BlockPos pos, boolean fromSpawner);
    }
}
