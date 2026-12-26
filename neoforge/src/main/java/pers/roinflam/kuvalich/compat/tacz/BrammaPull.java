package pers.roinflam.kuvalich.compat.tacz;

public final class BrammaPull {
    public enum Step { HOLD, LOOSE, DROP }

    private static final int GRACE = 600;

    private long started;
    private int duration;
    private boolean loosing;

    public boolean begin(long now, float rate) {
        if (active() || !Float.isFinite(rate) || rate <= -1) return false;
        started = now;
        // 原作弓的射速加成按两倍计
        duration = Math.max(50, Math.round(400 / Math.max(.1F, 1 + 2 * rate)));
        return true;
    }

    public boolean active() {
        return duration > 0;
    }

    public float fraction(long now) {
        return active() ? Math.max(0, Math.min(1, (float) (now - started) / duration)) : 0;
    }

    /** 拉过一半再松手，会自己拉满放出去；不到一半算收弓。 */
    public Step step(long now, boolean down) {
        if (!active()) return Step.DROP;
        if (down && !loosing) return Step.HOLD;
        if (!loosing && fraction(now) < .5F) return Step.DROP;
        loosing = true;
        return fraction(now) >= 1 ? Step.LOOSE : Step.HOLD;
    }

    /** 蓄满后刚好还在收冲刺、差几毫秒冷却的，留一小会儿再试。 */
    public boolean late(long now) {
        return now - started > duration + GRACE;
    }

    public void cancel() {
        duration = 0;
        loosing = false;
    }
}
