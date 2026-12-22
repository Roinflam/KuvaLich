package pers.roinflam.kuvalich.client.motion;

import pers.roinflam.kuvalich.client.motion.MeleeStyle.Kick;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Lean;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Stroke;

import static pers.roinflam.kuvalich.client.motion.MeleeMove.Pose;
import static pers.roinflam.kuvalich.client.motion.MeleeMove.REST;
import static pers.roinflam.kuvalich.client.motion.MeleeMove.ease;

/** 本地第一人称的动作状态。点在实体上的攻击由 MeleeStrike 报进来，其余只消费原版挥手的起始沿。 */
final class MeleeTrack {
    private enum Phase { IDLE, DRAW, SWING, CHARGE, RELEASE, CANCEL, PLUNGE, LANDING }

    // 顿帧期间动作只走这么快，完全停住会像卡顿。
    private static final float CRAWL = .12F;
    private static final float DROP_GRACE = 1.25F;
    private static final float GRACE = 4;
    private static final float CHAIN_LIMIT = 46;
    private static final float WHIFF = .35F;

    private MeleeMove move;
    private Phase phase = Phase.IDLE;
    private Pose from = REST;
    private Pose current = REST;
    private double start;
    private double last = -1;
    private double comboUntil = -1;
    private double releaseUntil = -1;
    private double kickAt = -1;
    private int previous = -2;
    private int stroke;
    private int serials, serial, queuedSerial;
    private float duration;
    private float pace = 1;
    private float cooldown;
    private float hold;
    private float stop;
    private float initialOff;
    private float queuedPeriod;
    private float kickPitch, kickYaw, kickRoll;
    private float lock;
    private float buzz;
    private float initialOpening;
    private boolean heardSwing, hammerReady;
    private boolean queued, solid, struck, seen, repeat;

    void reset() {
        move = null;
        phase = Phase.IDLE;
        current = from = REST;
        last = comboUntil = releaseUntil = kickAt = -1;
        previous = -2;
        stroke = 0;
        serial = queuedSerial = 0;
        initialOpening = lock = buzz = 0;
        queued = seen = heardSwing = repeat = hammerReady = false;
    }

    void draw(MeleeMove weapon, double time) {
        reset();
        move = weapon;
        last = time;
        begin(Phase.DRAW, time, 0);
        from = current = weapon.style.stow;
        pace = Math.min(1, (1 + weapon.tempo) / 2);
    }

    void release(MeleeMove weapon, double time) {
        if (weapon != move || !weapon.charges()) return;
        // 放手先于确认到达时仍允许接入。新攻击、换物或俯冲会清掉这次等待。
        if (phase != Phase.CHARGE && time > releaseUntil) return;
        boolean follow = loweringHammer() && time - start <= DROP_GRACE;
        Pose raised = from;
        begin(Phase.RELEASE, follow ? start : time, weapon.releaseDuration());
        if (follow) from = raised;
    }

    void onSlam(MeleeMove weapon, double time, int stage) {
        if (stage == 0) {
            if (weapon != move || time < last || time - last > 5) {
                reset();
                move = weapon;
                last = time;
            }
            if (phase != Phase.PLUNGE) begin(Phase.PLUNGE, time, 2);
        } else if (weapon == move && phase == Phase.PLUNGE) {
            if (stage == 1) begin(Phase.LANDING, time, weapon.impact);
            if (stage == 2) begin(Phase.CANCEL, time, 3);
        }
    }

    private void begin(Phase next, double time, float length) {
        initialOff = offGrip();
        initialOpening = opening();
        from = current;
        phase = next;
        start = time;
        duration = length;
        releaseUntil = -1;
        stop = 0;
        serial = queuedSerial = 0;
        queued = struck = solid = heardSwing = repeat = false;
        if (next != Phase.SWING) comboUntil = -1;
    }

    private static float delay(float period) {
        return Float.isFinite(period) && period > 0 ? period : 12;
    }

    private void swing(double time, float period, int id) {
        // 低等级巨剑收回待机后，接近蓄满时的点击仍可接上下一段。
        double recovered = phase == Phase.IDLE && solid && id != 0 && time <= comboUntil
                ? start + move.stroke(stroke).hit * pace + recovery() : -1;
        int next = time <= comboUntil ? (stroke + 1) % 3 : 0;
        begin(Phase.SWING, time, 0);
        stroke = next;
        Stroke path = move.stroke(stroke);
        cooldown = delay(period);
        pace = pace(move, stroke, cooldown);
        serial = id;
        double wait = recovered - path.hit * pace - time;
        if (wait > 0 && wait <= 12) start += wait;
        hold = move.poise(stroke) / move.tempo;
        float window = Math.min(CHAIN_LIMIT, path.hit * pace + cooldown + GRACE);
        comboUntil = start + Math.max(window, path.settle * pace) + path.relax * pace;
    }

