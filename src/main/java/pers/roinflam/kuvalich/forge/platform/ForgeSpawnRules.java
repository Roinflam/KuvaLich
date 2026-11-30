package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntitySpawnPlacementRegistry;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import pers.roinflam.kuvalich.platform.SpawnRuleSink;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = "kuvalich")
public final class ForgeSpawnRules {

    private static final Map<Class<?>, SpawnRuleSink.SpawnCheck<?>> CHECKS = new ConcurrentHashMap<>();

    private ForgeSpawnRules() {
    }

    public static SpawnRuleSink sink() {
        return new SpawnRuleSink() {
            @Override
            public <T extends EntityLiving> void register(Class<T> type, EntityLiving.SpawnPlacementType placement,
                                                          SpawnCheck<T> check) {
                EntitySpawnPlacementRegistry.setPlacementType(type, placement);
                CHECKS.put(type, check);
            }
        };
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCheckSpawn(LivingSpawnEvent.CheckSpawn event) {
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        SpawnRuleSink.SpawnCheck<?> check = CHECKS.get(mob.getClass());
        if (check != null && !test(check, mob, event)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends EntityLiving> boolean test(SpawnRuleSink.SpawnCheck<T> check, EntityLiving mob,
                                                         LivingSpawnEvent.CheckSpawn event) {
        BlockPos pos = new BlockPos(event.getX(), event.getY(), event.getZ());
        return check.test((T) mob, event.getWorld(), pos, event.isSpawner());
    }
}
