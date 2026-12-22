package pers.roinflam.kuvalich.client.fx.script;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.client.fx.BlastShapes;
import pers.roinflam.kuvalich.client.fx.ElementShapes;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.FxTimeline;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * 元素触发（13 种）与毒气云的演出
 *
 * <p>服务端每次元素触发只发一个效果包（{@code a = 元素序号 | 等级 << 8 | 持续量 << 16}，{@code b = 攻击者 id + 1}），
 * 这里先投进命中总线，同一 tick 末尾和暴击合并后再起演出：同一次命中只有排在最前的元素能画几何，声音只留一个主音。
 * 持续量对切割是流血的轮数（每轮 20 tick），对电击是麻痹的 tick 数，其余元素用不到。</p>
 *
 * <p>除爆炸外，每种元素的爆发都按「单次粒子 ≤ 16、几何 ≤ 1」排过。颜色是降过饱和度的一套（白天加法叠在亮背景上不像荧光棒），
 * 三种绿按色相分开（毒素偏黄绿、毒气偏青、腐蚀偏橄榄且更暗），火、爆炸、切割、赤毒四种红橙按明度和色相分开，
 * 电和磁力是青色（电是折线电弧，磁力是横向断续光带，冰是冰晶，靠形状分开）。</p>
 *
 * <p>持续状态（贴身的火苗、冰晶、电弧、磁力光带……）在 {@link ElementStatusFx}，这里只管触发那一下。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class ElementFx {

    // ==================== 元素色：主色 / 白热芯 / 暗色，按元素序号排 ====================

    public static final int FIRE = 0, ICE = 1, POISON = 2, ELECTRICITY = 3, SLASH = 4, PUNCTURE = 5, IMPACT = 6,
            GAS = 7, RADIATION = 8, MAGNETIC = 9, CORROSION = 10, EXPLOSION = 11, VIRUS = 12;

    static final int[] MAIN = {
            0xF28A3A, 0x9ED8F2, 0x86D93A, FxPalette.ELEC, 0xC42F45, 0xD9D9F2, 0xE6EEF4,
            0x4FD9B8, 0xE6E86A, FxPalette.MAG, 0x9AA83A, 0xE0603E, 0xE36AB2
    };
    static final int[] CORE = {
            0xFFD9A0, 0xEAFAFF, 0xE0F8C0, FxPalette.ELEC_CORE, 0xFFB8C0, 0xFFFFFF, 0xFFFFFF,
            0xD0FFF2, 0xFBFFD8, FxPalette.MAG_CORE, 0xE2EAB0, 0xFFE0A0, 0xFFD0EC
    };
    static final int[] DARK = {
            0xB8400F, 0x4A90C8, 0x4E9A1E, FxPalette.ELEC_DARK, 0x7A1020, 0x8E96A8, 0x9AA7B4,
            0x1F9C80, 0x9AA040, FxPalette.MAG_EDGE, 0x5A6420, 0x2A2422, 0x7A1A4A
    };
    /** 烟（火、爆炸） */
    static final int SMOKE = 0x2A2422;

    /** 元素主色（越界取火） */
    public static int mainColor(int idx) {
        return MAIN[idx >= 0 && idx < MAIN.length ? idx : 0];
    }

    /** 病毒触发时描边闪的颜色 */
    public static int virusColor() {
        return MAIN[VIRUS];
    }

    /**
     * 同一攻击者打同一目标 400 ms 内再爆：只放尾音和几个火花。按目标分开算，多重射击、扫射一排时每只都完整爆；
     * 计时只在完整爆炸时刷新，对着一只连射也每 400 ms 有一次完整的
     */
    private static final int EXPLOSION_CHAIN_MS = 400;
    /** 一 tick 里最多这么多处完整爆炸，一发几十颗弹丸扫倒一片时多出来的只出火花 */
    private static final int EXPLOSION_FULL_PER_TICK = 5;
    private static final float EXPLOSION_EXTENT = 2.8F;

    private static final int CHAIN_DELAY_MS = 15, CHAIN_MS_PER_BLOCK = 22;

    private static final RandomSource RANDOM = RandomSource.create();
    private static final Long2LongOpenHashMap LAST_EXPLOSION = new Long2LongOpenHashMap();
    private static long explosionTick = Long.MIN_VALUE;
    private static int explosionsThisTick;

    // ==================== 毒气云 ====================

    /** 一朵云同时最多这么多团雾，所有云合计最多 */
    private static final int CLOUD_MAX_MISTS = 12;
    private static final int CLOUD_SHARED_MISTS = 36;
    private static final int CLOUD_MIST_LIFE = 30;
    private static final double CLOUD_RADIUS = 3.0D;

    private static final class Cloud {
        final Vec3 center;
        final long endTick;
        /** 最近 {@link #CLOUD_MIST_LIFE} tick 里每 tick 放了几团（环形），用来数还活着的雾 */
        final int[] spawned = new int[CLOUD_MIST_LIFE];
        long nextTick;

        Cloud(Vec3 center, long endTick) {
            this.center = center;
            this.endTick = endTick;
        }

        int alive() {
            int n = 0;
            for (int v : spawned) {
                n += v;
            }
            return n;
        }
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();

    private ElementFx() {
    }

    // ==================== 入口 ====================

    /** 元素触发：先记持续状态要用的时长，再投进命中总线 */
    public static void proc(KuvaFxPacket p) {
        int idx = p.a & 0xFF;
        int amp = (p.a >> 8) & 0xFF;
        int extra = p.a >>> 16;
        ElementStatusFx.onProc(p.entityId(), idx, amp, extra);
        HitBus.post(p.b - 1, p.entityId(), HitBus.Kind.ELEMENT, idx, p);
    }

    /** 电击连锁的一道弧。包都是同一刻到的，按距离错开几十毫秒，近的先亮。旁边的不麻痹，身上不留残弧 */
    public static void chain(KuvaFxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        Entity to = mc.level == null ? null : mc.level.getEntity(p.entityId());
        Entity main = to == null ? null : mc.level.getEntity(p.a - 1);
        if (main != null) {
            ElementShapes.chain(main, to, CHAIN_DELAY_MS + (int) (Math.min(8, main.distanceTo(to)) * CHAIN_MS_PER_BLOCK));
        }
    }

    /** 毒气云：原点是云心，a = 持续 tick */
    public static void gasCloud(KuvaFxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || p.a <= 0) {
            return;
        }
        Vec3 c = p.pos();
        if (KuvaFxDirector.camDist(c) > 48.0D) {
            return;
        }
        if (CLOUDS.size() >= 8) {
            CLOUDS.remove(0);
        }
        long now = mc.level.getGameTime();
        Cloud cloud = new Cloud(c, now + Math.min(p.a, 20 * 60));
        CLOUDS.add(cloud);
        // 一开始先铺 8 团
        int n = Math.min(8, CLOUD_SHARED_MISTS - sharedMists());
        for (int i = 0; i < n; i++) {
            if (spawnCloudMist(cloud)) {
                cloud.spawned[(int) (now % CLOUD_MIST_LIFE)]++;
            }
        }
        cloud.nextTick = now + 10;
    }

    @SubscribeEvent(order = 18)
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            CLOUDS.clear();
            LAST_EXPLOSION.clear();
            return;
        }
        if (mc.isPaused() || CLOUDS.isEmpty()) {
            return;
        }
        long now = mc.level.getGameTime();
        int slot = (int) (now % CLOUD_MIST_LIFE);
        for (int i = CLOUDS.size() - 1; i >= 0; i--) {
            CLOUDS.get(i).spawned[slot] = 0;
        }
        int shared = sharedMists();
        for (int i = CLOUDS.size() - 1; i >= 0; i--) {
            Cloud cloud = CLOUDS.get(i);
            if (now >= cloud.endTick) {
                CLOUDS.remove(i);
                continue;
            }
            if (now < cloud.nextTick) {
                continue;
            }
            cloud.nextTick = now + 10;
            for (int k = 0; k < 2; k++) {
                if (cloud.alive() >= CLOUD_MAX_MISTS || shared >= CLOUD_SHARED_MISTS) {
                    break;
                }
                if (spawnCloudMist(cloud)) {
                    cloud.spawned[slot]++;
                    shared++;
                }
            }
        }
    }

    private static int sharedMists() {
        int n = 0;
        for (int i = 0; i < CLOUDS.size(); i++) {
            n += CLOUDS.get(i).alive();
        }
        return n;
    }

    /** 一团淡色毒云：撒在半径 3 的圆盘里，带一点切向旋转 */
    private static boolean spawnCloudMist(Cloud cloud) {
        double ang = RANDOM.nextDouble() * Math.PI * 2.0D;
        double r = Math.sqrt(RANDOM.nextDouble()) * CLOUD_RADIUS;
        double x = cloud.center.x + Math.cos(ang) * r;
        double z = cloud.center.z + Math.sin(ang) * r;
        double y = cloud.center.y + 0.3D + RANDOM.nextDouble() * 1.2D;
        double tx = -Math.sin(ang) * 0.02D, tz = Math.cos(ang) * 0.02D;
        float s = 2.0F + RANDOM.nextFloat() * 0.6F;
        return KuvaParticles.mist(x, y, z).vel(tx, 0.004D, tz).color(MAIN[GAS]).color2(DARK[GAS]).alpha(0.22F)
                .size(s * 0.75F, s * 1.25F).sizeCurve(FxCurve.OUT_CUBIC).alphaCurve(FxCurve.HOLD_THEN_FADE)
                .life(CLOUD_MIST_LIFE).tier(FxTier.C).spawn();
    }

    // ==================== 命中总线合并后 ====================

    /** 命中总线合并完以后起演出：画面 + （被选中时）声音 */
    static void playProc(HitBus.Hit h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        int idx = Mth.clamp(h.variant, 0, MAIN.length - 1);
        Entity victim = h.victimId >= 0 ? mc.level.getEntity(h.victimId) : null;
        Entity attacker = h.attackerId >= 0 ? mc.level.getEntity(h.attackerId) : null;
        Vec3 center = victim != null ? victim.position().add(0.0D, victim.getBbHeight() * 0.5D, 0.0D) : h.packet.pos();
        double d = KuvaFxDirector.camDist(center);
        boolean local = CombatFx.isLocal(h.attackerId);

        boolean chained = false;
        if (idx == EXPLOSION) {
            long tick = mc.level.getGameTime();
            if (tick != explosionTick) {
                explosionTick = tick;
                explosionsThisTick = 0;
            }
            long now = KuvaFxDirector.clockMs();
            long key = ((long) h.attackerId << 32) | (h.victimId & 0xFFFFFFFFL);
            long last = LAST_EXPLOSION.getOrDefault(key, Long.MIN_VALUE / 2);
            chained = now - last < EXPLOSION_CHAIN_MS || explosionsThisTick >= EXPLOSION_FULL_PER_TICK;
            if (!chained) {
                explosionsThisTick++;
                if (LAST_EXPLOSION.size() > 256) {
                    LAST_EXPLOSION.clear();
                }
                LAST_EXPLOSION.put(key, now);
            }
        }

        FxTimeline tl = KuvaFxDirector.start("V11 " + idx, center, FxTier.B);
        if (h.sound) {
            SoundEvent ev = chained ? KuvaLichSounds.ELEMENT_EXPLOSION_TAIL.get() : KuvaLichSounds.elementProc(idx);
            float vol = idx == EXPLOSION && !chained ? 0.9F : 0.6F;
            float pitch = KuvaSoundPlayer.jitter(1.0F, chained ? 0.05F : 0.06F);
            // 努寇同时给三个目标上状态，叠起来会盖过束流的持续声。
            float gain = h.soundGain * (local && KuvaEnergyFx.localBeamHit(h.victimId) ? 0.16F : 1.0F);
            tl.at(h.soundDelayMs, () -> CombatFx.playCombat(ev, center, d, local, vol * gain, pitch, FxTier.B));
        }
        if (d > KuvaFxDirector.LOD_CULL_DIST) {
            return;
        }
        final boolean geo = h.geometry;
        final boolean chain = chained;
        tl.at(0, () -> burst(idx, victim, attacker, center, geo, chain));
        if (idx == VIRUS) {
            virusHelix(victim, center, tl);
        } else if (idx == POISON || idx == CORROSION) {
            drip(idx, victim, center, tl);
        }
    }

    /** 一种元素的爆发 */
    private static void burst(int idx, Entity victim, Entity attacker, Vec3 c, boolean geo, boolean chained) {
        float bw = victim != null ? victim.getBbWidth() : 0.6F;
        float bh = victim != null ? victim.getBbHeight() : 1.8F;
        Vec3 dir = attackDir(victim, attacker);
        Vec3 feet = victim != null ? victim.position() : c.subtract(0.0D, bh * 0.5D, 0.0D);
        switch (idx) {
            case FIRE -> fire(victim, feet, c, bw, bh, geo);
            case ICE -> ice(victim, feet, c, bw, bh, geo);
            case POISON -> poison(victim, feet, c, dir, bw, bh, geo);
            case ELECTRICITY -> electricity(victim, feet, c, bw, bh, geo);
            case SLASH -> slash(c, dir, bw, geo);
            case PUNCTURE -> puncture(c, dir, bw, geo);
            case IMPACT -> impact(victim, c, geo);
            case GAS -> gas(feet, c, bw);
            case RADIATION -> radiation(victim, c, bw, geo);
            case MAGNETIC -> magnetic(victim, feet, c, bw, bh, geo);
            case CORROSION -> corrosion(feet, c, bw, geo);
            case EXPLOSION -> explosion(victim, c, geo, chained);
            case VIRUS -> virus(c);
            default -> {
            }
        }
    }

    /** 攻击者 → 受击者的水平方向；没有攻击者时取相机 → 受击者 */
    private static Vec3 attackDir(Entity victim, Entity attacker) {
        if (victim != null) {
            Vec3 from = null;
            if (attacker != null && attacker != victim) {
                from = attacker.position();
            } else {
                Camera cam = KuvaFxDirector.camera();
                if (cam != null) {
                    from = cam.getPosition();
                }
            }
            if (from != null) {
                Vec3 v = new Vec3(victim.getX() - from.x, 0.0D, victim.getZ() - from.z);
                if (v.lengthSqr() > 1.0E-4D) {
                    return v.normalize();
                }
            }
        }
        return new Vec3(1.0D, 0.0D, 0.0D);
    }

    /** 粒子个数按特效强度缩 */
    static int n(int base) {
        return Math.max(1, Math.round(base * EffectsDisplayConfig.intensity().budgetScale));
    }

    private static double rnd(double half) {
        return (RANDOM.nextDouble() * 2.0D - 1.0D) * half;
    }

    // ==================== 13 种爆发 ====================

    /** 火：火舌沿身体往上舔 + 6 个余烬 + 4 道向上火花 + 1 缕烟（11 / 1） */
    private static void fire(Entity victim, Vec3 feet, Vec3 c, float bw, float bh, boolean geo) {
        if (geo) {
            on(new ElementShapes.Tongues(feet, bw, bh), victim).color(MAIN[FIRE]).alpha(0.9F, FxCurve.HOLD_THEN_FADE)
                    .life(620).add();
        } else {
            KuvaParticles.glow(c.x, c.y, c.z).color(CORE[FIRE]).color2(MAIN[FIRE]).alpha(0.9F).size(0.4F, 0.3F).life(3).spawn();
        }
        for (int i = 0, k = n(6); i < k; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2.0D;
            KuvaParticles.glow(c.x + Math.cos(a) * bw * 0.4D, c.y + rnd(bh * 0.3D), c.z + Math.sin(a) * bw * 0.4D)
                    .vel(Math.cos(a) * 0.05D, 0.07D + RANDOM.nextDouble() * 0.05D, Math.sin(a) * 0.05D).drag(0.92F)
                    .color(MAIN[FIRE]).color2(DARK[FIRE]).alpha(0.9F).size(0.14F, 0.04F).alphaCurve(FxCurve.FLICKER)
                    .life(14 + RANDOM.nextInt(8)).spawn();
        }
        for (int i = 0, k = n(4); i < k; i++) {
            KuvaParticles.spark(c.x + rnd(0.15D), c.y, c.z + rnd(0.15D)).vel(rnd(0.05D), 0.14D + RANDOM.nextDouble() * 0.07D,
                            rnd(0.05D)).drag(0.85F).color(CORE[FIRE]).color2(MAIN[FIRE]).size(0.24F, 0.08F)
                    .orient(KuvaParticles.Orient.VELOCITY).life(6 + RANDOM.nextInt(4)).spawn();
        }
        KuvaParticles.mist(c.x, c.y + bh * 0.4D, c.z).vel(0.0D, 0.03D, 0.0D).color(SMOKE).alpha(0.3F).size(0.5F, 0.9F)
                .life(24).spawn();
    }

    /** 冰：身上顶出一圈冰棱 + 7 片碎冰 + 5 个霜光点（12 / 1） */
    private static void ice(Entity victim, Vec3 feet, Vec3 c, float bw, float bh, boolean geo) {
        if (geo) {
            on(new ElementShapes.Frost(feet, bw, bh), victim).color(MAIN[ICE]).alpha(0.9F, FxCurve.HOLD_THEN_FADE)
                    .life(560).add();
        } else {
            KuvaParticles.ring(c.x, c.y, c.z).color(MAIN[ICE]).alpha(0.85F).size(0.2F, 0.45F).sizeCurve(FxCurve.OUT_QUART)
                    .life(6).spawn();
        }
        for (int i = 0, k = n(7); i < k; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2.0D;
            float s = 0.1F + RANDOM.nextFloat() * 0.09F;
            KuvaParticles.shard(c.x + Math.cos(a) * bw * 0.4D, c.y + rnd(bh * 0.35D), c.z + Math.sin(a) * bw * 0.4D)
                    .vel(Math.cos(a) * 0.1D, 0.05D + RANDOM.nextDouble() * 0.06D, Math.sin(a) * 0.1D).gravity(0.04F)
                    .drag(0.92F).spin((RANDOM.nextBoolean() ? 1 : -1) * 0.25F).color(CORE[ICE]).color2(MAIN[ICE])
                    .alpha(0.95F).size(s, s * 0.7F).variant(RANDOM.nextInt(2)).life(14 + RANDOM.nextInt(8)).spawn();
        }
        for (int i = 0, k = n(5); i < k; i++) {
            KuvaParticles.mote(c.x + rnd(bw * 0.7D), c.y + rnd(bh * 0.4D), c.z + rnd(bw * 0.7D)).vel(0.0D, -0.012D, 0.0D)
                    .color(CORE[ICE]).alpha(0.8F).size(0.06F, 0.03F).life(18 + RANDOM.nextInt(10)).spawn();
        }
    }

    /** 毒素：创口溅出一捧毒液 + 2 团浓雾，毒液顺着身体往下淌、往下滴（{@link #drip}）（10 + 6 / 1） */
    private static void poison(Entity victim, Vec3 feet, Vec3 c, Vec3 dir, float bw, float bh, boolean geo) {
        if (geo) {
            on(new ElementShapes.Runs(feet, bw, bh), victim).color(MAIN[POISON]).alpha(0.95F, FxCurve.LINEAR).life(760).add();
        }
        Vec3 p = c.subtract(dir.scale(bw * 0.5D));
        KuvaParticles.glow(p.x, p.y, p.z).color(CORE[POISON]).color2(MAIN[POISON]).alpha(0.8F).size(0.42F, 0.2F).life(4).spawn();
        for (int i = 0, k = n(7); i < k; i++) {
            KuvaParticles.drop(p.x, p.y + rnd(0.15D), p.z).vel(-dir.x * 0.07D + rnd(0.09D), 0.06D + RANDOM.nextDouble() * 0.1D,
                            -dir.z * 0.07D + rnd(0.09D)).gravity(0.05F).color(CORE[POISON]).color2(MAIN[POISON]).alpha(0.95F)
                    .size(0.12F, 0.08F).life(12 + RANDOM.nextInt(6)).spawn();
        }
        for (int i = 0, k = n(2); i < k; i++) {
            KuvaParticles.mist(p.x + rnd(0.15D), p.y + rnd(0.2D), p.z + rnd(0.15D))
                    .vel(rnd(0.015D), 0.01D, rnd(0.015D)).color(MAIN[POISON]).color2(DARK[POISON]).alpha(0.55F)
                    .size(0.4F, 1.1F).sizeCurve(FxCurve.OUT_CUBIC).spin(0.03F).life(20).spawn();
        }
    }

    /** 毒素往下淌、腐蚀冒泡掉渣：爆发之后三拍，一拍比一拍少 */
    private static void drip(int idx, Entity victim, Vec3 c, FxTimeline tl) {
        float bw = victim != null ? victim.getBbWidth() : 0.6F, bh = victim != null ? victim.getBbHeight() : 1.8F;
        tl.every(120, 420, 150, ms -> {
            Vec3 p = victim != null ? victim.position().add(0.0D, bh * 0.5D, 0.0D) : c;
            for (int i = 0, k = n(ms < 200 ? 3 : 2); i < k; i++) {
                double a = RANDOM.nextDouble() * Math.PI * 2.0D, r = bw * 0.55D;
                double x = p.x + Math.cos(a) * r, y = p.y + rnd(bh * 0.35D), z = p.z + Math.sin(a) * r;
                if (idx == POISON) {
                    KuvaParticles.drop(x, y, z).vel(0.0D, -0.01D, 0.0D).gravity(0.035F).color(MAIN[POISON])
                            .color2(DARK[POISON]).alpha(0.95F).size(0.1F, 0.08F).life(16).spawn();
                } else {
                    KuvaParticles.mist(x, y, z).vel(Math.cos(a) * 0.01D, 0.035D, Math.sin(a) * 0.01D).color(CORE[CORROSION])
                            .color2(DARK[CORROSION]).alpha(0.4F).size(0.16F, 0.5F).spin(0.05F).life(14).spawn();
                }
            }
        });
    }

    /** 电：电弧在身上乱窜并窜进地面（一个图元）+ 5 个火花（5 / 1）；往旁边连的弧另有包 */
    private static void electricity(Entity victim, Vec3 feet, Vec3 c, float bw, float bh, boolean geo) {
        if (!geo || !on(new ElementShapes.Shock(feet, bw, bh), victim).alpha(1.0F, FxCurve.HOLD_THEN_FADE).life(520).add()) {
            KuvaParticles.glow(c.x, c.y, c.z).color(FxPalette.ELEC_CORE).color2(FxPalette.ELEC).alpha(0.9F).size(0.4F, 0.3F)
                    .life(3).spawn();
        }
        for (int i = 0, k = n(5); i < k; i++) {
            KuvaParticles.spark(c.x, c.y, c.z).vel(rnd(0.2D), 0.05D + rnd(0.18D), rnd(0.2D)).drag(0.78F).gravity(0.02F)
                    .color(i % 2 == 0 ? FxPalette.EMBER : FxPalette.ELEC_CORE).color2(i % 2 == 0 ? FxPalette.HEAT_EDGE : FxPalette.ELEC)
                    .size(0.18F, 0.05F).orient(KuvaParticles.Orient.VELOCITY).life(4 + RANDOM.nextInt(4)).spawn();
        }
    }

    private static <T extends KuvaFxGeometry.Prim<T>> T on(T shape, Entity victim) {
        return victim != null ? shape.follow(victim, 0.0F) : shape;
    }

    /** 切割：两条平行的斩痕弧（一个图元）+ 5 个血滴沿切线喷出 + 3 团血雾（8 / 1） */
    private static void slash(Vec3 c, Vec3 dir, float bw, boolean geo) {
        float start = 30.0F + RANDOM.nextFloat() * 30.0F;
        if (geo) {
            KuvaFxGeometry.arc(c).normal(dir).start(start).sweep(100.0F, 80, FxCurve.OUT_CUBIC)
                    .radius(Math.max(0.35F, bw * 0.9F)).thick(0.06F).parallel(2, 0.08F)
                    .color(CORE[SLASH]).color2(MAIN[SLASH]).alpha(1.0F, FxCurve.FADE_SQ).life(260).add();
        }
        Vec3 side = new Vec3(-dir.z, 0.0D, dir.x);
        for (int i = 0, k = n(5); i < k; i++) {
            double s = RANDOM.nextBoolean() ? 1.0D : -1.0D;
            KuvaParticles.drop(c.x, c.y, c.z).vel(side.x * s * 0.12D + rnd(0.03D), 0.06D + RANDOM.nextDouble() * 0.05D,
                            side.z * s * 0.12D + rnd(0.03D)).gravity(0.05F).color(DARK[SLASH]).alpha(0.95F)
                    .size(0.08F, 0.06F).life(14 + RANDOM.nextInt(6)).spawn();
        }
        for (int i = 0, k = n(3); i < k; i++) {
            KuvaParticles.mist(c.x + rnd(0.15D), c.y + rnd(0.15D), c.z + rnd(0.15D)).vel(rnd(0.01D), 0.004D, rnd(0.01D))
                    .color(DARK[SLASH]).alpha(0.5F).size(0.35F, 0.7F).life(12).spawn();
        }
    }

    /** 穿刺：钢线扎穿目标，入口涟漪、出口撒碎光（一个图元）+ 4 片钢屑从背面飞出（4 / 1） */
    private static void puncture(Vec3 c, Vec3 dir, float bw, boolean geo) {
        if (!geo || !new ElementShapes.Lance(c, dir, bw).color(MAIN[PUNCTURE]).alpha(1.0F, FxCurve.FADE_SQ).life(300).add()) {
            Vec3 front = c.subtract(dir.scale(bw * 0.6D));
            KuvaParticles.spark(front.x, front.y, front.z).vel(dir.x * 0.6D, 0.0D, dir.z * 0.6D).drag(0.5F)
                    .color(CORE[PUNCTURE]).color2(MAIN[PUNCTURE]).size(1.2F, 0.4F).orient(KuvaParticles.Orient.VELOCITY)
                    .life(4).spawn();
        }
        Vec3 back = c.add(dir.scale(bw * 0.5D));
        for (int i = 0, k = n(4); i < k; i++) {
            KuvaParticles.shard(back.x, back.y, back.z).vel(dir.x * 0.17D + rnd(0.06D), 0.06D + rnd(0.04D),
                            dir.z * 0.17D + rnd(0.06D)).gravity(0.05F).spin(0.3F).color(MAIN[PUNCTURE])
                    .color2(DARK[PUNCTURE]).size(0.11F, 0.07F).life(12 + RANDOM.nextInt(5)).spawn();
        }
    }

    /** 冲击：地面冲击环 + 一个白色小环 + 4 团低矮尘雾（5 / 1） */
    private static void impact(Entity victim, Vec3 c, boolean geo) {
        Vec3 foot = victim != null ? victim.position().add(0.0D, 0.05D, 0.0D) : c;
        if (geo) {
            KuvaFxGeometry.ring(foot).normal(KuvaFxGeometry.Normal.UP).radius(0.3F, 1.6F, FxCurve.OUT_QUART)
                    .thick(0.08F, 0.02F).color(MAIN[IMPACT]).alpha(0.9F, FxCurve.FADE_SQ).life(260).add();
        }
        KuvaParticles.ring(c.x, c.y, c.z).color(FxPalette.WHITE).alpha(0.8F).size(0.2F, 0.45F)
                .sizeCurve(FxCurve.OUT_QUART).life(5).spawn();
        for (int i = 0, k = n(4); i < k; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2.0D;
            KuvaParticles.mist(foot.x, foot.y + 0.1D, foot.z).vel(Math.cos(a) * 0.06D, 0.005D, Math.sin(a) * 0.06D)
                    .drag(0.9F).color(DARK[IMPACT]).alpha(0.35F).size(0.4F, 0.8F).life(18).spawn();
        }
    }

    /** 毒气：贴着脚边往外滚一圈浓雾 + 4 个泡泡 + 起手一闪（12 / 0）；云另外走效果包 */
    private static void gas(Vec3 feet, Vec3 c, float bw) {
        KuvaParticles.glow(c.x, c.y, c.z).color(CORE[GAS]).color2(MAIN[GAS]).alpha(0.7F).size(0.44F, 0.25F).life(4).spawn();
        double off = RANDOM.nextDouble() * Math.PI;
        for (int i = 0, k = n(7); i < k; i++) {
            double a = off + Math.PI * 2.0D * i / k, x = Math.cos(a), z = Math.sin(a);
            KuvaParticles.mist(feet.x + x * bw * 0.4D, feet.y + 0.3D + 0.12D * (i % 3), feet.z + z * bw * 0.4D)
                    .vel(x * 0.12D, 0.012D, z * 0.12D).drag(0.86F).color(MAIN[GAS]).color2(DARK[GAS]).alpha(0.5F)
                    .size(0.45F, 1.25F).sizeCurve(FxCurve.OUT_CUBIC).spin(i % 2 == 0 ? 0.05F : -0.04F).life(20 + i).spawn();
        }
        for (int i = 0, k = n(4); i < k; i++) {
            KuvaParticles.bubble(c.x + rnd(0.3D), c.y + rnd(0.4D), c.z + rnd(0.3D)).vel(rnd(0.03D), 0.03D, rnd(0.03D))
                    .drag(0.94F).color(MAIN[GAS]).alpha(0.85F).size(0.1F, 0.15F).variant(RANDOM.nextInt(4))
                    .life(16 + RANDOM.nextInt(8)).spawn();
        }
    }

    /** 辐射：三条轨道绕身加速再内缩炸开（一个图元）+ 6 个乱跳的光点（6 / 1） */
    private static void radiation(Entity victim, Vec3 c, float bw, boolean geo) {
        if (geo) {
            ElementShapes.Orbits orbits = new ElementShapes.Orbits(c, Math.max(0.62F, bw * 0.95F)).color(MAIN[RADIATION])
                    .alpha(0.95F, FxCurve.LINEAR).life(620);
            if (victim != null) {
                orbits.follow(victim, 0.5F);
            }
            orbits.add();
        }
        for (int i = 0, k = n(6); i < k; i++) {
            KuvaParticles.mote(c.x + rnd(0.3D), c.y + rnd(0.4D), c.z + rnd(0.3D)).vel(rnd(0.06D), rnd(0.06D), rnd(0.06D))
                    .color(MAIN[RADIATION]).color2(CORE[RADIATION]).alpha(0.9F).size(0.07F, 0.04F)
                    .alphaCurve(FxCurve.FLICKER).life(12 + RANDOM.nextInt(8)).spawn();
        }
    }

    /** 磁力：断续的磁环从头顶套到脚（一个图元）+ 6 道往里吸的火花（6 / 1）；持续期间的横向光带在别处画 */
    private static void magnetic(Entity victim, Vec3 feet, Vec3 c, float bw, float bh, boolean geo) {
        if (geo) {
            on(new ElementShapes.Bands(feet, bw, bh), victim).color(FxPalette.MAG_EDGE).alpha(0.95F, FxCurve.LINEAR)
                    .life(700).add();
        } else {
            KuvaParticles.ring(c.x, c.y, c.z).color(FxPalette.MAG).alpha(0.85F).size(0.2F, 0.45F)
                    .sizeCurve(FxCurve.OUT_QUART).life(6).spawn();
        }
        double off = RANDOM.nextDouble() * Math.PI * 2.0D;
        for (int i = 0, k = n(6); i < k; i++) {
            double a = off + Math.PI * 2.0D * i / k, r = bw * 0.5D + 0.7D;
            KuvaParticles.spark(c.x + Math.cos(a) * r, c.y + rnd(bh * 0.4D), c.z + Math.sin(a) * r)
                    .vel(-Math.cos(a) * 0.14D - Math.sin(a) * 0.05D, rnd(0.02D), -Math.sin(a) * 0.14D + Math.cos(a) * 0.05D)
                    .drag(0.84F).color(FxPalette.MAG_CORE).color2(FxPalette.MAG).size(0.24F, 0.06F)
                    .orient(KuvaParticles.Orient.VELOCITY).life(6 + RANDOM.nextInt(3)).spawn();
        }
    }

    /** 腐蚀：6 滴酸液往下砸 + 4 个泡泡 + 脚下一摊酸（10 + 6 / 1），随后身上冒酸烟（{@link #drip}） */
    private static void corrosion(Vec3 feet, Vec3 c, float bw, boolean geo) {
        if (geo) {
            KuvaFxGeometry.puddle(feet, bw * 0.5F + 0.55F).color(DARK[CORROSION]).rim(MAIN[CORROSION])
                    .alpha(0.8F, FxCurve.HOLD_THEN_FADE).life(900).add();
        }
        for (int i = 0, k = n(6); i < k; i++) {
            KuvaParticles.drop(c.x + rnd(bw * 0.5D), c.y + rnd(0.4D), c.z + rnd(bw * 0.5D))
                    .vel(rnd(0.06D), 0.05D, rnd(0.06D)).gravity(0.05F).color(CORE[CORROSION]).color2(MAIN[CORROSION])
                    .size(0.12F, 0.08F).life(14 + RANDOM.nextInt(6)).spawn();
        }
        for (int i = 0, k = n(4); i < k; i++) {
            KuvaParticles.bubble(c.x + rnd(bw * 0.6D), c.y + rnd(0.6D), c.z + rnd(bw * 0.6D)).vel(rnd(0.02D), 0.02D, rnd(0.02D))
                    .color(MAIN[CORROSION]).alpha(0.9F).size(0.1F, 0.16F).variant(RANDOM.nextInt(4)).life(16).spawn();
        }
    }

    /**
     * 爆炸：和武器爆炸同一套火团，缩到一个人那么大，火退了剩一股黑烟往上走。
     * 同一攻击者打同一目标 400 ms 内再爆：只放一小团火和几个火花
     */
    private static void explosion(Entity victim, Vec3 c, boolean geo, boolean chained) {
        Vec3 foot = victim != null ? victim.position().add(0.0D, 0.09D, 0.0D) : c;
        double dist = KuvaFxDirector.camDist(c);
        // 贴脸打的时候收小一点，不然整屏都是火
        float e = EXPLOSION_EXTENT * (0.68F + 0.32F * Mth.clamp((float) (dist - 2.0D) / 4.0F, 0.0F, 1.0F));
        // 爆心在身体里，火团会被身体挡掉大半，往镜头这边挪出来
        Camera cam = KuvaFxDirector.camera();
        if (victim != null && cam != null) {
            double out = Math.min(victim.getBbWidth() * 0.5D + 0.35D, dist * 0.3D);
            c = c.add(cam.getPosition().subtract(c).normalize().scale(out));
        }
        if (chained) {
            BlastShapes.blast(c, e * 0.6F).fire(4, 0.26F, 0.5F, 0.1F, 0.4F, 250, 0, 25, 0).tongues(3, 0.7F, 0.0F, 0.8F, 0.13F, 140).add();
        } else if (!geo) {
            BlastShapes.blast(c, e * 0.8F).core().star(0.45F, 60).fire(5, 0.3F, 0.6F, 0.12F, 0.42F, 310, 0, 30, 0).add();
        } else {
            BlastShapes.blast(foot, e).core().scorch(0.36F, 1000, 0.65F)
                    .ring(300, 0.5F, 0xFFE8D0, MAIN[EXPLOSION], 0.9F)
                    .dust(10, 0.72F, 0.2F, 340, 0x8A7468, 0.75F).add();
            BlastShapes.blast(c, e).core().star(0.5F, 70)
                    .fire(10, 0.42F, 0.7F, 0.14F, 0.4F, 430, 0, 50, 0)
                    .tongues(9, 0.9F, -0.1F, 0.9F, 0.14F, 220)
                    .smoke(4, 0.24F, 0.2F, 0.4F, 0.36F, 230, 600, 0x3E3A3E, 0.85F)
                    .chunks(5, 0.75F, 0.18F, 0x4A464C).add();
        }
        for (int i = 0, k = n(chained ? 5 : 9); i < k; i++) {
            Vec3 v = new Vec3(rnd(1.0D), rnd(1.0D) + 0.35D, rnd(1.0D)).normalize().scale(0.22D + RANDOM.nextDouble() * 0.16D);
            float len = 0.35F + RANDOM.nextFloat() * 0.35F;
            KuvaParticles.spark(c.x, c.y, c.z).vel(v.x, v.y, v.z).drag(0.86F).gravity(0.05F).color(CORE[EXPLOSION])
                    .color2(MAIN[EXPLOSION]).size(len, len * 0.25F).orient(KuvaParticles.Orient.VELOCITY)
                    .life(7 + RANDOM.nextInt(6)).spawn();
        }
    }

    /** 病毒：5 个泡泡 + 一团暗光；描边闪在状态层 */
    private static void virus(Vec3 c) {
        for (int i = 0, k = n(5); i < k; i++) {
            KuvaParticles.bubble(c.x + rnd(0.25D), c.y + rnd(0.3D), c.z + rnd(0.25D)).vel(rnd(0.02D), 0.012D, rnd(0.02D))
                    .color(MAIN[VIRUS]).alpha(0.85F).size(0.09F, 0.12F).variant(RANDOM.nextInt(4)).life(16).spawn();
        }
        KuvaParticles.glow(c.x, c.y, c.z).color(DARK[VIRUS]).alpha(0.4F).size(0.35F, 0.45F).life(8).spawn();
    }

    /** 病毒的双螺旋：两股各 4 个光点在 400 ms 里绕着受击者转一圈上升（合计 14 / 0） */
    private static void virusHelix(Entity victim, Vec3 c, FxTimeline tl) {
        float bh = victim != null ? victim.getBbHeight() : 1.8F;
        double base = victim != null ? victim.getY() + bh * 0.15D : c.y - 0.5D;
        double h = Math.max(0.8D, bh * 0.7D);
        double off = RANDOM.nextDouble() * Math.PI * 2.0D;
        int per = n(4);
        tl.every(0, 350, 50, step -> {
            int i = step / 50;
            if (i >= per) {
                return;
            }
            double t = (double) i / Math.max(1, per - 1);
            double cx = victim != null ? victim.getX() : c.x;
            double cz = victim != null ? victim.getZ() : c.z;
            for (int s = 0; s < 2; s++) {
                double a = off + s * Math.PI + t * Math.PI * 2.0D;
                KuvaParticles.mote(cx + Math.cos(a) * 0.4D, base + t * h, cz + Math.sin(a) * 0.4D)
                        .vel(0.0D, 0.01D, 0.0D).color(CORE[VIRUS]).color2(MAIN[VIRUS]).alpha(0.9F).size(0.08F, 0.05F)
                        .life(10).spawn();
            }
        });
    }
}
