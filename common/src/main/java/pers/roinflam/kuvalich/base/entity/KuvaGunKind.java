package pers.roinflam.kuvalich.base.entity;

import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

/**
 * 一轮里只有第一发结算伤害，后面几发只是连射的枪口焰和弹道。
 */
public enum KuvaGunKind {
    RIFLE(3, 2, 4, 40),
    SHOTGUN(1, 0, 4, 44),
    PISTOL(2, 3, 5, 30),
    DUAL(2, 3, 6, 34),
    /** 弓每箭都要搭，算在抬手里，不另外换弹 */
    BOW(1, 0, 0, 0),
    LAUNCHER(1, 0, 2, 50),
    HEAVY(1, 0, 3, 50),
    BEAM(1, 0, 4, 34);

    /** 一轮几发、相邻两发隔几 tick */
    public final int burst, gap;
    /** 打几轮换一次弹（0 = 不换）、换弹几 tick */
    public final int rounds, reload;

    KuvaGunKind(int burst, int gap, int rounds, int reload) {
        this.burst = burst;
        this.gap = gap;
        this.rounds = rounds;
        this.reload = reload;
    }

    /** 这只怪手里的枪；没拿枪、枪包没开返回 null */
    public static KuvaGunKind of(AbstractKuva mob) {
        if (mob instanceof KuvaMasterEntity lich) {
            int index = lich.getLichWeaponIndex();
            KuvaGun gun = KuvaGun.byIndex(index);
            return gun == null || !KuvaArmory.gunsEnabled() ? null : of(gun);
        }
        return mob instanceof KuvaSlaveEntity && KuvaRangedGoal.style(mob) != null ? RIFLE : null;
    }

    public static KuvaGunKind of(KuvaGun gun) {
        return switch (gun) {
            case HIND, KARAK, QUARTAKK -> RIFLE;
            case CHAKKHURR, DRAKGOON, HEK, KOHM, SOBEK -> SHOTGUN;
            case BRAKK, KRAKEN, SEER -> PISTOL;
            case TWIN_STUBBAS -> DUAL;
            case BRAMMA -> BOW;
            case OGRIS, TONKOR -> LAUNCHER;
            case ZARR, AYANGA, GRATTLER -> HEAVY;
            case NUKOR -> BEAM;
        };
    }
}