    // 按出手时的攻速定整段节拍。保留一部分原速动作，让高攻速下仍看得到落点。
    static float pace(MeleeMove move, int stroke, float delay) {
        float ratio = delay * move.referenceSpeed() / 20;
        // 低等级武器攻速慢，但动作不跟着变慢，不然落点会往后错过一整刻。
        float slow = move == MeleeMove.MACHETE || move == MeleeMove.KUVA_GHOULSAW ? .12F : 0;
        float time = ratio < 1 ? .25F + .75F * ratio : 1 + slow * (1 - 1 / ratio);
        return Math.max(.15F * move.tempo, Math.min(time * move.tempo, delay / move.stroke(stroke).cancel));
    }

    // 出手和跟随还没走完时先记下这一下，到可以接招的时刻再起下一段，不把预备动作打断成抽搐。只记一下。
    private int request(double time, float period, int id) {
        if (phase == Phase.SWING && time < start + chainAt(queued ? queuedPeriod : period)) {
            if (!queued) {
                queued = true;
                queuedPeriod = period;
            }
            if (queuedSerial == 0) queuedSerial = id;
            return queuedSerial;
        }
        swing(time, period, id);
        return id;
    }

    /** 点在实体上的一下。返回它的编号，之后凭编号查命中时刻；返回 0 表示这一下现在演不了。 */
    int press(MeleeMove weapon, double time, float period) {
        return press(weapon, time, period, false);
    }

    int press(MeleeMove weapon, double time, float period, boolean sameTarget) {
        if (move != weapon || stale(time) || phase == Phase.CHARGE || phase == Phase.RELEASE
                || phase == Phase.PLUNGE || phase == Phase.LANDING) return 0;
        repeat = sameTarget;
        if (queued && queuedSerial != 0) return queuedSerial;
        return request(time, period, ++serials);
    }

    /** 这一下武器落到目标上的时刻，已经轮不到它了就是 NaN。 */
    double strikeTime(int id) {
        if (id == 0 || move == null || phase != Phase.SWING) return Double.NaN;
        if (serial == id) return start + move.stroke(stroke).hit * pace;
        if (queued && queuedSerial == id) {
            int next = (stroke + 1) % 3;
            return start + chainAt(queuedPeriod) + move.stroke(next).hit * pace(move, next, delay(queuedPeriod));
        }
        return Double.NaN;
    }

    /** 这一下确实打中了东西，落点处顿帧、镜头冲击给足。返回 false 表示这一下已经不归它管。 */
    boolean connect(int id) {
        if (id == 0 || phase != Phase.SWING || serial != id) return false;
        if (solid) return true;
        solid = true;
        if (!struck) {
            stop = move.stroke(stroke).kick.stop();
            if (move == MeleeMove.MACHETE) stop *= .48F;
            comboUntil += stop * (1 - CRAWL);
        }
        // 低等级重武器的冷却可能比整段动画还长。
        comboUntil = Math.max(comboUntil, start + Math.min(160, cooldown + move.stroke(stroke).hit * pace + GRACE));
        return true;
    }

    private void idle() {
        phase = Phase.IDLE;
        current = REST;
        buzz = 0;
        serial = queuedSerial = 0;
        queued = false;
    }

    private void strike(double time, Kick kick, float weight) {
        if (kick.pitch() == 0 && kick.yaw() == 0 && kick.roll() == 0) return;
        kickAt = time;
        kickPitch = kick.pitch() * weight;
        kickYaw = kick.yaw() * weight;
        kickRoll = kick.roll() * weight;
    }

    // 镜头先于手里的武器取值，落点那一帧两边都要认到。
    private void land(double time) {
        if (phase != Phase.SWING || struck) return;
        Stroke path = move.stroke(stroke);
        float at = path.hit + frameDelay(path.hit);
        if ((time - start) / pace < at) return;
        struck = true;
        strike(start + at * pace, path.kick, solid ? 1 : WHIFF);
    }

