package pers.roinflam.kuvalich.client.sound;

import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import paulscode.sound.SoundSystem;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 混音器
 *
 * <ul>
 *   <li><b>主角让位</b>：声源 32 格内有 S 级演出在跑时，B / C 档的声音压到一半（−6 dB），约 0.15 s 内平滑过去，
 *       演出结束再平滑回来。本模组客户端放的声音（{@link KuvaSoundInstance}）每 tick 向 {@link #gain} 要这个值；
 *       服务端放的本模组声音（玄骸 / 奴仆的环境、受击、脚步，机器方块）按 B 档算，在音量混入点直接乘。</li>
 *   <li><b>命中闪避</b>：命中总线放本地玩家的主音时登记 {@link #duckVictim}，这段时间里那只实体身上的受击声压一半。</li>
 *   <li><b>全局压混</b>：{@link #duck} / {@link #release} 把<b>除豁免以外的所有声音</b>（原版环境声、怪叫、音乐、别的模组、
 *       本模组的其它声音）一起压低，用在怜悯之击特写这种「世界一下子静下去」的时刻。
 *       <ul>
 *         <li>每个 key 各自有一条增益曲线：同一个 key 再调 {@code duck} 就是从当前值改去新目标；</li>
 *         <li>多个 key 同时压时取<b>最低</b>的那个，不叠乘（两处都压 −12 dB 结果还是 −12 dB）；</li>
 *         <li>豁免按声音事件 id 的前缀：{@code kuvalich:mercy.*}、{@code kuvalich:requiem.*}、{@code kuvalich:ui.comm.*}，
 *             处决本身的声音、安魂的声音和通讯声照原音量；</li>
 *         <li>原版只在开播时、以及会 tick 的声音每 tick 重算音量，所以增益变化期间每个客户端 tick 让声音管理器把所有在播的声音
 *             重算一遍（{@code updateSourceVolume} 对非主音量类别就是这么做的），已经在播的雨声、音乐也会跟着变小；增益不变时不刷；</li>
 *         <li>关掉「屏幕效果」时整套不生效。</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>所有声音的最终音量都在声音引擎的音量计算出口乘上 {@link #gainFor}（{@code MixinSoundEngineMixer}）。
 * 时间走导演的单调时钟，游戏暂停时曲线也停。</p>
 *
 * <p>1.12.2：不注入。本模组的实例在 {@link KuvaSoundInstance#getVolume} 里乘；别的声音不换对象（原版按对象认音乐、唱片还在不在放），
 * 每个客户端 tick 末尾遍历声音管理器里在放的声音，直接改声音系统里那个声道的音量。新开播的别的声音头一个 tick 是原音量。</p>
 *
 * <p>自己订阅事件的客户端类必须写 {@code side = CLIENT}，不然专用服上照样会被扫描登记，
 * 一加载就因为客户端类不存在而崩。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class KuvaMixer {

    /** 被主角压制时的倍数 */
    private static final float HERO_DUCK = 0.5F;
    /** 每 tick 往目标增益走的比例（3 tick ≈ 0.15 s 走完） */
    private static final float SMOOTH_STEP = 1.0F / 3.0F;
    /** 受击声被闪避时的倍数 */
    private static final float VICTIM_DUCK = 0.5F;
    /** 受击声离被闪避的实体多近算它的（格²） */
    private static final double VICTIM_RADIUS_SQ = 2.0D * 2.0D;
    /** 压混最多压到多少分贝（再低原版会把音量当成 0 直接停掉声音） */
    private static final float MIN_DB = -60.0F;
    /** 增益变化小于这个就不再刷新在播的声音 */
    private static final float REFRESH_EPS = 1.0E-3F;

    private static final String HITSTOP_KEY = "mercy.hitstop";
    /** 顿帧时环境声压多少；特写那次 −12 dB 在刀捅完之后才压，和它不重叠 */
    private static final float HITSTOP_WORLD_DB = -8.0F;
    /** 顿帧时处决自己的其它声音（挥刀尾巴、上一刀的余音）压到这个倍数，约 −6 dB */
    private static final float HITSTOP_SELF_GAIN = 0.5F;
    private static final int HITSTOP_MIN_MS = 60;
    private static final int HITSTOP_RELEASE_MS = 150;
    private static int dipGroup = -1;
    private static long dipUntil;

    private static final Map<KuvaSoundInstance, float[]> CURRENT = new WeakHashMap<>();
    private static final Int2LongOpenHashMap DUCKED = new Int2LongOpenHashMap();

    /** 全局压混的各个 key，按加入顺序 */
    private static final List<Duck> DUCKS = new ArrayList<>();
    /** 这一 tick 算好的全局压混倍数（1 = 不压），混入点直接读 */
    private static float globalGain = 1.0F;
    /** 上一次刷新在播声音时用的倍数 */
    private static float appliedGain = 1.0F;
    /** 调试命令用：还要往日志里记几个 tick 的音量变化 */
    private static int traceLeft;
    private static int traceTick = -1;
    private static int tickCount;

    private KuvaMixer() {
    }

    /** 一个 key 的压混曲线：在分贝上从 fromDb 线性走到 toDb */
    private static final class Duck {
        final String key;
        float fromDb;
        float toDb;
        long startMs;
        int durMs;
        boolean releasing;

        Duck(String key) {
            this.key = key;
        }

        float dbAt(long now) {
            if (durMs <= 0) {
                return toDb;
            }
            float t = Mth.clamp((now - startMs) / (float) durMs, 0.0F, 1.0F);
            return fromDb + (toDb - fromDb) * t;
        }

        boolean finished(long now) {
            return releasing && now - startMs >= durMs;
        }
    }

    // ==================== 主角让位、命中闪避 ====================

    /** 这个实例此刻的增益（0~1 的倍数），不含全局压混（那部分在混入点另乘） */
    public static float gain(KuvaSoundInstance sound) {
        FxTier tier = sound.tier();
        float target = 1.0F;
        if ((tier == FxTier.B || tier == FxTier.C) && !sound.isRelative()
                && KuvaFxDirector.heroActiveNear(sound.getXPosF(), sound.getYPosF(), sound.getZPosF())) {
            target = HERO_DUCK;
        }
        float[] cur = CURRENT.computeIfAbsent(sound, s -> new float[]{-1.0F});
        if (cur[0] < 0.0F) {
            cur[0] = target;
        } else if (cur[0] != target) {
            float step = (1.0F - HERO_DUCK) * SMOOTH_STEP;
            cur[0] = cur[0] < target ? Math.min(target, cur[0] + step) : Math.max(target, cur[0] - step);
        }
        return cur[0];
    }

    /** 命中总线放本地玩家的主音时调：{@code ms} 毫秒内这只实体的受击声压低 */
    public static void duckVictim(int entityId, int ms) {
        if (DUCKED.size() > 64) {
            long now = KuvaFxDirector.clockMs();
            DUCKED.int2LongEntrySet().removeIf(e -> e.getLongValue() < now);
        }
        DUCKED.put(entityId, KuvaFxDirector.clockMs() + ms);
    }

    /** 这只实体的受击声此刻是否该压低 */
    public static boolean isVictimDucked(int entityId) {
        return DUCKED.get(entityId) > KuvaFxDirector.clockMs();
    }

    // ==================== 全局压混 ====================

    /**
     * 全局压混：把除豁免之外的所有声音压低 {@code gainDb} 分贝（负数），{@code attackMs} 毫秒内走到位。
     * 同一个 {@code key} 再调就是从当前值改去新目标；多个 key 同时压时取最低的，不叠乘
     */
    public static void duck(String key, float gainDb, int attackMs) {
        long now = KuvaFxDirector.clockMs();
        Duck d = find(key);
        if (d == null) {
            d = new Duck(key);
            d.fromDb = 0.0F;
            DUCKS.add(d);
        } else {
            d.fromDb = d.dbAt(now);
        }
        d.toDb = Mth.clamp(gainDb, MIN_DB, 0.0F);
        d.startMs = now;
        d.durMs = Math.max(0, attackMs);
        d.releasing = false;
    }

    /** 放开某个 key 的压混，{@code releaseMs} 毫秒内回到原音量；这个 key 没在压就什么都不做 */
    public static void release(String key, int releaseMs) {
        Duck d = find(key);
        if (d == null) {
            return;
        }
        long now = KuvaFxDirector.clockMs();
        d.fromDb = d.dbAt(now);
        d.toDb = 0.0F;
        d.startMs = now;
        d.durMs = Math.max(0, releaseMs);
        d.releasing = true;
    }

    /**
     * 处决顿帧：环境声在全局压混上再压一档，处决自己的其它声音也压低；这一刀刺入那几层（{@code group} 相同的）照原音量。
     * 当场刷新一次在播的声音：顿帧只有几十毫秒，等下一个 tick 就过去了
     */
    public static void hitstop(int group, int holdMs) {
        if (!EffectsDisplayConfig.screenEffects()) {
            return;
        }
        long now = KuvaFxDirector.clockMs();
        dipGroup = group;
        // 声音每 tick 才重算一次音量，比一个 tick 还短的停顿可能一次都压不上
        dipUntil = now + Math.max(holdMs, HITSTOP_MIN_MS);
        duck(HITSTOP_KEY, HITSTOP_WORLD_DB, 0);
        refreshNow();
    }

    /** 处决自己的声音在顿帧里的倍数 */
    private static float hitstopDip(ISound sound) {
        if (dipGroup < 0 || !(sound instanceof KuvaSoundInstance k) || k.hitstopGroup() == dipGroup) {
            return 1.0F;
        }
        long r = KuvaFxDirector.clockMs() - dipUntil;
        if (r < 0L) {
            return HITSTOP_SELF_GAIN;
        }
        if (r >= HITSTOP_RELEASE_MS) {
            return 1.0F;
        }
        return HITSTOP_SELF_GAIN + (1.0F - HITSTOP_SELF_GAIN) * (r / (float) HITSTOP_RELEASE_MS);
    }

    private static void refreshNow() {
        globalGain = computeGlobal();
        appliedGain = globalGain;
        applyToPlaying(true);
    }

    /** 调试：接下来 {@code n} 个客户端 tick 里，每 tick 把第一次被混音器改动的音量前后值打进日志 */
    public static void traceNext(int n) {
        traceLeft = Math.max(0, n);
        traceTick = -1;
    }

    /** 混入点用：这次要不要记日志 */
    public static boolean tracing() {
        return traceLeft > 0;
    }

    /** 混入点用：记一次音量计算前后的值（每 tick 只记第一次） */
    public static void trace(ISound sound, float before, float after) {
        if (traceLeft <= 0 || before == after || traceTick == tickCount) {
            return;
        }
        traceTick = tickCount;
        traceLeft--;
        LogUtil.info("[KuvaMixer] " + sound.getSoundLocation() + " (" + sound.getCategory().getName() + ") calculateVolume "
                + String.format("%.4f -> %.4f", before, after));
    }

    /** 全局压混此刻的倍数（1 = 不压）；调试叠层显示用 */
    public static float globalGain() {
        return globalGain;
    }

    /** 此刻在压的 key，逗号隔开；没有就是 "-"（调试叠层显示用） */
    public static String activeKeys() {
        if (DUCKS.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (Duck d : DUCKS) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(d.key);
        }
        return sb.toString();
    }

    /**
     * 混音器对这个声音的线性倍数，1 = 不变；声音引擎每次算音量时都乘它
     *
     * <ul>
     *   <li>全局压混：不在豁免前缀里的声音乘当前的压混倍数；</li>
     *   <li>服务端放的本模组声音（不是 {@link KuvaSoundInstance} 的）：附近有 S 级演出时压一半；
     *       受击声离一只被闪避的实体很近时再压一半。客户端自己放的那些已经在 {@link #gain} 里算过。</li>
     * </ul>
     */
    public static float gainFor(ISound sound) {
        ResourceLocation loc = sound.getSoundLocation();
        boolean ours = Reference.MOD_ID.equals(loc.getResourceDomain());
        float g = 1.0F;
        boolean exempt = ours && isExempt(loc.getResourcePath());
        if (globalGain < 1.0F && !exempt) {
            g = globalGain;
        }
        if (exempt && dipGroup >= 0) {
            g *= hitstopDip(sound);
        }
        // 1.12.2 的声音没有「相对听者」，不是本模组实例的都按定位声算
        if (ours && !(sound instanceof KuvaSoundInstance)) {
            double x = sound.getXPosF(), y = sound.getYPosF(), z = sound.getZPosF();
            if (KuvaFxDirector.heroActiveNear(x, y, z)) {
                g *= HERO_DUCK;
            }
            if (!DUCKED.isEmpty() && loc.getResourcePath().contains("hurt") && nearDuckedVictim(x, y, z)) {
                g *= VICTIM_DUCK;
            }
        }
        return g;
    }

    private static boolean isExempt(String path) {
        return path.startsWith("mercy.") || path.startsWith("requiem.") || path.startsWith("ui.comm.");
    }

    private static boolean nearDuckedVictim(double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            return false;
        }
        long now = KuvaFxDirector.clockMs();
        ObjectIterator<Int2LongMap.Entry> it = DUCKED.int2LongEntrySet().fastIterator();
        while (it.hasNext()) {
            Int2LongMap.Entry e = it.next();
            if (e.getLongValue() <= now) {
                continue;
            }
            Entity ent = mc.world.getEntityByID(e.getIntKey());
            if (ent != null && ent.getDistanceSq(x, y - ent.height * 0.5D, z) <= VICTIM_RADIUS_SQ) {
                return true;
            }
        }
        return false;
    }

    private static Duck find(String key) {
        for (int i = 0, n = DUCKS.size(); i < n; i++) {
            Duck d = DUCKS.get(i);
            if (d.key.equals(key)) {
                return d;
            }
        }
        return null;
    }

    /** 按导演时钟重算全局压混倍数；放完的 key 删掉 */
    private static float computeGlobal() {
        if (DUCKS.isEmpty()) {
            return 1.0F;
        }
        long now = KuvaFxDirector.clockMs();
        float lowestDb = 0.0F;
        Iterator<Duck> it = DUCKS.iterator();
        while (it.hasNext()) {
            Duck d = it.next();
            if (d.finished(now)) {
                it.remove();
                continue;
            }
            lowestDb = Math.min(lowestDb, d.dbAt(now));
        }
        if (!EffectsDisplayConfig.screenEffects()) {
            return 1.0F;
        }
        return lowestDb >= 0.0F ? 1.0F : (float) Math.pow(10.0D, lowestDb / 20.0D);
    }

    /**
     * 每个客户端 tick 末尾：更新全局压混倍数；变了就让声音管理器把在播的声音全部重算一次音量。
     * 离开世界时全部放开
     */
    @SubscribeEvent(order = 1)
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        tickCount++;
        if (mc.world == null) {
            DUCKS.clear();
            DUCKED.clear();
        }
        boolean dipping = false;
        if (dipGroup >= 0) {
            long r = KuvaFxDirector.clockMs() - dipUntil;
            if (r >= 0L && find(HITSTOP_KEY) != null && !find(HITSTOP_KEY).releasing) {
                release(HITSTOP_KEY, HITSTOP_RELEASE_MS);
            }
            if (r >= HITSTOP_RELEASE_MS || mc.world == null) {
                dipGroup = -1;
            }
            // 收尾那一 tick 也要刷，不然最后一档压低会留在在播的声音上
            dipping = true;
        }
        globalGain = computeGlobal();
        boolean refresh = false;
        if (dipping || Math.abs(globalGain - appliedGain) > REFRESH_EPS || (globalGain == 1.0F && appliedGain != 1.0F)) {
            appliedGain = globalGain;
            refresh = true;
        }
        applyToPlaying(refresh);
    }

    // ==================== 1.12.2：改在放的声音 ====================

    private static final Field SOUND_MANAGER = Reflect.fieldOrNull(SoundHandler.class, "sndManager", "field_147694_f");
    private static final Field PLAYING = Reflect.fieldOrNull(SoundManager.class, "playingSounds", "field_148629_h");
    private static final Field SYSTEM = Reflect.fieldOrNull(SoundManager.class, "sndSystem", "field_148620_e");
    private static final Field LOADED = Reflect.fieldOrNull(SoundManager.class, "loaded", "field_148617_f");
    /** 已经按开播算过一次的声道 */
    private static final Set<String> SEEN = new HashSet<>();
    private static boolean applyFailed;

    /**
     * 照 1.20.1 什么时候重算音量来改：{@code refreshAll} 时（增益变了）全部在放的声音重算；平时只改会 tick 的
     * （原版每 tick 把它们的音量写回没乘增益的值）和刚开播的。本模组实例的增益已经在它自己的音量里，平时不用管
     */
    private static void applyToPlaying(boolean refreshAll) {
        if (applyFailed || SOUND_MANAGER == null || PLAYING == null || SYSTEM == null || LOADED == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            SoundManager manager = Reflect.get(SOUND_MANAGER, mc.getSoundHandler());
            if (manager == null || !Boolean.TRUE.equals(Reflect.get(LOADED, manager))) {
                return;
            }
            Map<String, ISound> playing = Reflect.get(PLAYING, manager);
            SoundSystem system = Reflect.get(SYSTEM, manager);
            if (playing == null || system == null) {
                return;
            }
            SEEN.retainAll(playing.keySet());
            for (Map.Entry<String, ISound> e : playing.entrySet()) {
                String channel = e.getKey();
                ISound sound = e.getValue();
                boolean first = SEEN.add(channel);
                if (sound instanceof KuvaSoundInstance) {
                    if (refreshAll) {
                        system.setVolume(channel, clampedVolume(mc, sound, sound.getVolume()));
                    }
                    continue;
                }
                if (!refreshAll && !first && !(sound instanceof ITickableSound)) {
                    continue;
                }
                float g = gainFor(sound);
                if (g == 1.0F && !refreshAll) {
                    continue;
                }
                float before = clampedVolume(mc, sound, sound.getVolume());
                float v = before * g;
                if (tracing()) {
                    trace(sound, before, v);
                }
                system.setVolume(channel, v);
            }
        } catch (RuntimeException ex) {
            applyFailed = true;
            LogUtil.error("改不了在放的声音的音量，处决时的压混对别的声音不再生效", ex);
        }
    }

    /** 同原版 {@code SoundManager.getClampedVolume}（私有） */
    private static float clampedVolume(Minecraft mc, ISound sound, float volume) {
        SoundCategory category = sound.getCategory();
        float level = category != null && category != SoundCategory.MASTER ? mc.gameSettings.getSoundLevel(category) : 1.0F;
        return Mth.clamp(volume * level, 0.0F, 1.0F);
    }
}
