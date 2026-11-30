package pers.roinflam.kuvalich.mc112.util;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

// 1.12.2 没有「实体离开世界」事件。给每个世界挂一个 IWorldEventListener，
// 实体被移除（死亡、卸区块、换维度）时回调；世界卸载时把还在里面的实体也回调一遍。
@Mod.EventBusSubscriber(modid = "kuvalich")
public final class EntityLeaveTracker implements IWorldEventListener {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");
    private static final EntityLeaveTracker INSTANCE = new EntityLeaveTracker();
    private static final List<Consumer<Entity>> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Set<World> ATTACHED = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());

    private EntityLeaveTracker() {
    }

    public static void addListener(@Nonnull Consumer<Entity> listener) {
        LISTENERS.add(listener);
    }

    private static void dispatch(@Nullable Entity entity) {
        if (entity == null) {
            return;
        }
        for (Consumer<Entity> listener : LISTENERS) {
            try {
                listener.accept(entity);
            } catch (Throwable t) {
                LOGGER.error("实体离开世界的回调出错: " + entity, t);
            }
        }
    }

    private static void attach(@Nonnull World world) {
        synchronized (ATTACHED) {
            if (!ATTACHED.add(world)) {
                return;
            }
        }
        world.addEventListener(INSTANCE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onWorldLoad(@Nonnull WorldEvent.Load event) {
        attach(event.getWorld());
    }

    // 有的世界（别的模组建的临时世界）不发 Load，第一个实体进来时补挂
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityJoinWorld(@Nonnull EntityJoinWorldEvent event) {
        attach(event.getWorld());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWorldUnload(@Nonnull WorldEvent.Unload event) {
        World world = event.getWorld();
        boolean attached;
        synchronized (ATTACHED) {
            attached = ATTACHED.remove(world);
        }
        if (!attached) {
            return;
        }
        for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
            dispatch(entity);
        }
        world.removeEventListener(INSTANCE);
    }

    @Override
    public void onEntityRemoved(@Nonnull Entity entityIn) {
        dispatch(entityIn);
    }

    @Override
    public void onEntityAdded(@Nonnull Entity entityIn) {
    }

    @Override
    public void notifyBlockUpdate(@Nonnull World worldIn, @Nonnull BlockPos pos, @Nonnull IBlockState oldState,
                                  @Nonnull IBlockState newState, int flags) {
    }

    @Override
    public void notifyLightSet(@Nonnull BlockPos pos) {
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
    }

    @Override
    public void playSoundToAllNearExcept(@Nullable EntityPlayer player, @Nonnull SoundEvent soundIn,
                                         @Nonnull SoundCategory category, double x, double y, double z,
                                         float volume, float pitch) {
    }

    @Override
    public void playRecord(@Nonnull SoundEvent soundIn, @Nonnull BlockPos pos) {
    }

    @Override
    public void spawnParticle(int particleID, boolean ignoreRange, double xCoord, double yCoord, double zCoord,
                              double xSpeed, double ySpeed, double zSpeed, @Nonnull int... parameters) {
    }

    @Override
    public void spawnParticle(int id, boolean ignoreRange, boolean minimiseParticleLevel, double x, double y,
                              double z, double xSpeed, double ySpeed, double zSpeed, @Nonnull int... parameters) {
    }

    @Override
    public void broadcastSound(int soundID, @Nonnull BlockPos pos, int data) {
    }

    @Override
    public void playEvent(@Nullable EntityPlayer player, int type, @Nonnull BlockPos blockPosIn, int data) {
    }

    @Override
    public void sendBlockBreakProgress(int breakerId, @Nonnull BlockPos pos, int progress) {
    }
}
