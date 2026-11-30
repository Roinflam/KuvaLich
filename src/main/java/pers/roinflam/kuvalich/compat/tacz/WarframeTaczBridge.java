package pers.roinflam.kuvalich.compat.tacz;

/**
 * TACZ 没有 1.12.2 版：爆炸半径的抑制标记只有 TACZ 的子弹会设，这里恒为未设，清除是空操作。
 */
public final class WarframeTaczBridge {

    private WarframeTaczBridge() {
    }

    public static boolean isBurstRadiusSuppressed() {
        return false;
    }

    public static void clearBurstRadiusSuppressed() {
    }
}
