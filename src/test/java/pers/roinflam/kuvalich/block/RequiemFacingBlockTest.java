package pers.roinflam.kuvalich.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequiemFacingBlockTest {

    // 方块的构造函数要读原版声音表
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static RequiemFacingBlock block() {
        return new RequiemFacingBlock(SoundType.STONE, new AxisAlignedBB(0, 0, 0, 1, 1, 1)) {
        };
    }

    // 2.0.0 的五个台子没有方块状态，存档里元数据全是 0，读回来要朝北
    @Test
    void metaZeroIsNorth() {
        assertEquals(EnumFacing.NORTH, RequiemFacingBlock.facingFromMeta(0));
        assertEquals(EnumFacing.NORTH, block().getStateFromMeta(0).getValue(RequiemFacingBlock.FACING));
    }

    @Test
    void defaultStateIsMetaZero() {
        RequiemFacingBlock b = block();
        IBlockState def = b.getDefaultState();
        assertEquals(EnumFacing.NORTH, def.getValue(RequiemFacingBlock.FACING));
        assertEquals(0, b.getMetaFromState(def));
    }

    @Test
    void allHorizontalFacingsRoundTrip() {
        RequiemFacingBlock b = block();
        for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
            IBlockState s = b.getDefaultState().withProperty(RequiemFacingBlock.FACING, f);
            int meta = b.getMetaFromState(s);
            assertEquals(f, b.getStateFromMeta(meta).getValue(RequiemFacingBlock.FACING), f.getName());
        }
    }

    // 高两位是空的，别的值也只按低两位解
    @Test
    void highBitsIgnored() {
        for (int m = 0; m < 16; m++) {
            assertEquals(RequiemFacingBlock.facingFromMeta(m & 3), RequiemFacingBlock.facingFromMeta(m));
        }
    }
}
