package pers.roinflam.kuvalich.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.utils.Reference;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;

/**
 * 本模组客户端放的每个声音都用这个实例
 *
 * <p>和原版 {@code SimpleSoundInstance} 的区别是每个 tick 重新算音量：{@code 基础音量 × 混音增益 × 淡出系数}。
 * 声音引擎对 tickable 的声音每个 tick 都会重新读音量、音高和位置（原版机制），所以混音让位、淡出、跟随实体都只要改字段。
 * 时间按 tick 数算（每 tick 50 ms），游戏暂停时声音引擎不跑 tick，计时也就跟着停。</p>
 *
 * <p>衰减距离由 {@code sounds.json} 的 {@code attenuation_distance} 决定，听得见的范围是
 * {@code attenuation_distance × max(开始播放时的音量, 1)}，所以大事件把距离写在 sounds.json 里、代码音量保持 ≤ 1。
 * 1.12.2：衰减距离在 {@code sound_ranges.json}，见 {@link SoundRanges}。</p>
 */
public class KuvaSoundInstance extends MovingSound {

    /** 一个 tick 的毫秒数 */
    private static final int TICK_MS = 50;
    /** 淡入的声音开播时报的音量：1.12.2 遇到 0 音量直接不放 */
    private static final float SILENT_START = 1.0E-5F;

    private float baseVolume;
    private float basePitch;
    private FxTier tier = FxTier.B;
    private Entity follow;
    private boolean followHead;
    /** 1.12.2 的声音没有「相对听者」，每 tick 把位置挪到听者身上 */
    private boolean relative;
    /** 开播那一次读音量时报扩过范围的值（只给声音管理器算衰减距离用） */
    private boolean reportRange;

    /** 已经过的 tick 数 */
    private int age;
    /** 到这个 tick 数就停；小于 0 = 不限 */
    private int stopAtAge = -1;
    /** 淡出开始的 tick 数；小于 0 = 没在淡出 */
    private int fadeStartAge = -1;
    private int fadeTicks;
    /** 淡入用多少个 tick；0 = 不淡入 */
    private int fadeInTicks;
    /** 声音变体从 1 起，0 表示按 sounds.json 抽取。 */
    private int variantIndex;
    private int hitstopGroup = -1;

    /**
     * @param volume 基础音量
     * @param pitch  音高
     */
    protected KuvaSoundInstance(ResourceLocation location, SoundCategory source, float volume, float pitch) {
        super(new SoundEvent(location), source);
        this.baseVolume = volume;
        this.basePitch = pitch;
        this.volume = volume;
        this.pitch = pitch;
    }

    /** 世界声 / 界面声的统一创建入口，位置、衰减方式、是否相对听者由 {@link KuvaSoundPlayer} 的几个方法填 */
    static KuvaSoundInstance create(SoundEvent event, SoundCategory source, float volume, float pitch) {
        return new KuvaSoundInstance(event.getSoundName(), source, volume, pitch);
    }

    /**
     * 复制一个别处创建的声音实例（位置、类别、音量、音高、衰减、是否相对听者、循环、延迟都照抄），
     * 用来把服务端放的本模组声音换成可以被混音器调音量的版本。原实例如果是自己会 tick 的（跟着实体动之类）会丢掉那部分行为
     */
    public static KuvaSoundInstance copyOf(ISound orig) {
        KuvaSoundInstance c = new KuvaSoundInstance(orig.getSoundLocation(), orig.getCategory(),
                orig.getVolume(), orig.getPitch());
        c.xPosF = orig.getXPosF();
        c.yPosF = orig.getYPosF();
        c.zPosF = orig.getZPosF();
        c.attenuationType = orig.getAttenuationType();
        c.relative = orig instanceof KuvaSoundInstance && ((KuvaSoundInstance) orig).relative;
        c.repeat = orig.canRepeat();
        c.repeatDelay = orig.getRepeatDelay();
        return c;
    }

    // ==================== 链式设置 ====================

    /** 档位（混音器据此决定谁让谁），默认 B */
    public KuvaSoundInstance tier(FxTier t) {
        this.tier = t;
        return this;
    }

    public FxTier tier() {
        return tier;
    }

    /** 处决里属于第几刀刺入那一下（顿帧压混时同一刀的这几层不压）；−1 = 不属于 */
    public KuvaSoundInstance hitstopGroup(int group) {
        this.hitstopGroup = group;
        return this;
    }

    public int hitstopGroup() {
        return hitstopGroup;
    }

    /** 定位（世界声） */
    public KuvaSoundInstance position(Vec3d p) {
        this.xPosF = (float) p.x;
        this.yPosF = (float) p.y;
        this.zPosF = (float) p.z;
        return this;
    }

    /** 声音位置每 tick 跟着实体走（取身体中心）；实体没了就停在最后的位置 */
    public KuvaSoundInstance follow(Entity e) {
        this.follow = e;
        this.followHead = false;
        return this;
    }

    /** 循环播放（要靠 {@link #stopAfter} 或 {@link #end} 结束） */
    public KuvaSoundInstance loop(boolean loop) {
        this.repeat = loop;
        return this;
    }

    /** 衰减方式：不衰减（W∞ 和界面声用） */
    KuvaSoundInstance noAttenuation() {
        this.attenuationType = ISound.AttenuationType.NONE;
        return this;
    }

