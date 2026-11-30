package pers.roinflam.kuvalich.mc112test;

import net.minecraft.util.math.BlockPos;

public class GameTestAssertPosException extends GameTestAssertException {
    private final BlockPos absolutePos;
    private final BlockPos relativePos;
    private final long tick;

    public GameTestAssertPosException(String message, BlockPos absolutePos, BlockPos relativePos, long tick) {
        super(message);
        this.absolutePos = absolutePos;
        this.relativePos = relativePos;
        this.tick = tick;
    }

    @Override
    public String getMessage() {
        String abs = absolutePos.getX() + "," + absolutePos.getY() + "," + absolutePos.getZ();
        String rel = relativePos.getX() + "," + relativePos.getY() + "," + relativePos.getZ();
        return super.getMessage() + " at " + abs + " (relative: " + rel + ") (t=" + tick + ")";
    }

    public BlockPos getAbsolutePos() {
        return absolutePos;
    }

    public BlockPos getRelativePos() {
        return relativePos;
    }
}
