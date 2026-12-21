package pers.roinflam.kuvalich.base.entity;

import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;

/**
 * 数字和生成动画的脚本里那张 ARMS 表是同一份，改一边要改另一边。
 * 奴仆、幼体和空手的玄骸用 {@link #BARE}。
 */
public enum KuvaArms {
    BARE(null, 3, 520, 780, 3, 20),
    SWORD("sword", 2, 420, 700, 3, 20),
    RAPIER("rapier", 2, 380, 640, 3, 20),
    GREAT("great", 2, 580, 930, 5, 26),
    HAMMER("hammer", 2, 640, 1030, 6, 28),
    POLE("pole", 2, 500, 830, 4, 24),
    SCYTHE("scythe", 2, 520, 860, 4, 24),
    SAW("saw", 2, 460, 930, 4, 24),
    /** 手里是枪，贴身时用枪托顶 */
    BUTT("butt", 1, 360, 580, 3, 20);

    /** 片段名里的那一段（ready_xxx_1 / attack_xxx_1），null = 通用的 a / b / c */
    public final String clip;
    public final int variants;
    /** 蓄力片段摆到位要多久（毫秒） */
    public final int readyMs;
    /** 出手片段到这一刻已经收回站姿（毫秒） */
    public final int attackMs;
    /** 挥臂后几 tick 结算伤害 */
    public final int strikeDelay;
    /** 两刀之间隔几 tick */
    public final int interval;

    private static KuvaArms[] byIndex = new KuvaArms[0];

    KuvaArms(String clip, int variants, int readyMs, int attackMs, int strikeDelay, int interval) {
        this.clip = clip;
        this.variants = variants;
        this.readyMs = readyMs;
        this.attackMs = attackMs;
        this.strikeDelay = strikeDelay;
        this.interval = interval;
    }

    /** 刀到正前方的时刻（毫秒）：比服务端结算早一帧，挥砍声和扫击弧对着它 */
    public int strikeMs() {
        return this.strikeDelay * 50 - 17;
    }

    /** 冷却还剩几 tick 时开始蓄力 */
    public int readyLead() {
        return (this.readyMs + 49) / 50 + 1;
    }

    /** 间隔拉长的武器单下伤害按比例加，每秒伤害不变 */
    public float weight() {
        return this.interval / 20.0F;
    }

    public static KuvaArms of(AbstractKuva mob) {
        return mob instanceof KuvaMasterEntity lich ? ofWeapon(lich.getLichWeaponIndex()) : BARE;
    }

    public static KuvaArms ofWeapon(int index) {
        if (index < 0 || index >= KuvaArmory.size()) {
            return BARE;
        }
        KuvaArms[] table = byIndex;
        if (table.length != KuvaArmory.size()) {
            table = new KuvaArms[KuvaArmory.size()];
            byIndex = table;
        }
        KuvaArms arms = table[index];
        if (arms == null) {
            arms = classify(index);
            table[index] = arms;
        }
        return arms;
    }

    private static KuvaArms classify(int index) {
        int held = KuvaArmory.available(index);
        if (KuvaArmory.ranged(held)) {
            return BUTT;
        }
        return switch (KuvaArmory.id(held)) {
            case "kuva_shildeg", "arca_titron", "sancti_magistar" -> HAMMER;
            case "gram_prime", "paracesis", "pennant", "prisma_veritux", "vitrica" -> GREAT;
            case "guandao_prime" -> POLE;
            case "reaper_prime", "caustacyst" -> SCYTHE;
            case "destreza_prime" -> RAPIER;
            case "machete" -> SWORD;
            case "kuva_ghoulsaw" -> SAW;
            default -> BARE;
        };
    }
}
