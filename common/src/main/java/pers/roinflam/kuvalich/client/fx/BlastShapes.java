package pers.roinflam.kuvalich.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** 一次爆炸的火团、火舌、烟尘、焦块和地面痕迹，合成一个图元，只占一个几何名额；片数另由 {@link FxBudget#puffShare} 压。 */
public final class BlastShapes {

    private static final RandomSource RANDOM = RandomSource.create();
    private static final double TURN = Math.PI * 2, GOLDEN = 2.399963, FALL = 9;
    private static final int RING_PARTS = 32;

    static int livePieces;

    private BlastShapes() {
    }

    public static Blast blast(Vec3 center, float extent) {
        return new Blast(center, extent);
    }

    private static float between(double lo, double hi) {
        return (float) (lo + (hi - lo) * RANDOM.nextDouble());
    }

    private static final class Bit {
        /** 0~5 是火团、烟尘在图集里的行 */
        static final int TONGUE = 6, STAR = 7, CHUNK = 8, FLAME = 9;
        int kind, rgb = 0xFFFFFF, from, light = BlastBatch.FULL_BRIGHT;
        double x, y, z, gx, gy, gz;
        float rise, s0, s1, flat = 1, alpha = 1, roll, spin, delay, life;
        boolean flip = RANDOM.nextBoolean();
    }

    public static final class Blast extends KuvaFxGeometry.Prim<Blast> {
        private final List<Bit> bits = new ArrayList<>();
        private final float e;
        private final float share;
        /** 贴脸的爆炸收得快、烟淡，别挡着看目标 */
        private final float pace, haze;
        private final int light;
        /** 脚下没有实心地面（空中、水面、墙上）时是 NaN */
        private final double ground;
        private boolean muzzle;

        private float ringLife, ringThick, ringAlpha;
        private int ringFrom, ringTo;
        private float scorchLife, scorchAlpha, scorchSize;
        /** 每四个一组：x0、z0、x1、z1，只铺在和爆点同高的方块上 */
        private float[] tiles;

        Blast(Vec3 center, float extent) {
            super(center);
            e = extent;
            lifeMs = 1;
            share = FxBudget.puffShare(center, livePieces);
            float back = FxCurve.clamp01((float) (KuvaFxDirector.camDist(center) - 4) / 6);
            pace = .74F + .26F * back;
            haze = .4F + .6F * back;
            ClientLevel level = Minecraft.getInstance().level;
            int l = level == null ? BlastBatch.FULL_BRIGHT : LevelRenderer.getLightColor(level, BlockPos.containing(center.x, center.y + .5, center.z));
            light = Math.max(l >> 16, 0x80) << 16 | Math.max(l & 0xFFFF, 0x80);
            double floor = Double.NaN;
            if (level != null && Minecraft.getInstance().player != null) {
                BlockHitResult hit = level.clip(new ClipContext(center.add(0, .3, 0), center.add(0, -1.7, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, Minecraft.getInstance().player));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP && !hit.isInside()
                        && level.getFluidState(hit.getBlockPos()).isEmpty()) {
                    floor = hit.getLocation().y;
                }
            }
            ground = floor;
        }

        private int some(int n, int least) {
            return Math.max(least, Math.round(n * share));
        }

        private Bit bit(int kind, float delay, float life) {
            Bit b = new Bit();
            b.kind = kind;
            b.delay = delay;
            b.life = life;
            lifeMs = Math.max(lifeMs, (int) (delay + life) + 1);
            bits.add(b);
            return b;
        }

        public Blast star(float size, int ms) {
            Bit b = bit(Bit.STAR, 0, ms);
            b.s1 = size * e;
            b.roll = between(-.5, .5);
            return this;
        }

        /** 一堆火团。{@code dome} 0 摊平、1 堆成半球，{@code from} 是从第几帧开始（越大越接近烟） */
        public Blast fire(int n, float reach, float dome, float rise, float size, int ms, int delay, int spread, int from) {
            int count = some(n, 2);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * GOLDEN, q = Math.sqrt((i + .35) / count);
                float s = (float) (e * size * between(.78, 1.2) * (1.12 - .3 * q));
                Bit b = bit(RANDOM.nextInt(4), delay + (float) (spread * q * RANDOM.nextDouble()), ms * pace * between(.8, 1.12));
                b.y = s * .22;
                b.gx = Math.cos(a) * q * reach * e;
                b.gy = Math.sqrt(1 - q * q) * dome * reach * e;
                b.gz = Math.sin(a) * q * reach * e;
                b.rise = rise * e * between(.6, 1.3);
                b.s0 = s * .5F;
                b.s1 = s;
                b.from = from;
                b.roll = between(-.35, .35);
                b.spin = between(-.6, .6);
            }
            return this;
        }

        /** 空中炸开的一圈火团，上下左右都有，一半一出来就是黑烟 */
        public Blast shell(int n, float reach, float size, int ms) {
            int count = some(n, 3);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * GOLDEN, h = (i + .5) / count * 1.7 - .85, flat = Math.sqrt(1 - h * h) * reach * e;
                float s = e * size * between(.8, 1.2);
                Bit b = bit(RANDOM.nextInt(4), between(0, 30), ms * between(.85, 1.1));
                b.gx = Math.cos(a) * flat;
                b.gy = h * reach * e;
                b.gz = Math.sin(a) * flat;
                b.rise = .03F * e;
                b.s0 = s * .5F;
                b.s1 = s;
                b.from = i % 2 * 2;
                b.roll = between(-.35, .35);
                b.spin = between(-.6, .6);
            }
            return this;
        }

        /** 从爆心甩出去的火舌，{@code low}、{@code high} 是仰角的正弦 */
        public Blast tongues(int n, float reach, float low, float high, float width, int ms) {
            int count = some(n, 2);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * TURN / count + between(-.25, .25), up = between(low, high), flat = Math.sqrt(1 - up * up);
                float len = e * reach * between(.7, 1.15);
                Bit b = bit(Bit.TONGUE, between(0, 25), ms * between(.8, 1.1));
                b.gx = Math.cos(a) * flat * len;
                b.gy = up * len;
                b.gz = Math.sin(a) * flat * len;
                b.s1 = e * width * between(.8, 1.2);
            }
            return this;
        }

        /** 枪口往前喷的火，{@code spread} 是张开的角度（正切） */
        public Blast jets(Vec3 dir, int n, float reach, float spread, float width, int ms) {
            muzzle = true;
            int count = some(n, 2);
            Vec3 side = dir.cross(Math.abs(dir.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), top = side.cross(dir);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * TURN / count + between(-.3, .3), out = spread * between(.6, 1.1);
                Vec3 v = dir.add(side.scale(Math.cos(a) * out)).add(top.scale(Math.sin(a) * out)).scale(e * reach * between(.75, 1.15));
                Bit b = bit(Bit.TONGUE, 0, ms * between(.8, 1.1));
                b.gx = v.x;
                b.gy = v.y;
                b.gz = v.z;
                b.s1 = e * width * between(.8, 1.2);
            }
            return this;
        }

        public Blast tint(int rgb) {
            for (Bit b : bits) b.rgb = rgb;
            return this;
        }

        public Blast dust(int n, float reach, float size, int ms, int rgb, float alpha) {
            if (Double.isNaN(ground)) return this;
            int count = some(n, 3);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * TURN / count + between(-.15, .15), d = e * reach * between(.85, 1.1);
                float s = e * size * between(.8, 1.2);
                Bit b = bit(4 + i % 2, between(0, 40), ms * between(.8, 1.1));
                b.x = Math.cos(a) * e * .15;
                b.y = ground - pos.y + s * .2;
                b.z = Math.sin(a) * e * .15;
                b.gx = Math.cos(a) * d;
                b.gz = Math.sin(a) * d;
                b.rise = s * .12F;
                b.s0 = s * .45F;
                b.s1 = s;
                b.flat = .6F;
                b.rgb = rgb;
                b.alpha = alpha;
                b.light = light;
                b.roll = between(-.12, .12);
                b.spin = between(-.4, .4);
            }
            return this;
        }

        public Blast smoke(int n, float height, float reach, float rise, float size, int delay, int ms, int rgb, float alpha) {
            int count = share < .5F ? n / 3 : some(n, 1);
            double turn = RANDOM.nextDouble() * TURN;
            for (int i = 0; i < count; i++) {
                double a = turn + i * GOLDEN, q = Math.sqrt((i + .3) / count) * reach * e;
                Bit b = puff(delay * pace + i * 18, ms * pace * between(.85, 1.1), e * size * between(.8, 1.2), rgb, alpha * haze);
                b.x = Math.cos(a) * q;
                b.y = height * e;
                b.z = Math.sin(a) * q;
                b.gx = b.x * .3;
                b.gz = b.z * .3;
                b.rise = rise * e;
            }
            return this;
        }

        private Bit puff(float delay, float ms, float size, int rgb, float alpha) {
            Bit b = bit(4 + RANDOM.nextInt(2), delay, ms);
            b.s0 = size * .6F;
            b.s1 = size;
            b.from = 1;
            b.rgb = rgb;
            b.alpha = alpha;
            b.light = light;
            b.roll = between(-.35, .35);
            b.spin = between(-.6, .6);
            return b;
        }

        /** 抛出去的焦块，各拖一串烟。烟按同一条抛物线提前算好落点 */
        public Blast chunks(int n, float up, float size, int smoke) {
            int count = Math.round(n * share);
            double turn = RANDOM.nextDouble() * TURN;
            float reach = Math.min(e, 7);
            for (int i = 0; i < count; i++) {
                double a = turn + i * TURN / count + between(-.35, .35), out = reach * between(1.5, 2.5);
                double vy = up * between(4, 7.5) * Math.sqrt(reach / 4), vx = Math.cos(a) * out, vz = Math.sin(a) * out;
                double fly = Math.max(.2, vy / FALL);
                Bit b = bit(Bit.CHUNK, 0, (float) Math.min(620, fly * 1000));
                b.gx = vx;
                b.gy = vy;
                b.gz = vz;
                b.s1 = size * between(.8, 1.2);
                b.spin = between(-9, 9);
                b.from = i % 2;
                for (int j = 1; j < 6 && j * .07 < fly; j++) {
                    double t = j * .07;
                    Bit s = puff(j * 70, 300, size * (2.3F - j * .16F), smoke, .9F);
                    s.x = vx * t;
                    s.y = .1 + vy * t - FALL * t * t;
                    s.z = vz * t;
                    s.rise = .25F;
                    s.s0 = size * 1.1F;
                }
            }
            return this;
        }

        public Blast flames(int n, float reach, float tall, int ms) {
            if (Double.isNaN(ground)) return this;
            int count = some(n, 2);
            for (int i = 0; i < count; i++) {
                double a = i * GOLDEN, q = Math.sqrt((i + .5) / count) * reach * e;
                Bit b = bit(Bit.FLAME, between(0, 90), ms * between(.6, 1));
                b.x = Math.cos(a) * q;
                b.y = ground - pos.y;
                b.z = Math.sin(a) * q;
                b.s1 = tall * between(.6, 1.2);
                b.spin = between(0, 9);
            }
            return this;
        }

        public Blast ring(int ms, float thick, int from, int to, float alpha) {
            ringLife = ms;
            ringThick = thick;
            ringFrom = from;
            ringTo = to;
            ringAlpha = alpha;
            lifeMs = Math.max(lifeMs, ms);
            return this;
        }

        /** 地上的焦痕，里面的余火先灭 */
        public Blast scorch(float size, int ms, float alpha) {
            if (Double.isNaN(ground) || share < .5F) return this;
            scorchSize = size * e;
            tiles = tiles(scorchSize);
            if (tiles.length == 0) return this;
            scorchLife = ms;
            scorchAlpha = alpha;
            lifeMs = Math.max(lifeMs, ms);
            return this;
        }

        private float[] tiles(float r) {
            ClientLevel level = Minecraft.getInstance().level;
            List<float[]> rows = new ArrayList<>();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            int below = Mth.floor(ground - .01);
            for (int z = Mth.floor(pos.z - r); z <= Mth.floor(pos.z + r); z++) {
                int start = Integer.MIN_VALUE;
                for (int x = Mth.floor(pos.x - r); x <= Mth.floor(pos.x + r) + 1; x++) {
                    boolean flat = x <= Mth.floor(pos.x + r);
                    if (flat) {
                        VoxelShape top = level.getBlockState(at.set(x, below, z)).getCollisionShape(level, at);
                        flat = !top.isEmpty() && Math.abs(below + top.max(Direction.Axis.Y) - ground) < .02
                                && level.getBlockState(at.set(x, below + 1, z)).getCollisionShape(level, at).isEmpty();
                    }
                    if (flat && start == Integer.MIN_VALUE) start = x;
                    else if (!flat && start != Integer.MIN_VALUE) {
                        rows.add(new float[]{(float) Math.max(start - pos.x, -r), (float) Math.max(z - pos.z, -r),
                                (float) Math.min(x - pos.x, r), (float) Math.min(z + 1 - pos.z, r)});
                        start = Integer.MIN_VALUE;
                    }
                }
            }
            float[] out = new float[rows.size() * 4];
            for (int i = 0; i < rows.size(); i++) System.arraycopy(rows.get(i), 0, out, i * 4, 4);
            return out;
        }

        @Override
        public boolean add() {
            boolean added = super.add();
            if (added) livePieces += bits.size();
            return added;
        }

        int pieces() {
            return bits.size();
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3 p) {
            // 面片由 emit 先画，加法的光叠在上面
        }

        void emit(KuvaFxGeometry.Ctx ctx, float age) {
            BlastBatch.muzzle = muzzle;
            for (int i = 0, n = bits.size(); i < n; i++) {
                Bit b = bits.get(i);
                float t = age - b.delay;
                if (t < 0 || t >= b.life) continue;
                float u = t / b.life;
                switch (b.kind) {
                    case Bit.STAR -> BlastBatch.board(ctx, pos.x, pos.y + b.s1 * .2, pos.z, b.s1 * (.55F + .45F * FxCurve.easeOutCubic(u)), 1,
                            b.roll, b.flip, BlastBatch.STAR + (int) (u * 2), b.rgb, 1, b.light, 2);
                    case Bit.TONGUE -> {
                        double tail = .05 + .55 * u * u, head = .25 + .75 * FxCurve.easeOutCubic(Math.min(1, u * 1.25F));
                        BlastBatch.streak(ctx, pos.x + b.gx * tail, pos.y + b.gy * tail, pos.z + b.gz * tail,
                                pos.x + b.gx * head, pos.y + b.gy * head, pos.z + b.gz * head, b.s1 * .5F, b.flip,
                                BlastBatch.TONGUE + (int) (u * 8), b.rgb, 1);
                    }
                    case Bit.CHUNK -> {
                        double s = t / 1000;
                        BlastBatch.board(ctx, pos.x + b.gx * s, pos.y + .1 + b.gy * s - FALL * s * s, pos.z + b.gz * s, b.s1 * .5F, 1,
                                b.spin * (float) s, b.flip, BlastBatch.CHUNK + b.from, b.rgb, 1, b.light, 0);
                    }
                    case Bit.FLAME -> {
                        float beat = t * .013F + b.spin;
                        float tall = b.s1 * Math.min(1, t / 120) * Math.min(1, (1 - u) * 2.5F) * (.75F + .25F * Mth.sin(beat * 1.7F));
                        BlastBatch.board(ctx, pos.x + b.x, pos.y + b.y + tall * .45, pos.z + b.z, tall * .5F, 1, .18F * Mth.sin(beat),
                                ((int) t / 90 & 1) == 0, BlastBatch.FLAME, b.rgb, 1, b.light, 0);
                    }
                    default -> {
                        float go = FxCurve.easeOutCubic(u);
                        float size = b.s0 + (b.s1 - b.s0) * FxCurve.easeOutCubic(Math.min(1, u * 1.6F));
                        int frame = Math.min(7, (int) (b.from + u * (8 - b.from)));
                        BlastBatch.board(ctx, pos.x + b.x + b.gx * go, pos.y + b.y + b.gy * go + b.rise * u * u, pos.z + b.z + b.gz * go,
                                size * .5F, b.flat, b.roll + b.spin * u, b.flip, b.kind * 8 + frame, b.rgb, b.alpha, b.light, 0);
                    }
                }
            }
            double floor = Double.isNaN(ground) ? pos.y : ground;
            if (age < ringLife) {
                float u = age / ringLife;
                float r = e * (.16F + .84F * FxCurve.easeOutQuart(u)), in = Math.max(0, r - ringThick * (1 - .6F * u));
                int rgb = FxCurve.lerpColor(ringFrom, ringTo, u);
                float alpha = ringAlpha * (float) Math.pow(1 - u, 1.2);
                double c0 = 1, s0 = 0;
                for (int i = 1; i <= RING_PARTS; i++) {
                    double c1 = Math.cos(i * TURN / RING_PARTS), s1 = Math.sin(i * TURN / RING_PARTS);
                    BlastBatch.ringPart(ctx, pos.x, floor + .06, pos.z, c0, s0, c1, s1, in, r, rgb, alpha, BlastBatch.FULL_BRIGHT);
                    c0 = c1;
                    s0 = s1;
                }
            }
            if (age < scorchLife) {
                float fade = scorchAlpha * Math.min(1, (1 - age / scorchLife) * 2), fire = 1 - age / (scorchLife * .6F);
                float open = scorchSize * Math.min(1, .5F + age / 120);
                for (int i = 0; i < tiles.length; i += 4) {
                    float x0 = Math.max(tiles[i], -open), z0 = Math.max(tiles[i + 1], -open);
                    float x1 = Math.min(tiles[i + 2], open), z1 = Math.min(tiles[i + 3], open);
                    if (x0 >= x1 || z0 >= z1) continue;
                    float u0 = .5F + x0 / open * .5F, v0 = .5F + z0 / open * .5F, u1 = .5F + x1 / open * .5F, v1 = .5F + z1 / open * .5F;
                    BlastBatch.floor(ctx, pos.x + x0, floor + .03, pos.z + z0, pos.x + x1, pos.z + z1, u0, v0, u1, v1, false, 0x1C191A, fade, light);
                    BlastBatch.floor(ctx, pos.x + x0, floor + .045, pos.z + z0, pos.x + x1, pos.z + z1, u0, v0, u1, v1, true, 0xFFFFFF, fire, BlastBatch.FULL_BRIGHT);
                }
            }
        }
    }
}
