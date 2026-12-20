package pers.roinflam.kuvalich.base.entity;

final class LichBlast {
    private LichBlast() {
    }

    // 敌对玄骸的炮击只波及目标和别的玩家，不伤路过的怪；盟友玄骸只波及怪物。阵营再由 KuvaRangedGoal.allowed 细筛。
    static boolean splashes(boolean target, boolean allyLich, boolean monster, boolean player) {
        return target || (allyLich ? monster : player);
    }
}
