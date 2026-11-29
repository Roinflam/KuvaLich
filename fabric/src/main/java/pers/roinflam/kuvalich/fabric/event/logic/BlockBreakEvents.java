package pers.roinflam.kuvalich.fabric.event.logic;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.SculkCatalystBlock;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.block.RequiemOreBlock;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.mixin.logic.block.DropExperienceBlockAccessor;
import pers.roinflam.kuvalich.mixin.logic.block.SculkCatalystBlockAccessor;
import pers.roinflam.kuvalich.mixin.logic.combat.BlockExperienceInvoker;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 玩家挖方块的事件（Forge 的 {@code BlockEvent.BreakEvent}）：取消走 {@code PlayerBlockBreakEvents.BEFORE}，经验照 Forge 的算法。
 * <p>
 * Forge 在破坏之前按 {@code getExpDrop} 算好经验交给事件，破坏后按事件里的数放；原版方块自己的那份不放（Forge 的
 * {@code playerDestroy} 传 false）。Fabric 上原版方块在 {@code spawnAfterBreak} 里自己抽经验放出来，所以：
 * 认得的方块（本模组矿石和原版几种会掉经验的）照 Forge 补丁里的 {@code getExpDrop} 先抽好数发事件，破坏期间把这一格原版自己放的经验拦掉，
 * 破坏完再按事件里的数放；认不得的（别的模组的方块）事件里的经验是 0，原版或那个模组自己放的照常放。
 * </p>
 * <p>
 * 原版在 BEFORE 之前就拒掉的情况（冒险模式、拿剑的创造模式、管理员方块）根本不发事件，对应 Forge 的预取消：
 * 本模组两个监听在取消时都什么都不做。
 * </p>
 */
public final class BlockBreakEvents {

    // 排在默认阶段之后，领地保护这类模组先取消的话就轮不到这里
    private static final ResourceLocation PHASE = KuvaIds.of(Reference.MOD_ID, "after_default");
    private static final int UNKNOWN = -1;

    private static final ThreadLocal<Deque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);
    private static boolean registered;

    private BlockBreakEvents() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        PlayerBlockBreakEvents.BEFORE.register(PHASE, BlockBreakEvents::before);
        KuvaBus.provide(BlockEvent.BreakEvent.class);
    }

    /** 一次 {@code destroyBlock} 的经过；mixin 在方法进出时开关，只在服务端线程上用。 */
    public static final class Frame {
        private final ServerLevel level;
        private final BlockPos pos;
        private BlockState state;
        private boolean posted;
        private boolean replaceExperience;
        private boolean removed;
        private int experience;

        private Frame(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos.immutable();
        }

        private boolean is(Level level, BlockPos pos) {
            return this.level == level && this.pos.equals(pos);
        }
    }

    public static Frame enter(ServerLevel level, BlockPos pos) {
        Frame frame = new Frame(level, pos);
        FRAMES.get().push(frame);
        return frame;
    }

    public static void exit(Frame frame) {
        // 正常是栈顶；万一中间有没配对的，连它上面的一起丢掉
        Deque<Frame> frames = FRAMES.get();
        while (!frames.isEmpty()) {
            if (frames.pop() == frame) {
                break;
            }
        }
    }

    public static void blockRemoved(Level level, BlockPos pos, boolean removed) {
        Frame frame = current(level, pos);
        if (frame != null) {
            frame.removed = removed;
        }
    }

    /** 破坏期间这一格原版自己放的经验要不要拦掉（改由 {@link #afterBreak} 按事件里的数放）。 */
    public static boolean suppressVanillaExperience(Level level, BlockPos pos) {
        Frame frame = current(level, pos);
        return frame != null && frame.posted && frame.replaceExperience;
    }

    /** 同 Forge：方块真的拆掉了、不是创造模式（创造模式在放经验之前就返回了）、经验大于 0 才放。 */
    public static void afterBreak(Frame frame, boolean creative) {
        if (!frame.posted || !frame.replaceExperience || !frame.removed || creative || frame.experience <= 0) {
            return;
        }
        Block block = frame.state.getBlock();
        ((BlockExperienceInvoker) block).kuvalich$popExperience(frame.level, frame.pos, frame.experience);
    }

    private static boolean before(Level level, Player player, BlockPos pos, BlockState state,
                                  @Nullable BlockEntity blockEntity) {
        int predicted = predictExperience(level, pos, state, player);
        BlockEvent.BreakEvent event = KuvaBus.post(
                new BlockEvent.BreakEvent(level, pos, state, player, Math.max(predicted, 0)));
        if (event.isCanceled()) {
            return false;
        }
        Frame frame = current(level, pos);
        if (frame != null) {
            frame.posted = true;
            frame.state = state;
            frame.replaceExperience = predicted != UNKNOWN;
            frame.experience = event.getExpToDrop();
        }
        return true;
    }

    @Nullable
    private static Frame current(Level level, BlockPos pos) {
        Frame top = FRAMES.get().peek();
        return top != null && top.is(level, pos) ? top : null;
    }

    /*
     * 照 Forge 的 BreakEvent 构造：工具不对是 0，否则按主手的时运、精准采集问 getExpDrop。
     * 下面几种原版方块的数照 Forge 47.4.13 补丁里各自的 getExpDrop 抄（随机数也用 level.random），认不得的返回 UNKNOWN。
     */
    private static int predictExperience(Level level, BlockPos pos, BlockState state, Player player) {
        Block block = state.getBlock();
        if (!isKnown(block)) {
            return UNKNOWN;
        }
        if (!player.hasCorrectToolForDrops(state)) {
            return 0;
        }
        ItemStack tool = player.getMainHandItem();
        int fortune = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, tool);
        int silkTouch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool);
        RandomSource random = level.random;
        if (block instanceof RequiemOreBlock ore) {
            return ore.getExpDrop(state, level, random, pos, fortune, silkTouch);
        }
        if (block instanceof SpawnerBlock) {
            return 15 + random.nextInt(15) + random.nextInt(15);
        }
        if (silkTouch != 0) {
            return 0;
        }
        if (block instanceof DropExperienceBlock) {
            return ((DropExperienceBlockAccessor) block).kuvalich$xpRange().sample(random);
        }
        if (block instanceof SculkCatalystBlock) {
            return ((SculkCatalystBlockAccessor) block).kuvalich$xpRange().sample(random);
        }
        if (block instanceof RedStoneOreBlock) {
            return 1 + random.nextInt(5);
        }
        return 5;
    }

    private static boolean isKnown(Block block) {
        return block instanceof RequiemOreBlock || block instanceof DropExperienceBlock
                || block instanceof SculkCatalystBlock || block instanceof RedStoneOreBlock
                || block instanceof SpawnerBlock || block instanceof SculkSensorBlock
                || block instanceof SculkShriekerBlock;
    }
}