    /** 不定位，相对听者（界面声用） */
    KuvaSoundInstance relativeToListener() {
        this.relative = true;
        this.attenuationType = ISound.AttenuationType.NONE;
        moveToListener();
        return this;
    }

    public boolean isRelative() {
        return relative;
    }

    /** 改基础音量（比如倒地低鸣随剩余时间线性降） */
    public void setBaseVolume(float v) {
        this.baseVolume = v;
    }

    public float baseVolume() {
        return baseVolume;
    }

    public void setBasePitch(float p) {
        this.basePitch = p;
    }

    // ==================== 结束方式 ====================

    /** 从现在起 {@code ms} 毫秒后掐掉（按 tick 取整，至少 1 tick） */
    public KuvaSoundInstance stopAfter(int ms) {
        this.stopAtAge = age + Math.max(1, Math.round(ms / (float) TICK_MS));
        return this;
    }

    /** 从现在起 {@code ms} 毫秒内线性淡到 0 再掐掉（指南开场被跳过时用来掐掉已烘进文件的后半段） */
    public KuvaSoundInstance fadeOut(int ms) {
        this.fadeStartAge = age;
        this.fadeTicks = Math.max(1, Math.round(ms / (float) TICK_MS));
        return this;
    }

    /**
     * 开头 {@code ms} 毫秒内音量从 0 线性涨到目标（按 tick 取整，至少 1 tick）。
     * 循环底噪进出界面时用，免得一开就是满音量
     */
    public KuvaSoundInstance fadeIn(int ms) {
        this.fadeInTicks = Math.max(1, Math.round(ms / (float) TICK_MS));
        this.volume = 0.0F;
        return this;
    }

    /**
     * 指定当前事件目录下的第 {@code index} 个声音文件。
     * 声音管理器里同一个事件的几个文件挂在一张私有的权重表里，取不到某一个，
     * 所以这里在解析完事件之后直接换成指定文件。{@code index} 不大于 0 时照常按 sounds.json 抽
     */
    public KuvaSoundInstance variant(int index) {
        this.variantIndex = index;
        return this;
    }

    @Override
    public SoundEventAccessor createAccessor(SoundHandler manager) {
        SoundEventAccessor events = super.createAccessor(manager);
        if (events != null && variantIndex > 0 && sound != SoundHandler.MISSING_SOUND) {
            String dir = positionedSoundLocation.getResourceDomain() + ":"
                    + positionedSoundLocation.getResourcePath().replace('.', '/') + "/";
            // 尊重资源包重定向，同时保留原事件的音量和流式设置。
            if (sound.getSoundLocation().toString().startsWith(dir)) {
                this.sound = new Sound(dir + variantIndex, sound.getVolume(), sound.getPitch(), sound.getWeight(),
                        Sound.Type.FILE, sound.isStreaming());
            }
        }
        // 声音管理器解析完事件紧接着读一次音量算衰减距离，再读一次才是真正的音量
        reportRange = events != null;
        return events;
    }

    /**
     * 1.20.1 在声音引擎的音量出口乘混音增益；1.12.2 不注入，在这里乘。
     * 带淡入的声音开播那一刻音量是 0，原版遇到音量为 0 的声音会直接跳过不放（之后也不会再起），
     * 所以淡入的声音报一个听不见的保底值，之后每 tick 再把音量涨上去
     */
    @Override
    public float getVolume() {
        float raw = super.getVolume();
        if (reportRange) {
            reportRange = false;
            ResourceLocation id = getSoundLocation();
            if (Reference.MOD_ID.equals(id.getResourceDomain())) {
                float range = SoundRanges.rangeOf(id.getResourcePath());
                if (range > SoundRanges.BASE_RANGE) {
                    return Math.max(raw, 1.0F) * range / SoundRanges.BASE_RANGE;
                }
            }
        }
        float before = raw;
        float v = raw * KuvaMixer.gainFor(this);
        if (v != before && KuvaMixer.tracing()) {
            KuvaMixer.trace(this, before, v);
        }
        if (v <= 0.0F && fadeInTicks > 0) {
            v = SILENT_START;
        }
        return v;
    }

    /** 立刻结束 */
    public void end() {
        stop();
    }

    private void stop() {
        this.donePlaying = true;
    }

    private void moveToListener() {
        Entity view = Minecraft.getMinecraft().getRenderViewEntity();
        if (view != null) {
            this.xPosF = (float) view.posX;
            this.yPosF = (float) (view.posY + view.getEyeHeight());
            this.zPosF = (float) view.posZ;
        }
    }

    // ==================== 每 tick ====================

    @Override
    public void update() {
        age++;
        if (stopAtAge >= 0 && age >= stopAtAge) {
            stop();
            return;
        }
        if (follow != null && !isRemoved(follow)) {
            this.xPosF = (float) follow.posX;
            this.yPosF = (float) (follow.posY + follow.height * 0.5D);
            this.zPosF = (float) follow.posZ;
        } else if (relative) {
            moveToListener();
        }
        float fade = 1.0F;
        if (fadeStartAge >= 0) {
            float k = (age - fadeStartAge) / (float) fadeTicks;
            if (k >= 1.0F) {
                stop();
                return;
            }
            fade = 1.0F - k;
        }
        float in = fadeInTicks > 0 ? Math.min(1.0F, age / (float) fadeInTicks) : 1.0F;
        this.volume = baseVolume * KuvaMixer.gain(this) * fade * in;
        this.pitch = basePitch;
    }
}
