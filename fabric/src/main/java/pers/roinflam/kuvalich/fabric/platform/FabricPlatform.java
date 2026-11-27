package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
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
import pers.roinflam.kuvalich.fabric.event.logic.FabricCrit;
import pers.roinflam.kuvalich.platform.Platform;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.Supplier;

public final class FabricPlatform implements Platform {

    // 调用方传的是 Forge 上的模组 id，Fabric 上叫法不同的在这里换
    private static final Map<String, String> FABRIC_MOD_IDS = Map.of(
            "cloth_config", "cloth-config");

    private static volatile MinecraftServer server;
    private static boolean lifecycleHooked;

    private boolean taskTickerHooked;

    /** 入口里调一次，开始记当前的服务端。 */
    public static synchronized void trackServerLifecycle() {
        if (lifecycleHooked) {
            return;
        }
        lifecycleHooked = true;
        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            if (server == s) {
                server = null;
            }
        });
    }

    @Override
    public boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public boolean isDevEnv() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(FABRIC_MOD_IDS.getOrDefault(modId, modId));
    }

    @Override
    public boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer;
    }

    @Override
    public MinecraftServer currentServer() {
        return server;
    }

    @Override
    public float criticalHit(Player player, Entity target, boolean vanillaCritical, float damageModifier) {
        return FabricCrit.criticalHit(player, target, vanillaCritical, damageModifier);
    }

    @Override
    public SpawnGroupData finalizeSpawn(Mob mob, ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, SpawnGroupData spawnData,
                                        CompoundTag spawnTag) {
        return mob.finalizeSpawn(level, difficulty, spawnType, spawnData, spawnTag);
    }

    // 这里能当场取：Fabric 的注册是声明时就做完的，调到这一步时几个声音已经注册好了
    @Override
    public SoundType soundType(float volume, float pitch, Supplier<SoundEvent> breakSound, Supplier<SoundEvent> stepSound,
                               Supplier<SoundEvent> placeSound, Supplier<SoundEvent> hitSound,
                               Supplier<SoundEvent> fallSound) {
        return new SoundType(volume, pitch, breakSound.get(), stepSound.get(), placeSound.get(), hitSound.get(),
                fallSound.get());
    }

    /**
     * 第一次排任务时才挂，挂在开头那一段的末尾：入口登记的服务端 tick 开头处理器都排在它前面，
     * 和 Forge 上排在构造期监听之后一样。别处不要再调延时任务的 tick，否则一 tick 跑两轮。
     */
    @Override
    public synchronized void hookTaskTicker(Runnable tickStart) {
        if (taskTickerHooked) {
            throw new IllegalStateException("延时任务已经接上服务端 tick 了");
        }
        taskTickerHooked = true;
        ServerTickEvents.START_SERVER_TICK.register(s -> tickStart.run());
    }

    // 只认原版的有序合成；别的模组自己实现的有序配方在 Fabric 上没有统一的接口可认，按 3×3 摆
    @Override
    public RecipeGrid shapedGrid(Recipe<?> recipe) {
        return recipe instanceof ShapedRecipe shaped
                ? new RecipeGrid(shaped.getWidth(), shaped.getHeight())
                : null;
    }
}
