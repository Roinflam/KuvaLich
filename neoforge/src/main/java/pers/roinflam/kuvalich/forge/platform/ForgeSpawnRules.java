package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import pers.roinflam.kuvalich.platform.SpawnRuleSink;

public final class ForgeSpawnRules {

    private ForgeSpawnRules() {
    }

    /** 本模组的规则一律整条换掉原有的（REPLACE），和改造前一样。 */
    public static SpawnRuleSink sink(SpawnPlacementRegisterEvent event) {
        return new SpawnRuleSink() {
            @Override
            public <T extends Entity> void register(EntityType<T> type, SpawnPlacements.Type placement,
                                                    Heightmap.Types heightmap,
                                                    SpawnPlacements.SpawnPredicate<T> predicate) {
                event.register(type, placement, heightmap, predicate, SpawnPlacementRegisterEvent.Operation.REPLACE);
            }
        };
    }
}
