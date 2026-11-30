package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.WorldServer;
import net.minecraft.block.SoundType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeSoundType;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.server.ServerLifecycleHooks;
import pers.roinflam.kuvalich.platform.Platform;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.function.Supplier;

public final class ForgePlatform implements Platform {

    private TaskTickerHook taskTicker;

    @Override
    public boolean isClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDevEnv() {
        return !FMLEnvironment.production;
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isFakePlayer(EntityPlayer player) {
        return player instanceof FakePlayer;
    }

    @Override
    @Nullable
    public MinecraftServer currentServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    @Override
    public float criticalHit(EntityPlayer player, Entity target, boolean vanillaCritical, float damageModifier) {
        CriticalHitEvent hit = ForgeHooks.getCriticalHit(player, target, vanillaCritical, damageModifier);
        return hit == null ? 1.0F : hit.getDamageModifier();
    }

    @Override
    @Nullable
    public IEntityLivingData finalizeSpawn(EntityLiving mob, WorldServer level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable IEntityLivingData spawnData,
                                        @Nullable NBTTagCompound spawnTag) {
        return ForgeEventFactory.onFinalizeSpawn(mob, level, difficulty, spawnType, spawnData, spawnTag);
    }

    @Override
    public SoundType soundType(float volume, float pitch, Supplier<SoundEvent> breakSound, Supplier<SoundEvent> stepSound,
                               Supplier<SoundEvent> placeSound, Supplier<SoundEvent> hitSound,
                               Supplier<SoundEvent> fallSound) {
        return new ForgeSoundType(volume, pitch, breakSound, stepSound, placeSound, hitSound, fallSound);
    }

    @Override
    public synchronized void hookTaskTicker(Runnable tickStart) {
        if (taskTicker != null) {
            throw new IllegalStateException("延时任务已经接上服务端 tick 了");
        }
        taskTicker = new TaskTickerHook(tickStart);
        MinecraftForge.EVENT_BUS.register(taskTicker);
    }

    @Override
    @Nullable
    public RecipeGrid shapedGrid(IRecipe<?> recipe) {
        // 认 Forge 的接口而不是原版 ShapedRecipe：别的模组的有序合成只实现这个接口
        return recipe instanceof IShapedRecipe<?> shaped
                ? new RecipeGrid(shaped.getRecipeWidth(), shaped.getRecipeHeight())
                : null;
    }
}
