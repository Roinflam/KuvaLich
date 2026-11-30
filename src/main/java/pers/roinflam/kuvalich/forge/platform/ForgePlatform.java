package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.block.SoundType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import pers.roinflam.kuvalich.platform.Platform;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.function.Supplier;

public final class ForgePlatform implements Platform {

    private TaskTickerHook taskTicker;

    @Override
    public boolean isClient() {
        return FMLCommonHandler.instance().getSide().isClient();
    }

    @Override
    public boolean isDevEnv() {
        Object deobf = Launch.blackboard == null ? null : Launch.blackboard.get("fml.deobfuscatedEnvironment");
        return Boolean.TRUE.equals(deobf);
    }

    @Override
    public Path configDir() {
        return Loader.instance().getConfigDir().toPath();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return Loader.isModLoaded(modId);
    }

    @Override
    public boolean isFakePlayer(EntityPlayer player) {
        return player instanceof FakePlayer;
    }

    @Override
    @Nullable
    public MinecraftServer currentServer() {
        return FMLCommonHandler.instance().getMinecraftServerInstance();
    }

    @Override
    public float criticalHit(EntityPlayer player, Entity target, boolean vanillaCritical, float damageModifier) {
        CriticalHitEvent hit = ForgeHooks.getCriticalHit(player, target, vanillaCritical, damageModifier);
        return hit == null ? 1.0F : hit.getDamageModifier();
    }

    // 1.12.2 原版刷怪的顺序：先发 SpecialSpawn，没人接手才走 onInitialSpawn
    @Override
    @Nullable
    public IEntityLivingData finalizeSpawn(EntityLiving mob, WorldServer level, DifficultyInstance difficulty,
                                        @Nullable IEntityLivingData spawnData) {
        if (ForgeEventFactory.doSpecialSpawn(mob, level, (float) mob.posX, (float) mob.posY, (float) mob.posZ)) {
            return spawnData;
        }
        return mob.onInitialSpawn(difficulty, spawnData);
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
        MinecraftForge.EVENT_BUS.register(taskTicker);
    }

    // 认 Forge 的接口而不是原版 ShapedRecipes：别的模组的有序合成只实现这个接口
    @Override
    @Nullable
    public RecipeGrid shapedGrid(IRecipe recipe) {
        if (recipe instanceof IShapedRecipe) {
            IShapedRecipe shaped = (IShapedRecipe) recipe;
            return new RecipeGrid(shaped.getRecipeWidth(), shaped.getRecipeHeight());
        }
        return null;
    }

    // 方块在声音注册之前建，构造时拿不到声音对象，取的时候再问供应器
    private static final class DeferredSoundType extends SoundType {
        private final Supplier<SoundEvent> breakSound;
        private final Supplier<SoundEvent> stepSound;
        private final Supplier<SoundEvent> placeSound;
        private final Supplier<SoundEvent> hitSound;
        private final Supplier<SoundEvent> fallSound;

        DeferredSoundType(float volume, float pitch, Supplier<SoundEvent> breakSound, Supplier<SoundEvent> stepSound,
                          Supplier<SoundEvent> placeSound, Supplier<SoundEvent> hitSound,
                          Supplier<SoundEvent> fallSound) {
            super(volume, pitch, null, null, null, null, null);
            this.breakSound = breakSound;
            this.stepSound = stepSound;
            this.placeSound = placeSound;
            this.hitSound = hitSound;
            this.fallSound = fallSound;
        }

        @Override
        public SoundEvent getBreakSound() {
            return breakSound.get();
        }

        @Override
        public SoundEvent getStepSound() {
            return stepSound.get();
        }

        @Override
        public SoundEvent getPlaceSound() {
            return placeSound.get();
        }

        @Override
        public SoundEvent getHitSound() {
            return hitSound.get();
        }

        @Override
        public SoundEvent getFallSound() {
            return fallSound.get();
        }
    }
}
