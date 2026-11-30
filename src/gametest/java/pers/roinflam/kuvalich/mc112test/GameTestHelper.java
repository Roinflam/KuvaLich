package pers.roinflam.kuvalich.mc112test;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * 1.20.1 {@code GameTestHelper} 的同名版，方法名和参数顺序不变，参数类型换成 1.12.2 的
 * （{@code ServerLevel} → {@link WorldServer}、{@code Vec3} → {@link Vec3d}、{@code BlockState} → {@link IBlockState}、
 * {@code EntityType<E>} → {@code Class<E>}、{@code Player} → {@link EntityPlayer}）。
 * 坐标一律相对结构方块（模板不转向）。
 */
public class GameTestHelper {
    private final GameTestInfo testInfo;
    private boolean finalCheckAdded;

    public GameTestHelper(GameTestInfo testInfo) {
        this.testInfo = testInfo;
    }

    GameTestInfo info() {
        return testInfo;
    }

    public WorldServer getLevel() {
        return testInfo.getLevel();
    }

    public IBlockState getBlockState(BlockPos pos) {
        return getLevel().getBlockState(absolutePos(pos));
    }

    public TileEntity getBlockEntity(BlockPos pos) {
        return getLevel().getTileEntity(absolutePos(pos));
    }

    public void setBlock(int x, int y, int z, Block block) {
        setBlock(new BlockPos(x, y, z), block);
    }

    public void setBlock(int x, int y, int z, IBlockState state) {
        setBlock(new BlockPos(x, y, z), state);
    }

    public void setBlock(BlockPos pos, Block block) {
        setBlock(pos, block.getDefaultState());
    }

    public void setBlock(BlockPos pos, IBlockState state) {
        getLevel().setBlockState(absolutePos(pos), state, 3);
    }

    public void randomTick(BlockPos pos) {
        BlockPos abs = absolutePos(pos);
        WorldServer world = getLevel();
        IBlockState state = world.getBlockState(abs);
        state.getBlock().randomTick(world, abs, state, world.rand);
    }

    public <E extends Entity> E spawn(Class<E> type, BlockPos pos) {
        return spawn(type, new Vec3d(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D));
    }

    /** 1.12.2：实体按注册的类造（{@code EntityList.newEntity}），和 1.20.1 一样不调首次生成的初始化 */
    public <E extends Entity> E spawn(Class<E> type, Vec3d pos) {
        WorldServer world = getLevel();
        Entity created = EntityList.newEntity(type, world);
        if (created == null) {
            throw new NullPointerException("Failed to create entity " + type.getName());
        }
        E e = type.cast(created);
        if (e instanceof EntityLiving) {
            ((EntityLiving) e).enablePersistence();
        }
        Vec3d abs = absoluteVec(pos);
        e.setLocationAndAngles(abs.x, abs.y, abs.z, e.rotationYaw, e.rotationPitch);
        world.spawnEntity(e);
        return e;
    }

    public <E extends Entity> E spawn(Class<E> type, int x, int y, int z) {
        return spawn(type, new BlockPos(x, y, z));
    }

    public <E extends Entity> E spawn(Class<E> type, float x, float y, float z) {
        return spawn(type, new Vec3d(x, y, z));
    }

    /**
     * 1.20.1 是不进世界的匿名 {@code Player}（{@code isCreative()} 为 true、能力里的创造标记仍是关的）。
     * 1.12.2 换成测试台的假玩家，同样不进世界、默认不 tick，限制见 {@link MockPlayers}
     */
    public EntityPlayer makeMockPlayer() {
        return MockPlayers.create(testInfo, true);
    }

    public EntityPlayer makeMockSurvivalPlayer() {
        return MockPlayers.create(testInfo, false);
    }

    public void assertBlock(BlockPos pos, Predicate<Block> predicate, String message) {
        assertBlock(pos, predicate, () -> message);
    }

    public void assertBlock(BlockPos pos, Predicate<Block> predicate, Supplier<String> message) {
        assertBlockState(pos, s -> predicate.test(s.getBlock()), message);
    }