    // 受击反馈由整刻驱动。只调整画面，连击窗口和攻击发送时刻仍按原节拍。
    private float frameDelay(float hit) {
        if (serial == 0 || move == MeleeMove.KUVA_GHOULSAW) return 0;
        double due = start + hit * pace;
        return Math.min(1.5F, (float) ((Math.ceil(due) - due) / pace));
    }

    // 顿帧只拉长命中那一小段，前后的节奏不变。
    private float warp(float age, float hit) {
        float delay = frameDelay(hit);
        if (delay > 0) {
            Stroke path = move.stroke(stroke);
            float peak = hit + delay;
            float blend = age <= peak ? (age - path.antic) / (peak - path.antic)
                    : (path.settle - age) / (path.settle - peak);
            age -= delay * ease(blend);
        }
        float held = stop / pace;
        if (age <= hit || held <= 0) return age;
        if (move != MeleeMove.KUVA_GHOULSAW) {
            // 抡砍顿得短，放开也要干脆。
            float width = move.stroke(stroke).sweep ? .45F * held : Math.min(.86F, held * .84F);
            float u = age - hit - held + width;
            if (u > 0 && u < 2 * width) {
                return hit + (age - hit) * CRAWL + (1 - CRAWL) * u * u / (4 * width);
            }
        }
        return age < hit + held ? hit + (age - hit) * CRAWL : age - held * (1 - CRAWL);
    }

    private Pose swung(double time) {
        Stroke path = move.stroke(stroke);
        return path.sample(from, warp((float) (time - start) / pace, path.hit), hold, solid);
    }

    Pose advance(MeleeMove weapon, double time, int swingTick, float using, float period) {
        boolean changed = move != weapon || time < last || time - last > 5;
        if (changed) {
            reset();
            move = weapon;
        }
        last = time;
        // 刚换上来的武器不接上一件还没挥完的那一下。
        boolean fresh = swingTick >= -1 && (previous == -2 || swingTick < previous)
                && (seen || swingTick <= 0);
        seen = true;
        previous = swingTick;

        if (phase == Phase.PLUNGE) {
            if (using >= 0 || time - start > 26) {
                begin(Phase.CANCEL, time, 3);
            } else {
                current = move.plunge(from, (float) (time-start) / duration, false);
                return current;
            }
        }
        if (phase != Phase.RELEASE && using >= 0 && weapon.charges()) {
            if (phase != Phase.CHARGE) begin(Phase.CHARGE, time, 2.25F);
            hammerReady = move.hammer() && using >= move.windup();
            Pose ready = move.charge(using);
            lock = move.lock(using);
            current = from == REST ? ready : from.mix(ready, ease((float) (time-start) / duration));
            return current;
        }
        lock = 0;
        if (phase == Phase.CHARGE) {
            begin(Phase.CANCEL, time, 3);
            releaseUntil = time + 8;
        } else if (fresh && phase != Phase.RELEASE) {
            request(time - (phase == Phase.IDLE && swingTick > 0 ? 1 : 0), period, 0);
        }
        if (phase == Phase.SWING && queued && time >= start + chainAt(queuedPeriod)) {
            double at = start + chainAt(queuedPeriod);
            int id = queuedSerial;
            land(at);
            current = swung(at);
            swing(at, queuedPeriod, id);
        }
        if (phase == Phase.IDLE) return REST;
        float age = (float) (time-start);
        buzz = 0;
        if (phase == Phase.SWING) {
            Stroke path = move.stroke(stroke);
            land(time);
            float at = warp(age / pace, path.hit);
            if (at >= path.whole(hold)) {
                if (queued) current = REST;
                else idle();
            } else current = rattle(path, at, time);
        } else if (phase == Phase.DRAW) {
            float at = age / pace;
            if (at >= move.style.draw.end) idle();
            else current = move.style.draw.sample(move.style.stow, at);
        } else if (age >= duration) {
            idle();
        } else if (phase == Phase.CANCEL) {
            Pose ready = loweringHammer() ? move.startDrop(from, age) : from;
            current = ready.mix(REST, cancelProgress(age));
        } else if (phase == Phase.LANDING) {
            current = move.plunge(from, age / duration, true);
        } else {
            float t = age / duration;
            if (!struck && t >= move.releaseHit()) {
                struck = true;
                strike(start + move.releaseHit() * duration, move.releaseKick(), 1);
            }
            current = move.release(from, t);
        }
        return current;
    }

    private boolean playingSwing() {
        return phase == Phase.SWING && (!queued || last - start < length());
    }

    boolean sawDownstroke() {
        return playingSwing() && move == MeleeMove.KUVA_GHOULSAW && stroke == 1;
    }

