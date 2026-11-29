package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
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
    public boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer;
    }

    @Override
    @Nullable
    public MinecraftServer currentServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    // 1.20.1 不算暴击时返回 1；NeoForge 的倍率只在 isCriticalHit 为真时才乘
    @Override
    public float criticalHit(Player player, Entity target, boolean vanillaCritical, float damageModifier) {
        CriticalHitEvent hit = CommonHooks.fireCriticalHit(player, target, vanillaCritical, damageModifier);
        return hit.isCriticalHit() ? hit.getDamageMultiplier() : 1.0F;
    }

    // 1.21.1 的 finalizeSpawn 没有 CompoundTag 参数了，spawnTag 不再往下传
    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(Mob mob, ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag spawnTag) {
        return EventHooks.finalizeMobSpawn(mob, level, difficulty, spawnType, spawnData);
    }

    @Override
    public SoundType soundType(float volume, float pitch, Supplier<SoundEvent> breakSound, Supplier<SoundEvent> stepSound,
                               Supplier<SoundEvent> placeSound, Supplier<SoundEvent> hitSound,
                               Supplier<SoundEvent> fallSound) {
        return new DeferredSoundType(volume, pitch, breakSound, stepSound, placeSound, hitSound, fallSound);
    }

    @Override
    public synchronized void hookTaskTicker(Runnable tickStart) {
        if (taskTicker != null) {
            throw new IllegalStateException("延时任务已经接上服务端 tick 了");
        }
        taskTicker = new TaskTickerHook(tickStart);
        NeoForge.EVENT_BUS.register(taskTicker);
    }

    // NeoForge 1.21.1 没有 IShapedRecipe 了，只认得原版的有序合成
    @Override
    @Nullable
    public RecipeGrid shapedGrid(Recipe<?> recipe) {
        return recipe instanceof ShapedRecipe shaped
                ? new RecipeGrid(shaped.getWidth(), shaped.getHeight())
                : null;
    }
}