    public void assertBlockState(BlockPos pos, Predicate<IBlockState> predicate, Supplier<String> message) {
        IBlockState state = getBlockState(pos);
        if (!predicate.test(state)) {
            throw new GameTestAssertPosException(message.get(), absolutePos(pos), pos, testInfo.getTick());
        }
    }

    public void succeed() {
        testInfo.succeed();
    }

    private void ensureSingleFinalCheck() {
        if (finalCheckAdded) {
            throw new IllegalStateException("This test already has final clause");
        }
        finalCheckAdded = true;
    }

    public void succeedIf(Runnable r) {
        ensureSingleFinalCheck();
        testInfo.createSequence().thenWaitUntil(0L, r).thenSucceed();
    }

    public void succeedWhen(Runnable r) {
        ensureSingleFinalCheck();
        testInfo.createSequence().thenWaitUntil(r).thenSucceed();
    }

    public void succeedOnTickWhen(int tick, Runnable r) {
        ensureSingleFinalCheck();
        testInfo.createSequence().thenWaitUntil((long) tick, r).thenSucceed();
    }

    public void runAtTickTime(long tick, Runnable r) {
        testInfo.setRunAtTickTime(tick, r);
    }

    public void runAfterDelay(long delay, Runnable r) {
        runAtTickTime(testInfo.getTick() + delay, r);
    }

    public void fail(String message, BlockPos pos) {
        throw new GameTestAssertPosException(message, absolutePos(pos), pos, getTick());
    }

    public void fail(String message, Entity entity) {
        BlockPos at = new BlockPos(entity);
        throw new GameTestAssertPosException(message, at, relativePos(at), getTick());
    }

    public void fail(String message) {
        throw new GameTestAssertException(message);
    }

    public void failIf(Runnable r) {
        testInfo.createSequence().thenWaitUntil(r).thenFail(() -> new GameTestAssertException("Fail conditions met"));
    }

    public void failIfEver(Runnable r) {
        for (long t = testInfo.getTick(); t < (long) testInfo.getTimeoutTicks(); t++) {
            Runnable copy = r::run;
            testInfo.setRunAtTickTime(t, copy);
        }
    }

    public void onEachTick(Runnable r) {
        for (long t = testInfo.getTick(); t < (long) testInfo.getTimeoutTicks(); t++) {
            Runnable copy = r::run;
            testInfo.setRunAtTickTime(t, copy);
        }
    }

    public GameTestSequence startSequence() {
        return testInfo.createSequence();
    }

    public BlockPos absolutePos(BlockPos pos) {
        return testInfo.getStructureBlockPos().add(pos);
    }

    public BlockPos relativePos(BlockPos pos) {
        return pos.subtract(testInfo.getStructureBlockPos());
    }

    public Vec3d absoluteVec(Vec3d pos) {
        BlockPos o = testInfo.getStructureBlockPos();
        return new Vec3d(o.getX() + pos.x, o.getY() + pos.y, o.getZ() + pos.z);
    }

    public Vec3d relativeVec(Vec3d pos) {
        BlockPos o = testInfo.getStructureBlockPos();
        return new Vec3d(pos.x - o.getX(), pos.y - o.getY(), pos.z - o.getZ());
    }

    public void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException(message);
        }
    }

    public void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new GameTestAssertException(message);
        }
    }

    public long getTick() {
        return testInfo.getTick();
    }

    /**
     * 和 1.20.1 一样：x、z 是 0 到尺寸 - 1，y 是 1 到尺寸（1.20.1 把结构范围整体往上挪了一格再遍历，这里照搬）。
     * 空模板 5×4×5 遍历出来的是 x 0~4、y 1~4、z 0~4
     */
    public void forEveryBlockInStructure(Consumer<BlockPos> action) {
        int[] size = testInfo.getStructureSize();
        for (int z = 0; z < size[2]; z++) {
            for (int y = 1; y <= size[1]; y++) {
                for (int x = 0; x < size[0]; x++) {
                    action.accept(new BlockPos(x, y, z));
                }
            }
        }
    }
}
