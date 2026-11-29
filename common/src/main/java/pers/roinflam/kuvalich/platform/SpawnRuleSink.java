package pers.roinflam.kuvalich.platform;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 登记实体的刷怪落点规则。由平台入口在各自的时机造好交给 common：NeoForge 是刷怪规则登记事件（同一实体已有规则时整条换掉），
 * Fabric 直接调原版的登记（每种实体只能登记一次）。
 */
public interface SpawnRuleSink {

    <T extends Entity> void register(EntityType<T> type, SpawnPlacementType placement, Heightmap.Types heightmap,
                                     SpawnPlacements.SpawnPredicate<T> predicate);
}
