package pers.roinflam.kuvalich.item.weapon;

final class MeleeRules {
    private MeleeRules() {
    }

    // 原作重击击杀给 4 秒 ×（连击倍率 − 1）+ 2 秒；这里没有连击倍率，按同一次回旋打死几个算。
    static int pennantHasteTicks(int kills) {
        return kills <= 0 ? 0 : 40 + 80 * kills;
    }

    static int macheteCount(int count, int factor, int maxStack) {
        return count >= maxStack ? count : Math.min(maxStack, count * factor);
    }
}
