package pers.roinflam.kuvalich.base.entity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;

/**
 * 玄骸 / 奴仆的近战：追击照原版 {@link MeleeAttackGoal}，出手拆成三步
 *
 * <ol>
 *   <li><b>起势</b>：冷却快好了、目标进了「够得着的距离 + {@value #READY_MARGIN} 格」，同步数据 STRIKE_READY 置上，
 *   客户端摆出蓄力姿势（追上来的路上就摆好）；</li>
 *   <li><b>挥臂</b>：起势摆到位了（玄骸通用动作 11 tick，奴仆 8 tick，重武器更久）、冷却好了、目标够得着，发挥臂包，客户端从这一刻起播出手动画；</li>
 *   <li><b>落刀</b>：挥臂后隔几 tick 才结算伤害，受击变红、击退、命中声落在刀到的那一帧。
 *   通用动作 3 tick；玄骸按手里的武器分（{@link KuvaArms}），锤 6 tick、双手大剑 5 tick。</li>
 * </ol>
 *
 * <p>原版挥臂和伤害在同一 tick，客户端先看到目标变红、刀后到。通用动作的冷却还是 20 tick；重武器收招慢，
 * 冷却按 {@link KuvaArms#interval} 拉长，单下伤害同比例加。
 * 落刀时目标已经退出范围（比原版多宽容 {@value #HIT_SLACK} 格）就算砍空，冷却照算。</p>
 */
public class KuvaMeleeGoal extends MeleeAttackGoal {

    /** 落刀时比原版够得着的距离多宽容几格（挥臂那一 tick 还够得着，这 3 tick 里被挤开一点不算躲开） */
    private static final double HIT_SLACK = 0.5D;
    /** 够得着的距离外再加几格就开始起势 */
    private static final double READY_MARGIN = 1.5D;

    private final AbstractKuva kuva;
    private final boolean lich;
    private int readyTicks;
    /** 原版冷却只有 20 tick，重武器多出来的那几 tick 记在这里，原版的走完了再走它 */
    private int rest;
    /** 挥臂后还剩几 tick 落刀，0 = 没有挥出去的刀 */
    private int strikeIn;
    @Nullable
    private LivingEntity strikeTarget;

    public KuvaMeleeGoal(AbstractKuva kuva, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(kuva, speedModifier, followingTargetEvenIfNotSeen);
        this.kuva = kuva;
        this.lich = kuva instanceof KuvaMasterEntity;
    }

    @Override
    public void start() {
        super.start();
        this.rest = 0;
    }

    @Override
    public void stop() {
        // 挥出去还没落的那一刀先结算掉（目标还活着、还够得着），被别的目标抢走控制权时不至于白挥
        if (this.strikeIn > 0) {
            land();
        }
        super.stop();
        this.readyTicks = 0;
        this.kuva.setStrikeReady(false);
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.strikeIn > 0) {
            if (--this.strikeIn == 0) {
                land();
            }
            return;
        }
        double distSqr = this.mob.distanceToSqr(target.position());
        if (this.rest > 0 && this.isTimeToAttack()) {
            this.rest--;
        }
        KuvaArms arms = KuvaArms.of(this.kuva);
        // 冷却还剩这么多 tick 时开始起势，至少摆够少一 tick 才挥：客户端的蓄力片段要这么久才摆到位。
        // 奴仆、幼体的蓄力片段 0.38～0.41 s，比玄骸的通用动作短
        int readyLead = this.lich ? arms.readyLead() : 9;
        double reachSqr = reachSqr(target);
        double near = Math.sqrt(reachSqr) + READY_MARGIN;
        int cooldown = this.getTicksUntilNextAttack() + this.rest;
        boolean ready = distSqr <= near * near && cooldown <= readyLead;
        this.readyTicks = ready ? this.readyTicks + 1 : 0;
        this.kuva.setStrikeReady(ready);
        if (ready && this.readyTicks >= readyLead - 1 && distSqr <= reachSqr && cooldown <= 0) {
            this.resetAttackCooldown();
            this.rest = Math.max(0, arms.interval - 20);
            this.mob.swing(InteractionHand.MAIN_HAND);
            this.kuva.setStrikeReady(false);
            this.readyTicks = 0;
            this.strikeIn = arms.strikeDelay;
            this.strikeTarget = target;
        }
    }

    /** 落刀：挥臂时的那个目标还活着、还在范围里才结算 */
    private void land() {
        LivingEntity target = this.strikeTarget;
        this.strikeIn = 0;
        this.strikeTarget = null;
        if (target == null || !target.isAlive() || !this.kuva.isAlive()) {
            return;
        }
        double reach = Math.sqrt(reachSqr(target)) + HIT_SLACK;
        if (this.mob.distanceToSqr(target.position()) <= reach * reach) {
            this.mob.doHurtTarget(target);
        }
    }

    // 1.21.1 原版改成攻击判定框相交、还要求看得见目标；这里照 1.20.1 按两边宽度算距离，够得着的范围和出手时机不变
    private double reachSqr(LivingEntity target) {
        float width = this.mob.getBbWidth();
        return width * 2.0F * width * 2.0F + target.getBbWidth();
    }
}
