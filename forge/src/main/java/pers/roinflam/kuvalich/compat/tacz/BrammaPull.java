package pers.roinflam.kuvalich.compat.tacz;

public final class BrammaPull {
    private long started;
    private int duration;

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

    public boolean release(long now) {
        boolean full = active() && now - started >= duration;
        cancel();
        return full;
    }

    public void cancel() {
        duration = 0;
    }
}
