package pers.roinflam.kuvalich.mixin.logic.spawn;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 原版的登记方法是 private，Fabric API 没放开；同一种实体登记第二次会抛异常
@Mixin(SpawnPlacements.class)
public interface SpawnPlacementsInvoker {

    @Invoker("register")
    static <T extends Mob> void kuvalich$register(EntityType<T> type, SpawnPlacementType placement,
                                                 Heightmap.Types heightmap,
                                                 SpawnPlacements.SpawnPredicate<T> predicate) {
        throw new AssertionError();
    }
}