    // 松手先于确认时只进入下落的前半程，未蓄满和俯冲取消仍直接收手。
    private boolean loweringHammer() {
        return hammerReady && phase == Phase.CANCEL && releaseUntil >= 0;
    }

    private float cancelProgress(float age) {
        return loweringHammer() ? ease((age - DROP_GRACE) / (duration - DROP_GRACE)) : ease(age / duration);
    }

    int contactStage() {
        return playingSwing() && solid ? stroke + 1 : 0;
    }

    int swingStage() {
        return playingSwing() ? stroke + 1 : 0;
    }

    // 按落点倒推破风声。攻速变化时不提前到上一击，也不在卡帧后补播。
    boolean takeSwingSound() {
        if (phase != Phase.SWING || heardSwing) return false;
        float left = move.stroke(stroke).hit * pace - (float) (last - start);
        float lead = switch (move) {
            case KUVA_GHOULSAW -> 3.4F;
            case MACHETE -> 2.04F;
            // 保留三段挥动声原本的提前量，预备和挥动分界移动时不提前出声。
            case PARACESIS -> Math.max(2, .85F * (stroke == 0 ? 3.32F : stroke == 1 ? 3.56F : 3.47F) * pace);
            default -> Math.max(2, Math.min(4, .85F * move.stroke(stroke).strike * pace));
        };
        if (left > lead) return false;
        heardSwing = true;
        return left > 0;
    }

    float opening() {
        if (move == null || phase == Phase.IDLE) return 0;
        float age = Math.max(0, (float) (last - start));
        if (phase == Phase.DRAW) return .52F * ease(age / 3) * ease((length() - age) / 4);
        if (phase == Phase.CHARGE) return initialOpening + (1 - initialOpening) * ease(age / move.windup());
        if (phase == Phase.PLUNGE) return initialOpening + (1 - initialOpening) * ease(age / duration);
        if (phase == Phase.RELEASE) return 1 - ease((age / duration - move.releaseHit()) / .5F);
        if (phase != Phase.SWING) return initialOpening * (1 - cancelProgress(age));
        Stroke path = move.stroke(stroke);
        float t = warp(age / pace, path.hit);
        float rise = ease(t / path.antic);
        float fall = ease((t - path.hit) / (path.settle - path.hit));
        float spread = switch (move) {
            case KUVA_GHOULSAW -> .6F + .4F * bite(last);
            case ARCA_TITRON -> .84F + .16F * ease((t - path.antic) / path.strike);
            case KUVA_SHILDEG -> 1 - .8F * ease((t - path.antic) / path.strike)
                    + .56F * ease((t - path.hit) / path.follow);
            default -> stroke == 2 ? 1 : .82F;
        };
        return (initialOpening * (1 - rise) + spread * rise) * (1 - fall);
    }

    /** 锯盘咬在目标上的力度，0 到 1。只有打实了的电锯在顿帧那几 tick 里有，挥空一直是 0。 */
    float bite(double time) {
        if (phase != Phase.SWING || !solid || stop <= 0 || stale(time)) return 0;
        Stroke path = move.stroke(stroke);
        if (!path.grinds) return 0;
        float since = (float) (time - start) - path.hit * pace;
        return ease(since / .6F) * ease((stop - since) / 1.2F);
    }

    // 咬住的几 tick 里握点和锯身高频小幅抖动，三个频率错开，看不出周期。
    private Pose rattle(Stroke path, float at, double time) {
        Pose pose = path.sample(from, at, hold, solid);
        buzz = bite(time);
        if (buzz <= 0) return pose;
        return pose.shaken(.4F * buzz * (float) Math.sin(time * 17.9), .4F * buzz * (float) Math.sin(time * 23.3 + 1.3),
                1.1F * buzz * (float) Math.sin(time * 29.9 + .4));
    }

    // 只在命中后为下一刀留足蓄力。按落点算间隔，衔接时扣掉下一刀的起手时间。
    private float chainAt(float period) {
        Stroke path = move.stroke(stroke);
        float at = path.cancel * pace + (path.cancel > path.hit ? stop * (1 - CRAWL) : 0);
        float cancel = Math.min(at, Math.max(cooldown, path.hit * pace));
        if (!solid || serial == 0) return cancel;
        int next = (stroke + 1) % 3;
        float nextHit = move.stroke(next).hit * pace(move, next, delay(period));
        float nextStart = path.hit * pace + recovery() - nextHit;
        // 即使攻速极低，也不让缓存的一击比原来的窗口等得更久。
        float limit = CHAIN_LIMIT + path.relax * pace + stop * (1 - CRAWL) - .25F;
        return Math.max(cancel, Math.min(nextStart, limit));
    }

