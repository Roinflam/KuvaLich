package pers.roinflam.kuvalich.mc112test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

/** 照 1.20.1 {@code GameTestSequence} 逐行搬的，等待靠抛 {@link GameTestAssertException} 表示「还没到」 */
public class GameTestSequence {
    final GameTestInfo parent;
    private final List<Event> events = new ArrayList<>();
    private long lastTick;

    GameTestSequence(GameTestInfo parent) {
        this.parent = parent;
        this.lastTick = parent.getTick();
    }

    public GameTestSequence thenWaitUntil(Runnable r) {
        events.add(new Event(null, r));
        return this;
    }

    public GameTestSequence thenWaitUntil(long expectedDelay, Runnable r) {
        events.add(new Event(expectedDelay, r));
        return this;
    }

    public GameTestSequence thenIdle(int ticks) {
        return thenExecuteAfter(ticks, () -> {
        });
    }

    public GameTestSequence thenExecute(Runnable r) {
        events.add(new Event(null, () -> executeWithoutFail(r)));
        return this;
    }

    public GameTestSequence thenExecuteAfter(int ticks, Runnable r) {
        events.add(new Event(null, () -> {
            if (parent.getTick() < lastTick + (long) ticks) {
                throw new GameTestAssertException("Waiting");
            }
            executeWithoutFail(r);
        }));
        return this;
    }

    public GameTestSequence thenExecuteFor(int ticks, Runnable r) {
        events.add(new Event(null, () -> {
            if (parent.getTick() < lastTick + (long) ticks) {
                executeWithoutFail(r);
                throw new GameTestAssertException("Waiting");
            }
        }));
        return this;
    }

    public void thenSucceed() {
        events.add(new Event(null, parent::succeed));
    }

    public void thenFail(Supplier<Exception> error) {
        events.add(new Event(null, () -> parent.fail(error.get())));
    }

    public Condition thenTrigger() {
        Condition c = new Condition();
        events.add(new Event(null, () -> c.trigger(parent.getTick())));
        return c;
    }

    public void tickAndContinue(long tick) {
        try {
            tick(tick);
        } catch (GameTestAssertException ignored) {
        }
    }

    public void tickAndFailIfNotComplete(long tick) {
        try {
            tick(tick);
        } catch (GameTestAssertException e) {
            parent.fail(e);
        }
    }

    private void executeWithoutFail(Runnable r) {
        try {
            r.run();
        } catch (GameTestAssertException e) {
            parent.fail(e);
        }
    }

    private void tick(long tick) {
        Iterator<Event> it = events.iterator();
        while (it.hasNext()) {
            Event event = it.next();
            event.assertion.run();
            it.remove();
            long delay = tick - lastTick;
            long prev = lastTick;
            lastTick = tick;
            if (event.expectedDelay != null && event.expectedDelay != delay) {
                parent.fail(new GameTestAssertException("Succeeded in invalid tick: expected "
                        + (prev + event.expectedDelay) + ", but current tick is " + tick));
                break;
            }
        }
    }

    private static final class Event {
        final Long expectedDelay;
        final Runnable assertion;

        Event(Long expectedDelay, Runnable assertion) {
            this.expectedDelay = expectedDelay;
            this.assertion = assertion;
        }
    }

    public class Condition {
        private long triggerTime = -1L;

        void trigger(long tick) {
            if (triggerTime != -1L) {
                throw new IllegalStateException("Condition already triggered at " + triggerTime);
            }
            triggerTime = tick;
        }

        public void assertTriggeredThisTick() {
            long now = parent.getTick();
            if (triggerTime != now) {
                if (triggerTime == -1L) {
                    throw new GameTestAssertException("Condition not triggered (t=" + now + ")");
                }
                throw new GameTestAssertException("Condition triggered at " + triggerTime + ", (t=" + now + ")");
            }
        }
    }
}
