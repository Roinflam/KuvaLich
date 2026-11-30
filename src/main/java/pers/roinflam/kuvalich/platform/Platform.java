package pers.roinflam.kuvalich.platform;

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

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.function.Supplier;
import com.github.bsideup.jabel.Desugar;

/**
 * 平台能力：common 里要问平台的事都经这里，实现在两个平台模块里，经 {@link Services#platform()} 取。
 * <p>
 * 只放「common 调平台」的方法；入口、配置登记、事件转发由平台直接调 common，不进接口。
 * </p>
 */
public interface Platform {

    /** 当前进程是不是客户端（含单人游戏）。专用服上为 false。 */
    boolean isClient();

    /** 是不是开发环境（Gradle 起的运行、测试服），正式安装的 jar 里为 false。 */
    boolean isDevEnv();

    /** 游戏目录下的 {@code config}，本模组自己读写的文件放这里。 */
    Path configDir();

    /**
     * 装没装某个模组。传 Forge 上的模组 id；Fabric 上 id 不同名的（如 {@code cloth_config} / {@code cloth-config}）由实现换算。
     */
    boolean isModLoaded(String modId);

    /** 是不是加载器自己的假玩家（机器、自动化模组用的，没有真连接）。 */
    boolean isFakePlayer(EntityPlayer player);

    /** 当前在跑的服务端（含单人游戏的内置服）；没有就是 null。 */
    @Nullable
    MinecraftServer currentServer();

    /**
     * 近战暴击判定：把原版判出来的暴击交给加载器（别的模组可以改成暴击 / 不暴击、改倍率），返回最终的伤害倍率。
     * <p>
     * 判定照 Forge：结果是「允许」，或「默认」且原版就判了暴击，才用事件里的倍率；否则不暴击，返回 1。
     * </p>
     *
     * @param vanillaCritical 原版条件下这一下算不算暴击
     * @param damageModifier  交给事件的初始倍率（暴击 1.5，不暴击 1）
     */
    float criticalHit(EntityPlayer player, Entity target, boolean vanillaCritical, float damageModifier);

    /** 照命令召唤的样子初始化生物（配装备、随机属性）；Forge 上会先过它的事件，别的模组可以改。 */
    @Nullable
    IEntityLivingData finalizeSpawn(EntityLiving mob, WorldServer level, DifficultyInstance difficulty,
                                 MobSpawnType spawnType, @Nullable IEntityLivingData spawnData,
                                 @Nullable NBTTagCompound spawnTag);

    /**
     * 方块声音组，声音按供应器取。
     * <p>
     * common 里不能直接 new 原版 {@code SoundType}：它要现成的声音对象，Forge 上类初始化时注册对象还没填，启动即崩。
     * </p>
     */
    SoundType soundType(float volume, float pitch, Supplier<SoundEvent> breakSound, Supplier<SoundEvent> stepSound,
                        Supplier<SoundEvent> placeSound, Supplier<SoundEvent> hitSound, Supplier<SoundEvent> fallSound);

    /**
     * 把延时任务的「服务端 tick 开头」接上。第一次排任务时调一次，再调抛异常。
     * <p>
     * Forge 上是在调用这一刻往 Forge 总线挂一个监听（和改造前同一个时机、同一种登记方式），不进自带总线。
     * </p>
     */
    void hookTaskTicker(Runnable tickStart);

    /** 有序合成的格子宽高；不是有序合成就是 null（按 3×3 摆）。 */
    @Nullable
    RecipeGrid shapedGrid(IRecipe<?> recipe);

    @Desugar record RecipeGrid(int width, int height) {
    }
}