    private float recovery() {
        // 关刀命中会提速。追打同一目标要避开原版十刻受击保护，换目标仍按实际攻速。
        if (repeat && cooldown < 10) return 10;
        return Math.min(cooldown, Math.max(10, (float) Math.ceil(.9F * cooldown) + 1));
    }

    private float length() {
        if (phase == Phase.SWING) return move.stroke(stroke).whole(hold) * pace + stop * (1 - CRAWL);
        if (phase == Phase.DRAW) return move.style.draw.end * pace;
        return duration;
    }

    boolean striking() {
        return move != null && (playingSwing() || phase == Phase.RELEASE
                || phase == Phase.PLUNGE || phase == Phase.LANDING);
    }

    float grip() {
        if (move == null) return 0;
        if (phase != Phase.RELEASE || move != MeleeMove.PENNANT) return 1;
        float age = (float) (last - start);
        return 1 - ease(age / 1.5F) + ease((age - .81F * duration) / (.19F * duration));
    }

    // 副手有物品时保留原版待机显示，出手后再接握。
    float offGrip(boolean free) {
        if (free && move == MeleeMove.CAUSTACYST) {
            return phase == Phase.DRAW ? ease((float) (last - start) / (length() * .7F)) : 1;
        }
        return offGrip();
    }

    float offGrip() {
        if (move == null || phase == Phase.IDLE || phase == Phase.DRAW || !move.twoHanded()) return 0;
        float age = (float) (last - start);
        if (phase == Phase.SWING) {
            float joinAt = move == MeleeMove.KUVA_GHOULSAW ? .49F : .82F;
            float join = ease(age / (move.stroke(stroke).antic * pace * joinAt));
            return (initialOff + (1 - initialOff) * join) * ease((length() - age) / ((move.poise(stroke) < 5 ? 3 : 5) * pace));
        }
        if (phase == Phase.CANCEL) return initialOff * (1 - cancelProgress(age));
        if (phase == Phase.RELEASE && move == MeleeMove.PENNANT) return initialOff * (1 - ease(age / 1.5F));
        boolean holding = phase == Phase.CHARGE || phase == Phase.PLUNGE;
        float hand = initialOff + (1 - initialOff) * ease(age / (holding ? duration : 1.25F));
        return holding ? hand : hand * ease((length() - age) / (.32F * duration));
    }

    // 落点后一帧之内到头，往回弹三成多再衰减干净；拖成慢悠悠的一晃就没有砸实的感觉了。
    private float impulse(double time) {
        land(time);
        if (kickAt < 0 || time < kickAt || time - kickAt > 10 || stale(time)) return 0;
        float t = (float) (time - kickAt);
        return 1.2F * Math.min(1, t / .2F) * (float) (Math.exp(-t / 1.6) * Math.cos(t * 1.7));
    }

    private boolean stale(double time) {
        return move == null || time < last - 1 || time - last > 3;
    }

    private float sway(double time) {
        if (phase != Phase.SWING || stale(time)) return 0;
        Stroke path = move.stroke(stroke);
        return path.sway(warp((float) (time - start) / pace, path.hit), solid);
    }

    private Lean lean() {
        return phase == Phase.SWING ? move.stroke(stroke).lean : Lean.NONE;
    }

    float cameraPitch(double time) {
        return impulse(time) * kickPitch + sway(time) * lean().pitch()
                + (stale(time) ? 0 : lock + .3F * buzz * (float) Math.sin(time * 19.7 + 2));
    }

    float cameraYaw(double time) {
        return impulse(time) * kickYaw + sway(time) * lean().yaw();
    }

    float cameraRoll(double time) {
        return impulse(time) * kickRoll + sway(time) * lean().roll()
                + (stale(time) ? 0 : .5F * buzz * (float) Math.sin(time * 13.1));
    }

    /** 重的那几下落下去时视点跟着沉一点，单位像素。 */
    float cameraSink(double time) {
        return Math.min(1, Math.max(0, sway(time))) * lean().sink();
    }

    /** 出手时身体往前送，单位像素。 */
    float cameraSurge(double time) {
        return Math.min(1, Math.max(0, sway(time))) * lean().surge();
    }

    boolean moving() {
        return phase == Phase.SWING ? playingSwing() : phase != Phase.IDLE;
    }
}
