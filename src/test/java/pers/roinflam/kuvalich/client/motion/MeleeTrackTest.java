package pers.roinflam.kuvalich.client.motion;

import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Stroke;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static pers.roinflam.kuvalich.client.motion.MeleeMove.*;

class MeleeTrackTest {
    private static final MeleeMove[] CHARGED = {PENNANT, DESTREZA_PRIME, CAUSTACYST, KUVA_SHILDEG, ARCA_TITRON, SANCTI_MAGISTAR};

    private static Pose idle(MeleeTrack track, MeleeMove move, double time) {
        return track.advance(move, time, -2, -1, 40);
    }

    @Test
    void swingSoundsFireOnceBeforeContactAndOnlySolidBlowsChooseAHitSound() {
        for (MeleeMove move : values()) {
            for (boolean hit : new boolean[]{true, false}) {
                MeleeTrack track = new MeleeTrack();
                idle(track, move, 0);
                for (int i = 0; i < 3; i++) {
                    double start = 1 + 24 * i;
                    int id = track.press(move, start, 24);
                    assertTrue(id != 0);
                    double due = track.strikeTime(id);
                    int swings = 0;
                    float peak = 0;
                    for (double t = start; t < start + 24; t += .125) {
                        if (hit && t < due && t + .125 >= due) assertTrue(track.connect(id));
                        track.advance(move, t, -2, -1, 24);
                        assertTrue(track.opening() >= 0 && track.opening() <= 1.001F);
                        peak = Math.max(peak, track.opening());
                        if (track.takeSwingSound()) {
                            assertTrue(t < due && due - t <= 4.01);
                            assertEquals(i + 1, track.swingStage(), move.name());
                            assertFalse(track.takeSwingSound());
                            swings++;
                        }
                        if (Math.abs(t - due - .25) < .07) {
                            assertEquals(hit ? i + 1 : 0, track.contactStage(), move.name());
                        }
                    }
                    assertEquals(1, swings, move.name());
                    assertTrue(peak > .52F, move.name());
                }
                track.reset();
                assertEquals(0, track.contactStage());
                assertEquals(0, track.opening());
                assertFalse(track.takeSwingSound());
            }
        }
    }

    @Test
    void movingPartsSettleWhenChargingIsInterrupted() {
        for (MeleeMove move : new MeleeMove[]{KUVA_SHILDEG, ARCA_TITRON, CAUSTACYST}) {
            MeleeTrack track = new MeleeTrack();
            for (int i = 0; i <= move.windup(); i++) {
                track.advance(move, i, -2, i, 20);
                assertFalse(track.takeSwingSound());
            }
            assertEquals(1, track.opening(), .001F);
            for (int i = 1; i <= 5; i++) idle(track, move, move.windup() + i);
            assertEquals(0, track.opening());
            assertEquals(0, track.contactStage());
        }
    }

    private static float gap(Pose a, Pose b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.z() - b.z())
                + (Math.abs(a.pitch() - b.pitch()) + Math.abs(a.yaw() - b.yaw()) + Math.abs(a.roll() - b.roll())) / 10;
    }

    private static float sweep(Stroke stroke, float from, float to) {
        return gap(stroke.sample(REST, from, 0, false), stroke.sample(REST, to, 0, false)) / (to - from);
    }

    private static float reach(Stroke stroke, float weight) {
        return Math.max(Math.abs(stroke.lean.pitch()) + weight * Math.abs(stroke.kick.pitch()),
                Math.max(Math.abs(stroke.lean.yaw()) + weight * Math.abs(stroke.kick.yaw()),
                        Math.abs(stroke.lean.roll()) + weight * Math.abs(stroke.kick.roll())));
    }

    private static float tilt(MeleeTrack track, double time) {
        return Math.max(Math.abs(track.cameraPitch(time)),
                Math.max(Math.abs(track.cameraYaw(time)), Math.abs(track.cameraRoll(time))));
    }

    @Test
    void everyTraitHasAMoveAndTheSawNoLongerBorrowsTheMachete() {
        var shapes = new HashSet<String>();
        for (WeaponTrait trait : WeaponTrait.values()) assertNotNull(valueOf(trait.name()));
        for (MeleeMove move : values()) {
            shapes.add(move.style + "/" + move.tempo + "/" + move.hold + "/" + move.span);
            assertEquals(move != MACHETE && move != DESTREZA_PRIME, move.twoHanded(), move.name());
        }
        assertEquals(values().length, shapes.size());
        assertSame(MeleeStyle.SAW, KUVA_GHOULSAW.style);
        for (int n = 0; n < 3; n++) assertNotEquals(MACHETE.stroke(n).meet, KUVA_GHOULSAW.stroke(n).meet);
    }

    @Test
    void eachMoveHasItsOwnWindupFollowThroughAndReturn() {
        var paths = new HashSet<List<Pose>>();
        var returns = new HashSet<Pose>();
        for (MeleeMove move : values()) {
            Pose start = REST;
            for (int n = 0; n < 3; n++) {
                Stroke s = move.stroke(n);
                Pose early = s.sample(start, s.antic * .38F, 0, false);
                Pose late = s.sample(start, s.antic * .7F, 0, false);
                assertNotEquals(start, early, move.name());
                assertNotEquals(late, s.lift, move.name());
                assertTrue(paths.add(Arrays.asList(early, late, s.lift, s.past, s.guard)), move + " " + n);
                assertEquals(move == KUVA_GHOULSAW, s.grinds, move.name());
                start = s.guard;
            }
            Stroke end = move.stroke(2);
            for (int n = 0; n < 2; n++) assertTrue(end.kick.stop() >= move.stroke(n).kick.stop(), move.name());
            Pose halfway = end.sample(REST, end.settle + .5F * end.relax, 0, false);
            assertTrue(returns.add(halfway), move.name());
            assertTrue(gap(halfway, end.guard.mix(REST, .5F)) > .5F, move.name());
            assertEquals(REST, end.sample(REST, end.whole(0) + .01F, 0, false), move.name());
        }
    }

    @Test
    void ordinaryAttacksKeepTheOriginalSixChargeActions() {
        for (MeleeMove move : values()) {
            int ticks = switch (move) {
                case DESTREZA_PRIME -> 10;
                case ARCA_TITRON -> 16;
                case KUVA_SHILDEG -> 18;
                case PENNANT, CAUSTACYST, SANCTI_MAGISTAR -> 20;
                default -> 0;
            };
            assertEquals(ticks > 0, move.charges(), move.name());
            if (ticks == 0) {
                assertSame(REST, move.charge(40), move.name());
                continue;
            }
            assertEquals(ticks, move.windup(), move.name());
            MeleeTrack track = new MeleeTrack();
            idle(track, move, 1);
            int id = track.press(move, 2, 24);
            assertTrue(id > 0);
            track.advance(move, 3, -2, 1, 24);
            assertEquals(0, track.swingStage());
            assertFalse(track.connect(id));
            for (int t = 1; t <= ticks; t++) track.advance(move, 3 + t, -2, t, 24);
            track.release(move, 3 + ticks);
            assertTrue(track.striking(), move.name());
            assertEquals(REST, track.advance(move, 4 + ticks + move.releaseDuration(), -2, -1, 24));
        }
    }


    @Test
    void everyStrokeWindsUpBeforeItLandsAndTheThirdIsTheHeaviest() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                Stroke stroke = move.stroke(n);
                assertTrue(stroke.antic >= 1.5F, move.name());
                assertEquals(stroke.antic + stroke.strike, stroke.hit, 1e-4F, move.name());
                assertTrue(stroke.cancel > stroke.hit && stroke.cancel <= stroke.settle, move.name());
                assertTrue(stroke.recover > stroke.follow && stroke.relax >= 5, move.name());
            }
            assertTrue(move.stroke(2).settle > move.stroke(0).settle, move.name());
            assertTrue(move.stroke(2).cancel > move.stroke(0).cancel, move.name());
        }
        assertTrue(DESTREZA_PRIME.stroke(0).hit <= 3.5F);
        // 点击到掉血不超过半秒，重武器也不例外。
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                assertTrue(move.stroke(n).hit * MeleeTrack.pace(move, n, 20 / move.referenceSpeed()) <= 10, move + " " + n);
            }
        }
        for (int i = 0; i < 3; i++) {
            float portion = MACHETE.stroke(i).hit / (20 / 1.55F);
            assertTrue(portion > .54F && portion < .60F);
        }
        assertTrue(KUVA_SHILDEG.stroke(0).antic >= 4 && KUVA_SHILDEG.stroke(2).antic >= 6);
        // 出手段太短就只剩一帧位移，越重的武器挥得越久。
        assertTrue(MACHETE.stroke(0).strike >= 2 && GRAM_PRIME.stroke(0).strike >= 2);
        assertTrue(KUVA_SHILDEG.stroke(0).strike > GRAM_PRIME.stroke(0).strike
                && GRAM_PRIME.stroke(0).strike > REAPER_PRIME.stroke(0).strike);
        assertTrue(KUVA_SHILDEG.stroke(0).antic > GRAM_PRIME.stroke(0).antic);
        assertTrue(KUVA_SHILDEG.stroke(0).heft > GRAM_PRIME.stroke(0).heft
                && GRAM_PRIME.stroke(0).heft > MACHETE.stroke(0).heft);
    }

    @Test
    void theBladeIsFastestAsItLandsAndCoastsToAStop() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                Stroke stroke = move.stroke(n);
                String at = move.name() + " " + n;
                float early = sweep(stroke, stroke.antic + .2F * stroke.strike, stroke.antic + .3F * stroke.strike);
                float middle = sweep(stroke, stroke.antic + .45F * stroke.strike, stroke.antic + .55F * stroke.strike);
                float landing = sweep(stroke, stroke.hit - .1F * stroke.strike, stroke.hit);
                assertTrue(middle > 1.5F * early, at);
                assertTrue(landing > 1.2F * middle, at + " " + landing + " " + middle);
                // 落点前后速度接得上，之后一路减到停。
                float leaving = sweep(stroke, stroke.hit, stroke.hit + .1F * stroke.strike);
                assertTrue(leaving > .5F * landing && leaving < 1.6F * landing, at + " " + leaving + " " + landing);
                assertTrue(sweep(stroke, stroke.drift - .2F, stroke.drift) < (stroke.sweep ? .3F : .15F) * landing, at);
                assertEquals(0F, gap(stroke.meet, stroke.sample(REST, stroke.hit, 0, false)), 1e-3F, at);
            }
        }
    }

    @Test
    void aSweepNeverStandsStillBetweenTheHitAndTheReadyPose() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                Stroke stroke = move.stroke(n);
                if (!stroke.sweep) continue;
                String at = move.name() + " " + n;
                assertEquals(0, move.poise(n), at);
                float still = 0;
                for (float age = stroke.hit; age < stroke.settle + .7F * stroke.relax; age += .1F) {
                    float moved = gap(stroke.sample(REST, age, 0, true), stroke.sample(REST, age + .1F, 0, true));
                    still = moved < .03F ? still + .1F : 0;
                    assertTrue(still < .75F, at + " @" + (age - stroke.hit));
                }
                assertTrue(stroke.kick.stop() * 50 <= 75, at);
            }
        }
    }

    @Test
    void aWhiffSwingsPastAndSpringsBackWhileASolidHitStopsShortAndRecoils() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                Stroke stroke = move.stroke(n);
                String at = move.name() + " " + n;
                assertEquals(0F, gap(stroke.past, stroke.sample(REST, stroke.drift, 0, false)), 1e-3F, at);
                assertEquals(0F, gap(stroke.guard, stroke.sample(REST, stroke.settle, 4, false)), 1e-3F, at);
                assertEquals(0F, gap(stroke.guard, stroke.sample(REST, stroke.settle, 4, true)), 1e-3F, at);
                float free = gap(stroke.meet, stroke.sample(REST, stroke.drift, 0, false));
                float held = gap(stroke.meet, stroke.sample(REST, stroke.drift, 0, true));
                assertEquals(stroke.drag * free, held, .05F * free, at);
                // 架势在甩到头和落点之间，回弹是往回走。抡出去的不回弹，顺势带过头再折向架势。
                assertTrue(gap(stroke.guard, stroke.past) > .5F, at);
                float age = stroke.drift + stroke.recover * (stroke.sweep ? .6F : 1 / 3F);
                Pose aim = stroke.sweep ? stroke.guard : stroke.lift;
                assertTrue(gap(aim, stroke.sample(REST, age, 0, true))
                        < gap(aim, stroke.sample(REST, stroke.drift, 0, true)), at);
            }
        }
        assertTrue(KUVA_SHILDEG.stroke(0).drag < GRAM_PRIME.stroke(0).drag);
        assertTrue(DESTREZA_PRIME.stroke(0).drag < MACHETE.stroke(0).drag);
    }

    @Test
    void everyPathIsFiniteSmoothMirroredAndEndsAtRest() {
        for (MeleeMove move : values()) {
            for (boolean solid : new boolean[]{false, true}) {
                Pose from = REST;
                for (int n = 0; n < 3; n++) {
                    Stroke stroke = move.stroke(n);
                    Pose previous = from;
                    for (float age = .125F; age <= stroke.whole(6) + .125F; age += .125F) {
                        Pose frame = stroke.sample(from, age, 6, solid);
                        String at = move.name() + " " + n + " @" + age;
                        assertEquals(frame, frame.mirror().mirror(), at);
                        assertTrue(Float.isFinite(frame.x() + frame.y() + frame.z() + frame.pitch() + frame.yaw()
                                + frame.roll() + frame.twist() + frame.slide()), at);
                        assertTrue(Math.abs(frame.x() - previous.x()) < 2.2F, at);
                        assertTrue(Math.abs(frame.y() - previous.y()) < 1.6F, at);
                        assertTrue(Math.abs(frame.z() - previous.z()) < 2.6F, at);
                        assertTrue(Math.abs(frame.roll() - previous.roll()) < 26, at);
                        assertTrue(Math.abs(frame.pitch() - previous.pitch()) < 22, at);
                        // 挥动全程握点不掉出画面下沿太多，也不会举到镜头后面去。
                        if (age > stroke.antic && age < stroke.settle) {
                            if (move == MACHETE) {
                                // 短刀抡过后从下沿出画，回斩后从右上角出画。
                                assertTrue(frame.y() > -10 && frame.y() < 14 && frame.z() < 5, at);
                            } else if (move == PARACESIS) {
                                Pose held = move.held(frame);
                                assertTrue(held.y() > -2 && held.y() < 10.5F && held.z() < 1, at);
                            } else if (move == CAUSTACYST) {
                                Pose held = move.held(frame);
                                assertTrue(held.y() > -5 && held.y() < 6 && held.z() < 2.5F, at);
                            } else {
                                // 过顶的第三段砸到画面下沿外面去。
                                assertTrue(frame.y() > (n == 2 && stroke.sweep ? -11 : -7) && frame.y() < 8 && frame.z() < 10.5F, at);
                            }
                        }
                        previous = frame;
                    }
                    assertSame(REST, previous);
                    // 连点时下一段从这一段可以接招的那一刻起手。
                    from = stroke.sample(from, stroke.cancel, 6, solid);
                }
            }
            Pose previous = move.style.stow;
            for (float age = .125F; age <= move.style.draw.end + .125F; age += .125F) {
                Pose frame = move.style.draw.sample(move.style.stow, age);
                assertTrue(gap(frame, previous) < 9, move.name() + " draw @" + age);
                previous = frame;
            }
            assertSame(REST, previous);
        }
    }

    @Test
    void theGuardSitsOnTheSideTheNextStrokeStartsFrom() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 2; n++) {
                Pose guard = move.stroke(n).guard, lift = move.stroke(n + 1).lift;
                assertTrue(gap(guard, lift) < gap(REST, lift), move.name() + " " + n);
                assertTrue(gap(guard, lift) < gap(guard, REST) + 2, move.name() + " " + n);
            }
        }
    }

    @Test
    void theHandRelaxesOnItsOwnEvenIfTheNextStrokeIsStillAvailable() {
        for (MeleeMove move : values()) {
            for (float multiplier : new float[]{1, 1.25F, 1.5F, 2}) {
                float delay = 20 / (move.referenceSpeed() * multiplier);
                MeleeTrack track = new MeleeTrack();
                idle(track, move, 99.5);
                Stroke s = move.stroke(0);
                float scale = MeleeTrack.pace(move, 0, delay);
                double relax = 100 + (s.settle + move.poise(0) / move.tempo) * scale;
                double end = relax + s.relax * scale;
                int id = track.press(move, 100, delay);
                String at = move + " / " + multiplier;
                assertEquals(100 + s.hit * scale, track.strikeTime(id), .0001, at);
                for (double t = 100; t < relax; t += .125) track.advance(move, t, -2, -1, delay);
                Pose held = track.advance(move, relax, -2, -1, delay);
                assertEquals(0, gap(held, s.sweep ? s.guard : s.guard.mix(REST, .05F)), .001F, at);
                for (double t = relax; t < end; t += .125) track.advance(move, t, -2, -1, delay);
                assertSame(REST, track.advance(move, end + .01, -2, -1, delay), at);
                assertEquals(0, track.offGrip(), at);
                assertEquals(1, track.grip(), at);
                assertFalse(track.moving(), at);
            }
        }
    }

    @Test
    void ordinaryBuffsShortenAllThreeStrokesWithoutChangingTheReferenceTempo() {
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                float period = 20 / move.referenceSpeed();
                float previous = MeleeTrack.pace(move, n, period);
                String at = move + " / " + n;
                assertEquals(Math.min(move.tempo, period / move.stroke(n).cancel), previous, .0001F, at);
                for (float speed : new float[]{1.08F, 1.25F, 1.5F, 2}) {
                    float pace = MeleeTrack.pace(move, n, period / speed);
                    assertTrue(pace < previous, at);
                    assertTrue(move.stroke(n).cancel * pace <= period / speed + .001F, at);
                    previous = pace;
                }
            }
        }
    }

    @Test
    void aBufferedSlowHitSurvivesReturningToRest() {
        MeleeTrack track = new MeleeTrack();
        float period = 60;
        MeleeMove move = PRISMA_VERITUX;
        idle(track, move, 99.5);
        int first = track.press(move, 100, period);
        double hit = track.strikeTime(first);
        for (double t = 100; t < hit; t += .125) track.advance(move, t, -2, -1, period);
        assertTrue(track.connect(first));
        int next = track.press(move, hit, period);
        double due = track.strikeTime(next);
        assertTrue(due >= hit + 54);
        boolean returned = false;
        for (double t = hit; t < due; t += .125) {
            Pose p = track.advance(move, t, -2, -1, period);
            if (p == REST && !track.moving()) {
                assertFalse(track.striking());
                assertEquals(0, track.contactStage());
                assertEquals(0, track.offGrip());
                returned = true;
            }
            assertEquals(due, track.strikeTime(next), .0001);
        }
        assertTrue(returned);
        assertTrue(track.connect(next));
        assertEquals(2, track.contactStage());
    }

    @Test
    void resumingWhileReturningOrAtRestKeepsThePoseAndStage() {
        for (MeleeMove move : values()) {
            for (float portion : new float[]{.1F, .5F, .9F, 1.1F}) {
                MeleeTrack track = new MeleeTrack();
                float period = 45;
                float pace = MeleeTrack.pace(move, 0, period);
                Stroke s = move.stroke(0);
                idle(track, move, 99.5);
                track.press(move, 100, period);
                double next = 100 + (s.settle + move.poise(0) / move.tempo + portion * s.relax) * pace;
                for (double t = 100; t < next; t += .125) track.advance(move, t, -2, -1, period);
                Pose pose = track.advance(move, next, -2, -1, period);
                float hand = track.offGrip();
                assertEquals(portion > 1, pose == REST, move.name());
                assertTrue(track.press(move, next, period) > 0);
                assertEquals(pose, track.advance(move, next, -2, -1, period));
                assertEquals(hand, track.offGrip(), .001, move.name());
                assertEquals(2, track.swingStage(), move.name());
            }
        }
    }

    @Test
    void drawingAndHoldingOnlyUseTheMainHand() {
        for (MeleeMove move : values()) {
            MeleeTrack track = new MeleeTrack();
            track.draw(move, 40);
            assertEquals(move.style.stow, idle(track, move, 40));
            assertTrue(move.style.stow.y() <= -6, move.name());
            float whole = move.style.draw.end * Math.min(1, (1 + move.tempo) / 2);
            assertTrue(whole >= 6 && whole <= 10, move.name());
            idle(track, move, 40 + .2 * whole);
            assertTrue(track.grip() > .9F);
            assertEquals(0F, track.offGrip());
            idle(track, move, 40 + .65 * whole);
            assertEquals(0F, track.offGrip(), move.name());
            assertEquals(REST, idle(track, move, 40 + whole + .01));
            assertFalse(track.moving());
            assertEquals(1F, track.grip());

            track.draw(move, 80);
            Pose rising = idle(track, move, 83);
            assertNotEquals(REST, rising);
            assertEquals(rising, track.advance(move, 83, -1, -1, 40));
            assertEquals(move.stroke(0).sample(rising, 1 / MeleeTrack.pace(move, 0, 40), 0, false),
                    track.advance(move, 84, 0, -1, 40));
        }
    }

    @Test
    void aSwingAlreadyInTheAirDoesNotCarryOverToTheNextWeapon() {
        MeleeTrack track = new MeleeTrack();
        track.advance(PENNANT, 50, -1, -1, 18);
        assertNotEquals(REST, track.advance(PENNANT, 52, 1, -1, 18));
        assertEquals(REST, track.advance(GUANDAO_PRIME, 52.25, 2, -1, 10));
        assertEquals(REST, track.advance(GUANDAO_PRIME, 53, 3, -1, 10));
        assertFalse(track.moving());
        track.advance(GUANDAO_PRIME, 54, -1, -1, 10);
        assertEquals(GUANDAO_PRIME.stroke(0).sample(REST, 2 / MeleeTrack.pace(GUANDAO_PRIME, 0, 10), 0, false),
                track.advance(GUANDAO_PRIME, 56, 1, -1, 10));

        track.draw(GRAM_PRIME, 60);
        assertEquals(MeleeStyle.GREATSWORD.stow, track.advance(GRAM_PRIME, 60, 4, -1, 29));
        Pose rising = track.advance(GRAM_PRIME, 62, 6, -1, 29);
        assertEquals(MeleeStyle.GREATSWORD.draw.sample(MeleeStyle.GREATSWORD.stow, 2), rising);
    }

    @Test
    void steadyWhiffsWalkThroughTheThreeStrokesAndAPauseStartsOver() {
        for (MeleeMove move : values()) {
            MeleeTrack track = new MeleeTrack();
            var seen = new HashSet<Pose>();
            for (int i = 0; i < 4; i++) {
                double start = 100 + 30 * i;
                int step = i % 3;
                float pace = MeleeTrack.pace(move, step, 30);
                assertTrue(pace > 0 && pace <= move.tempo * 1.12F);
                Pose from = track.advance(move, start, -1, -1, 30);
                for (int tick = 1; tick < 30; tick++) {
                    Pose actual = track.advance(move, start + tick, tick < 6 ? tick : -2, -1, 30);
                    assertEquals(actual, track.advance(move, start + tick, tick < 6 ? tick : -2, -1, 30));
                    if (tick == 3) {
                        assertEquals(move.stroke(step).sample(from, 3 / pace, 0, false), actual, move.name());
                        seen.add(move.stroke(step).lift);
                    }
                }
            }
            assertEquals(3, seen.size(), move.name());
            for (int tick = 0; tick <= 80; tick++) idle(track, move, 220 + tick);
            assertFalse(track.moving());
            track.advance(move, 301, -1, -1, 30);
            assertEquals(move.stroke(0).sample(REST, 3 / MeleeTrack.pace(move, 0, 30), 0, false),
                    track.advance(move, 304, 2, -1, 30));
        }
    }

    @Test
    void anEarlyClickWaitsForTheCancelPointInsteadOfCuttingTheStrikeShort() {
        for (MeleeMove move : values()) {
            MeleeTrack track = new MeleeTrack();
            Stroke first = move.stroke(0);
            float pace = MeleeTrack.pace(move, 0, 40);
            track.advance(move, 100, -1, -1, 40);
            double early = 100D + first.hit * pace;
            for (int tick = 1; 100 + tick < early; tick++) track.advance(move, 100 + tick, Math.min(tick, 3), -1, 40);
            track.advance(move, early, 3, -1, 40);
            track.advance(move, early, -1, -1, 40);
            Pose wanted = first.sample(REST, (float) (early + .5 - 100) / pace, 0, false);
            assertEquals(wanted, track.advance(move, early + .5, 0, -1, 40), move.name());
            double chain = 100D + first.cancel * pace;
            for (double time = early + 1.5; time < chain; time++) track.advance(move, time, 1, -1, 40);
            Pose handoff = first.sample(REST, first.cancel, 0, false);
            assertEquals(0, gap(move.stroke(1).sample(handoff, 1 / MeleeTrack.pace(move, 1, 40), 0, false),
                    track.advance(move, chain + 1, 2, -1, 40)), .0001F, move.name());
            for (int tick = 2; tick <= 90; tick++) track.advance(move, chain + tick, tick < 6 ? tick : -2, -1, 40);
            assertFalse(track.moving());
            assertEquals(1F, track.grip());
            assertEquals(0F, track.offGrip());
        }
    }

    @Test
    void fastAttackSpeedCompressesTheComboWithoutTeleportingTheWeapon() {
        for (MeleeMove move : values()) {
            for (int interval : new int[]{4, 6, 9}) {
                MeleeTrack track = new MeleeTrack();
                Pose previous = REST;
                for (int i = 0; i <= 8 * interval * 7; i++) {
                    double time = 200 + i / 8D;
                    int tick = i / 8;
                    int swing = tick >= 6 * interval ? -2 : i % (8 * interval) == 0 ? -1 : Math.min(5, tick % interval);
                    Pose frame = track.advance(move, time, swing, -1, interval);
                    String at = move.name() + " /" + interval + " @" + time;
                    assertTrue(Math.abs(frame.x() - previous.x()) < 5.5F, at);
                    assertTrue(Math.abs(frame.z() - previous.z()) < 6, at);
                    assertTrue(Math.abs(frame.roll() - previous.roll()) < 60, at);
                    if (tick > 2 && tick < 6 * interval) {
                        assertTrue(track.grip() > .8F, at);
                        assertEquals(move.twoHanded(), track.offGrip() > .8F, at);
                    }
                    previous = frame;
                }
                for (int tick = 0; tick <= 60; tick++) idle(track, move, 200 + 7 * interval + tick);
                assertFalse(track.moving());
                assertEquals(1F, track.grip());
            }
        }
    }

    @Test
    void aBlowAimedAtATargetReportsWhenItLandsAndQueuesOnlyOneAhead() {
        for (MeleeMove move : values()) {
            MeleeTrack track = new MeleeTrack();
            assertEquals(0, track.press(move, 100, 20));
            idle(track, move, 99.5);
            int first = track.press(move, 100, 20);
            assertTrue(first != 0);
            Stroke opening = move.stroke(0), second = move.stroke(1);
            float pace = MeleeTrack.pace(move, 0, 20);
            assertEquals(100 + opening.hit * pace, track.strikeTime(first), 1e-3);
            track.advance(move, 100.5, -2, -1, 20);
            int queued = track.press(move, 101, 20);
            assertTrue(queued != 0 && queued != first);
            assertEquals(queued, track.press(move, 102, 20));
            double chain = 100 + opening.cancel * pace;
            assertEquals(chain + second.hit * MeleeTrack.pace(move, 1, 20), track.strikeTime(queued), 1e-3);
            assertEquals(100 + opening.hit * pace, track.strikeTime(first), 1e-3);
            // 打实以后顿帧把接招的时刻往后推，排着的那一下跟着推。
            track.connect(first);
            float stop = opening.kick.stop() * (move == MACHETE ? .48F : 1);
            double later = track.strikeTime(queued);
            double afterFollow = chain + .88F * stop + second.hit * MeleeTrack.pace(move, 1, 20);
            assertEquals(Math.max(afterFollow, track.strikeTime(first) + 19), later, 1e-3, move.name());
            for (double time = 100.75; time < later + .5; time += .25) track.advance(move, time, -2, -1, 20);
            assertEquals(later, track.strikeTime(queued), 1e-3);
            assertTrue(Double.isNaN(track.strikeTime(first)));
            assertTrue(Double.isNaN(track.strikeTime(0)));
            track.reset();
            assertTrue(Double.isNaN(track.strikeTime(queued)));
        }
        MeleeTrack track = new MeleeTrack();
        idle(track, GRAM_PRIME, 10);
        assertEquals(0, track.press(MACHETE, 10.5, 20));
        assertEquals(0, track.press(GRAM_PRIME, 15, 20));
        track.advance(KUVA_SHILDEG, 20, -2, 3, 20);
        assertEquals(0, track.press(KUVA_SHILDEG, 20.5, 20));
    }

    @Test
    void guandaoBuildsSpeedWithoutLosingItsThirdHitToHurtImmunity() {
        for (boolean same : new boolean[]{true, false}) {
            MeleeTrack track = new MeleeTrack();
            idle(track, GUANDAO_PRIME, 99.5);
            int id = track.press(GUANDAO_PRIME, 100, 10, false);
            double time = 100;
            for (int i = 1; i <= 2; i++) {
                double hit = track.strikeTime(id);
                while (time < hit - .25) track.advance(GUANDAO_PRIME, time += .125, -2, -1, 10);
                assertTrue(track.connect(id));
                float period = 10F / (1 + i * .08F);
                double click = i == 1 ? 110 : 119;
                while (time < click - .125) track.advance(GUANDAO_PRIME, time += .125, -2, -1, period);
                id = track.press(GUANDAO_PRIME, click, period, same);
                double gap = track.strikeTime(id) - hit;
                if (same) assertTrue(gap >= 9.9999, "gap " + gap);
                else if (i == 2) assertTrue(gap < 10, "gap " + gap);
            }
        }
    }

    @Test
    void macheteHandMeetsTheHandleAsItEntersTheFrame() {
        for (float period : new float[]{5, 12, 20}) {
            MeleeTrack track = new MeleeTrack();
            idle(track, MACHETE, 99.5);
            track.press(MACHETE, 100, period);
            track.advance(MACHETE, 100 + .5 * MeleeTrack.pace(MACHETE, 0, period), -2, -1, period);
            assertEquals(1, track.grip(), .001F);
        }
    }

    @Test
    void slowGreatswordRemembersItsStageWithoutFreezingThePose() {
        MeleeTrack track = new MeleeTrack();
        float period = 136.75F;
        double time = 99.5;
        double lastHit = 0;
        for (int i = 0; i < 3; i++) {
            double click = 100 + 119 * i;
            while (time < click) track.advance(PRISMA_VERITUX, time += .25, -2, -1, period);
            assertFalse(track.moving());
            int id = track.press(PRISMA_VERITUX, click, period);
            double hit = track.strikeTime(id);
            assertTrue(hit - lastHit >= 123 || i == 0);
            float startup = PRISMA_VERITUX.stroke(i).hit * MeleeTrack.pace(PRISMA_VERITUX, i, period);
            assertTrue(hit <= click + startup + 12.001);
            while (time < hit - .25) track.advance(PRISMA_VERITUX, time += .25, -2, -1, period);
            assertTrue(track.connect(id));
            assertEquals(i + 1, track.contactStage());
            lastHit = hit;
        }
    }

    @Test
    void bufferedHitsKeepTheirStrengthAcrossAllThreeStrokes() {
        for (MeleeMove move : values()) {
            for (float period : new float[]{6, 10, 14, 20, 26.67F, 28.57F}) {
                MeleeTrack track = new MeleeTrack();
                idle(track, move, 99.5);
                int current = track.press(move, 100, period);
                double time = 100;
                for (int i = 0; i < 3; i++) {
                    double hit = track.strikeTime(current);
                    while (time < hit - .25) {
                        time += .125;
                        track.advance(move, time, -2, -1, period);
                    }
                    assertTrue(track.connect(current));
                    assertEquals(i + 1, track.contactStage(), move.name());
                    if (i == 2) break;
                    int next = track.press(move, time, period);
                    double gap = track.strikeTime(next) - hit;
                    assertTrue(gap >= Math.min(period, Math.max(10, period * .9)) - .001,
                            move + " / " + period + " / " + gap);
                    current = next;
                }
            }
        }
    }

    @Test
    void clickingOnTheCooldownLandsEveryBlowOneCooldownApart() {
        for (MeleeMove move : values()) {
            for (float delay : new float[]{3, 5, 8, 12, 20, 30}) {
                MeleeTrack track = new MeleeTrack();
                idle(track, move, 99.5);
                double last = Double.NaN;
                var ids = new HashSet<Integer>();
                for (int n = 0; n < 7; n++) {
                    double click = 100 + n * delay;
                    for (double time = click - delay + .25; n > 0 && time < click; time += .25) {
                        track.advance(move, time, -2, -1, delay);
                    }
                    int id = track.press(move, click, delay);
                    assertTrue(ids.add(id) && id != 0, move.name() + " /" + delay);
                    double hit = track.strikeTime(id);
                    // 第一下之后都是从架势起手，落点跟点击保持同样的间隔，按冷却点就是按冷却打。
                    if (n > 0) assertEquals(delay, hit - last, .45F * delay, move.name() + " /" + delay + " " + n);
                    assertTrue(hit - click <= delay + 1e-3,
                            move.name() + " /" + delay);
                    last = hit;
                }
            }
        }
    }

    @Test
    void paracesisLateClickKeepsItsOriginalStageBoundary() {
        for (boolean solid : new boolean[]{false, true}) {
            for (int gap = 38; gap <= 41; gap++) {
                MeleeTrack track = new MeleeTrack();
                float period = 20 / .9F;
                track.advance(PARACESIS, 99, -2, -1, period);
                int id = track.press(PARACESIS, 100, period, true);
                for (int t = 101; t <= 100 + gap; t++) {
                    if (solid && t == 105) assertTrue(track.connect(id));
                    track.advance(PARACESIS, t, -2, -1, period);
                }
                track.press(PARACESIS, 100 + gap, period, true);
                assertEquals(gap <= (solid ? 39 : 38) ? 2 : 1, track.swingStage());
            }
        }
    }

    @Test
    void paracesisKeepsTheInputClockAndLinesUpWithTheNextVisibleTick() {
        MeleeTrack track = new MeleeTrack();
        float period = 20 / .9F;
        track.advance(PARACESIS, 99, -2, -1, period);
        assertEquals(0, track.offGrip());
        for (int n = 0; n < 3; n++) {
            int click = 100 + n * 22;
            Stroke path = PARACESIS.stroke(n);
            int id = track.press(PARACESIS, click, period, true);
            assertTrue(id > 0);
            double due = track.strikeTime(id);
            assertEquals(click + path.hit, due, 1e-4);
            double frame = Math.ceil(due);
            for (double t = click; t < click + 22; t += .125) {
                if (t == frame - 1) assertTrue(track.connect(id));
                Pose pose = track.advance(PARACESIS, t, -2, -1, period);
                if (t == frame) assertEquals(0, gap(path.meet, pose), .001);
                if (t == frame - .5) assertTrue(gap(path.meet, pose) > 1);
                if (t >= click + path.antic || n > 0) assertEquals(1, track.offGrip(), .001);
            }
        }
        for (double t = 166; t <= 184; t += .125) track.advance(PARACESIS, t, -2, -1, period);
        assertEquals(0, track.offGrip());
    }

    @Test
    void theCameraLeansWithTheSwingAndJoltsTheMomentTheWeaponLands() {
        for (MeleeMove move : values()) {
            for (boolean target : new boolean[]{false, true}) {
                MeleeTrack track = new MeleeTrack();
                double click = 100;
                for (int n = 0; n < 3; n++, click += 40) {
                    Stroke stroke = move.stroke(n);
                    String at = move.name() + " " + n + " " + target;
                    idle(track, move, click - .0625);
                    int id = track.press(move, click, 40);
                    double hit = track.strikeTime(id);
                    if (!stroke.grinds) hit = Math.ceil(hit);
                    float lean = Math.max(Math.abs(stroke.lean.pitch()),
                            Math.max(Math.abs(stroke.lean.yaw()), Math.abs(stroke.lean.roll())));
                    float jolt = Math.max(Math.abs(stroke.kick.pitch()),
                            Math.max(Math.abs(stroke.kick.yaw()), Math.abs(stroke.kick.roll())));
                    // 随挥和冲击不一定落在同一根轴上，按轴叠起来再取最大的那根。
                    float low = reach(stroke, target ? .7F : .25F), high = reach(stroke, .55F);
                    float peak = 0;
                    // 电锯咬住时镜头跟着抖，单独在下面那条里量。
                    boolean steady = !(stroke.grinds && target);
                    for (double time = click + .125; time < click + 40; time += .125) {
                        if (target && time + 1 >= hit) track.connect(id);
                        // 武器压到落点姿势的那一刻镜头才开始冲，在那之前只有随挥的那一点。
                        if (time >= hit && time - .125 < hit) {
                            assertEquals(0F, gap(stroke.meet, track.advance(move, hit, -2, -1, 40)), .02F, at);
                            assertTrue(tilt(track, hit) <= lean + 1e-3F, at);
                            if (jolt > 0) assertTrue(tilt(track, hit + .3) > lean * .8F + jolt * (target ? .8F : .3F), at);
                        }
                        float before = tilt(track, time);
                        track.advance(move, time, -2, -1, 40);
                        if (time < hit) assertTrue(before <= lean + 1e-3F, at);
                        if (steady) assertEquals(tilt(track, time), before, 1e-4F, at);
                        if (steady) peak = Math.max(peak, before);
                        assertTrue(track.cameraSink(time) >= 0 && track.cameraSink(time) <= 1.8F, at);
                        assertTrue(track.cameraSurge(time) >= 0 && track.cameraSurge(time) <= 2, at);
                    }
                    if (steady) {
                        assertTrue(peak <= 6.8F, at + " " + peak);
                        if (jolt > 0) assertTrue(peak > low, at + " " + peak);
                        if (jolt > 0 && !target) assertTrue(peak < 1.25F * high, at + " " + peak);
                    }
                    assertEquals(0F, tilt(track, click + 39.9), at);
                }
            }
        }
        // 每一下都有镜头反馈，分量跟着武器走：单手的轻，大剑居中，锤最重。
        for (int n = 0; n < 3; n++) {
            MeleeStyle.Kick light = MACHETE.stroke(n).kick, mid = GRAM_PRIME.stroke(n).kick;
            MeleeStyle.Kick heavy = KUVA_SHILDEG.stroke(n).kick;
            // 砍刀的顿帧进游戏时再打四八折。
            assertTrue(mid.stop() > .48F * light.stop() && heavy.stop() > mid.stop());
            assertTrue(Math.abs(heavy.pitch()) > Math.abs(mid.pitch()) && Math.abs(mid.pitch()) > Math.abs(light.pitch()));
        }
        for (MeleeMove move : values()) {
            for (int n = 0; n < 3; n++) {
                assertNotEquals(MeleeStyle.Kick.NONE, move.stroke(n).kick, move.name());
                assertNotEquals(MeleeStyle.Lean.NONE, move.stroke(n).lean, move.name());
            }
        }
        assertTrue(KUVA_SHILDEG.stroke(2).lean.sink() > GRAM_PRIME.stroke(2).lean.sink()
                && GRAM_PRIME.stroke(2).lean.sink() > MACHETE.stroke(2).lean.sink());
    }

    @Test
    void aSolidHitHoldsTheHammerForAMomentAndAWhiffDoesNot() {
        for (MeleeMove move : new MeleeMove[]{KUVA_SHILDEG, ARCA_TITRON, SANCTI_MAGISTAR, GRAM_PRIME}) {
            int n = move.hammer() ? 0 : 2;
            MeleeTrack solid = new MeleeTrack(), whiff = new MeleeTrack();
            double start = 100;
            for (int k = 0; k < n; k++, start += 30) {
                for (MeleeTrack track : new MeleeTrack[]{solid, whiff}) {
                    idle(track, move, start - .5);
                    track.press(move, start, 30);
                    for (int tick = 1; tick < 30; tick++) track.advance(move, start + tick, -2, -1, 30);
                }
            }
            Stroke stroke = move.stroke(n);
            float pace = MeleeTrack.pace(move, n, 30);
            float stop = stroke.kick.stop();
            assertTrue(stop >= .8F && stop <= 1.5F, move.name());
            idle(solid, move, start - .5);
            idle(whiff, move, start - .5);
            int id = solid.press(move, start, 30);
            whiff.press(move, start, 30);
            double contact = solid.strikeTime(id);
            assertEquals(start + stroke.hit * pace, contact, 1e-3);
            Pose hit = null, free = null;
            // 画面对齐到整刻，顿帧也从那一刻算起。
            for (double time = start + .25; time <= Math.ceil(contact - 1e-4) + stop; time += .25) {
                if (time + 1 >= contact) solid.connect(id);
                hit = solid.advance(move, time, -2, -1, 30);
                free = whiff.advance(move, time, -2, -1, 30);
                if (time <= contact) assertEquals(free, hit, move.name());
            }
            float frozen = gap(hit, stroke.meet), loose = gap(free, stroke.meet);
            assertTrue(frozen < .4F * loose, move.name() + " " + frozen + " " + loose);
            double end = start + stroke.whole(move.poise(n) / move.tempo) * pace;
            for (double time = contact + stop + .25; time <= end + .25; time += .25) {
                solid.advance(move, time, -2, -1, 30);
                whiff.advance(move, time, -2, -1, 30);
            }
            if (n == 2) {
                assertFalse(whiff.moving());
                assertTrue(solid.moving());
            }
            for (double time = end + .5; time <= end + stop + 40; time += .25) solid.advance(move, time, -2, -1, 30);
            assertFalse(solid.moving());
        }
    }

    @Test
    void theSawBitesOnlyWhenItConnectsAndStillFitsItsCooldown() {
        // 攻速 1.2 的冷却。
        float cooldown = 20 / 1.2F;
        for (int n = 0; n < 3; n++) {
            MeleeTrack solid = new MeleeTrack(), whiff = new MeleeTrack();
            double start = 100;
            for (int k = 0; k < n; k++, start += 30) {
                for (MeleeTrack track : new MeleeTrack[]{solid, whiff}) {
                    idle(track, KUVA_GHOULSAW, start - .5);
                    track.press(KUVA_GHOULSAW, start, 30);
                    for (int tick = 1; tick < 30; tick++) track.advance(KUVA_GHOULSAW, start + tick, -2, -1, 30);
                }
            }
            Stroke stroke = KUVA_GHOULSAW.stroke(n);
            String at = "saw " + n;
            float hold = stroke.kick.stop();
            assertTrue(stroke.grinds && hold >= 6 && hold <= 10, at);
            assertTrue(stroke.cancel + .88F * hold <= cooldown, at);
            idle(solid, KUVA_GHOULSAW, start - .5);
            idle(whiff, KUVA_GHOULSAW, start - .5);
            int id = solid.press(KUVA_GHOULSAW, start, cooldown);
            whiff.press(KUVA_GHOULSAW, start, cooldown);
            assertEquals(n == 1, solid.sawDownstroke(), at);
            double contact = solid.strikeTime(id);
            float shake = 0, tilt = 0, strongest = 0, bitten = 0;
            Pose entering = null, leaving = null, loose = null;
            for (double time = start + .125; time <= contact + hold + 6; time += .125) {
                if (time + 1 >= contact) solid.connect(id);
                Pose frame = solid.advance(KUVA_GHOULSAW, time, -2, -1, cooldown);
                Pose free = whiff.advance(KUVA_GHOULSAW, time, -2, -1, cooldown);
                assertEquals(0F, whiff.bite(time), at);
                float bite = solid.bite(time);
                strongest = Math.max(strongest, bite);
                if (time <= contact || time >= contact + hold) {
                    assertEquals(0F, bite, at);
                    if (time <= contact) assertEquals(free, frame, at);
                    continue;
                }
                if (entering == null) entering = frame;
                leaving = frame;
                if (bite > .5F) bitten += .125F;
                if (Math.abs(time - contact - 2.5) < .07) loose = free;
                Pose clean = stroke.sample(stroke.lift, stroke.hit + (float) (time - contact) * .12F, 0, true);
                shake = Math.max(shake, (float) Math.hypot(frame.x() - clean.x(), frame.y() - clean.y()));
                float lean = Math.abs(stroke.lean.roll()) + Math.abs(stroke.kick.roll());
                tilt = Math.max(tilt, Math.abs(solid.cameraRoll(time)) - lean);
            }
            assertEquals(1F, strongest, .01F, at);
            // 咬合 0.3 到 0.5 秒，其间锯盘只往里慢慢多送一点；同一时刻挥空的那把早就甩过去了。
            assertTrue(bitten >= 5 && bitten <= 9, at + " " + bitten);
            assertTrue(gap(entering, leaving) < .5F * gap(stroke.meet, stroke.past), at);
            assertTrue(gap(loose, stroke.meet) > 1.8F * gap(leaving, stroke.meet), at);
            assertTrue(shake > .25F && shake < .6F, at + " shake " + shake);
            assertTrue(tilt > .1F && tilt <= .5F, at + " tilt " + tilt);
        }
    }

    @Test
    void hammerHandsCloseUpOnTheWayDownAndThePolearmSlidesThroughTheFrontHand() {
        for (int n = 0; n < 3; n++) {
            Stroke stroke = KUVA_SHILDEG.stroke(n);
            assertTrue(stroke.lift.slide() > 0 && stroke.meet.slide() < 0);
            assertTrue(stroke.past.slide() < 0);
        }
        // 关刀第二段沿纵深前送，其余两段走弧线。
        for (int n = 0; n < 3; n++) {
            Stroke cut = GUANDAO_PRIME.stroke(n);
            assertTrue(cut.lift.slide() > 0 && cut.meet.slide() < -1 && cut.past.slide() <= cut.meet.slide());
            if (n == 1) assertTrue(cut.meet.z() < cut.lift.z() - 6 && cut.past.z() < cut.meet.z() - 3);
            else assertTrue(Math.abs(cut.meet.z() - cut.lift.z()) < 3);
        }
        Stroke stab = DESTREZA_PRIME.stroke(0);
        assertTrue(DESTREZA_PRIME.held(stab.meet).pitch() < -60 && stab.meet.z() < -9 && stab.past.z() < stab.meet.z() - 3);
        assertTrue(stab.lift.z() - stab.meet.z() >= 13);
        assertTrue(PENNANT.stroke(2).lift.z() - PENNANT.stroke(2).meet.z() >= 9);
        assertTrue(DESTREZA_PRIME.stroke(2).meet.z() < DESTREZA_PRIME.stroke(0).meet.z() - 2);
    }

    @Test
    void plungeWaitsForGroundAndInterruptionNeverPlaysTheImpact() {
        for (MeleeMove move : values()) {
            MeleeTrack track = new MeleeTrack();
            idle(track, move, 60);
            track.onSlam(move, 60, 0);
            Pose held = idle(track, move, 63);
            assertNotEquals(REST, held);
            assertEquals(held, idle(track, move, 67));
            track.onSlam(move, 67, 2);
            assertEquals(held, idle(track, move, 67));
            assertEquals(REST, idle(track, move, 70));
            track.onSlam(move, 70, 0);
            idle(track, move, 72);
            track.onSlam(move, 72, 1);
            assertTrue(idle(track, move, 74).pitch() < -30, move.name());
            idle(track, move, 78);
            assertEquals(REST, idle(track, move, 82));
        }
    }

    @Test
    void landingNeedsAnActivePlungeAndNeverRestartsOnDuplicatePackets() {
        MeleeTrack track = new MeleeTrack();
        track.onSlam(GUANDAO_PRIME, 120, 0);
        Pose held = idle(track, GUANDAO_PRIME, 122);
        track.onSlam(GUANDAO_PRIME, 122, 1);
        idle(track, GUANDAO_PRIME, 123);
        track.onSlam(GUANDAO_PRIME, 123, 1);
        assertEquals(GUANDAO_PRIME.plunge(held, 2 / GUANDAO_PRIME.impact, true), idle(track, GUANDAO_PRIME, 124));
        track.reset();
        track.onSlam(GUANDAO_PRIME, 125, 1);
        assertEquals(REST, idle(track, GUANDAO_PRIME, 126));
    }

    @Test
    void theLowScytheReturnsWithBothHandsUnlessAnOffhandItemNeedsTheSpace() {
        for (int hits = 1; hits <= 3; hits++) {
            MeleeTrack track = new MeleeTrack();
            track.draw(CAUSTACYST, 0);
            float support = 0;
            for (double t = 0; t <= 11; t += .125) {
                idle(track, CAUSTACYST, t);
                assertTrue(track.offGrip(true) >= support && track.offGrip(true) - support < .04);
                assertEquals(0, track.offGrip(false));
                support = track.offGrip(true);
            }
            assertEquals(1, support);
            float delay = 20 / CAUSTACYST.referenceSpeed();
            for (int n = 0; n < hits; n++) {
                double start = 12 + n * 16;
                int id = track.press(CAUSTACYST, start, delay, true);
                double contact = Math.ceil(track.strikeTime(id));
                for (double t = start; t < start + (n + 1 == hits ? 40 : 16); t += .125) {
                    if (t == contact - 1) assertTrue(track.connect(id));
                    Pose current = track.advance(CAUSTACYST, t, -2, -1, delay);
                    assertEquals(1, track.offGrip(true));
                    if (t == contact) {
                        assertEquals(n + 1, track.contactStage());
                        assertEquals(1, track.offGrip(false));
                        assertEquals(0, gap(current, CAUSTACYST.stroke(n).meet), .001);
                    }
                }
            }
            assertFalse(track.moving());
            assertEquals(0, track.offGrip(false));
            assertEquals(1, track.offGrip(true));
            assertSame(REST, idle(track, CAUSTACYST, 52 + (hits - 1) * 16));
        }
    }

    @Test
    void hammersKeepBothHandsOnTheShaftAcrossTheConfirmationFrame() {
        for (MeleeMove move : new MeleeMove[]{KUVA_SHILDEG, ARCA_TITRON, SANCTI_MAGISTAR}) checkDrop(move);
    }

    private static void checkDrop(MeleeMove move) {
        MeleeTrack track = new MeleeTrack();
        for (int i = 0; i <= 24; i++) track.advance(move, i, -2, i, 20);
        Pose raised = idle(track, move, 25);
        Pose dropping = idle(track, move, 25.5);
        assertNotEquals(raised, dropping);
        assertEquals(1, track.offGrip());
        assertEquals(0, track.cameraPitch(25.5));
        track.release(move, 25.5);
        assertEquals(dropping, idle(track, move, 25.5));
        assertEquals(1, track.offGrip());
        assertEquals(move.release(raised, 2 / move.releaseDuration()), idle(track, move, 27));
        for (int tick = 28; tick <= 36; tick++) idle(track, move, tick);
        assertEquals(REST, idle(track, move, 37));
        assertEquals(0, track.offGrip());
    }

    @Test
    void onlyAFullHammerChargeCanStartLoweringBeforeConfirmation() {
        for (MeleeMove move : CHARGED) {
            for (int age : new int[]{move.windup() - 1, move.windup()}) {
                MeleeTrack track = new MeleeTrack();
                for (int i = 0; i <= age; i++) track.advance(move, i, -2, i, 20);
                Pose start = idle(track, move, age + 1);
                Pose wait = idle(track, move, age + 2);
                if (move.hammer() && age == move.windup()) {
                    assertEquals(move.startDrop(start, 1), wait);
                    assertEquals(1, track.offGrip());
                } else {
                    assertEquals(start.mix(REST, ease(1F / 3)), wait);
                }
                assertEquals(0, track.cameraPitch(age + 2));
                assertEquals(REST, idle(track, move, age + 4));
                assertEquals(0, track.offGrip());
            }
        }
    }

    @Test
    void cancelLowersTheWeaponAndOnlyConfirmedChargesRelease() {
        assertFalse(REAPER_PRIME.charges());
        assertSame(REST, REAPER_PRIME.charge(40));
        for (MeleeMove move : CHARGED) {
            MeleeTrack track = new MeleeTrack();
            for (int i = 0; i <= 26; i++) {
                Pose p = track.advance(move, i, -2, i, 20);
                if (move == CAUSTACYST) {
                    Pose held = move.held(p);
                    assertTrue(held.roll() >= -21 && held.roll() <= 77 && Math.abs(held.pitch()) < 23);
                    assertTrue(move.span + held.slide() >= 7.15F);
                } else assertTrue(Math.abs(p.roll()) < 40 && Math.abs(p.pitch()) < 52);
                assertTrue(track.cameraPitch(i) >= 0 && track.cameraPitch(i) <= 1);
            }
            Pose holding = track.advance(move, 27, -2, 27, 20);
            assertEquals(holding, track.advance(move, 27, -2, -1, 20));
            assertEquals(REST, track.advance(move, 30, -2, -1, 20));
            track.advance(move, 31, -2, 20, 20);
            track.release(move, 31);
            Pose impact = track.advance(move, 31 + .3 * move.releaseDuration(), -2, -1, 20);
            // 镰是贴着地平线横割，不往下压。
            if (move == CAUSTACYST) {
                Pose held = move.held(impact);
                assertTrue(held.x() < 1.52F && held.twist() > 90.5F, move.name());
            } else assertTrue(impact.pitch() < -40, move.name());
            float peak = 0;
            for (double time = 31 + .3 * move.releaseDuration(); time <= 45; time += .125) {
                track.advance(move, time, -2, -1, 20);
                peak = Math.max(peak, Math.abs(track.cameraPitch(time)));
            }
            assertEquals(move.hammer() ? 2.4F : move == DESTREZA_PRIME ? 1 : move == CAUSTACYST ? .8F : 0, peak, .25F, move.name());
            assertEquals(REST, track.advance(move, 46, -2, -1, 20));
        }
    }

    @Test
    void lateHeavyConfirmationMayRecoverOnceButCannotInterruptANewAction() {
        for (MeleeMove move : CHARGED) {
            MeleeTrack track = new MeleeTrack();
            track.advance(move, 30, -2, 20, 13);
            track.advance(move, 31, -2, -1, 13);
            assertEquals(REST, track.advance(move, 35, -2, -1, 13));
            track.release(move, 36);
            Pose confirmed = track.advance(move, 37.5, -2, -1, 13);
            assertNotEquals(REST, confirmed);
            track.release(move, 37.5);
            assertEquals(move.release(REST, 5 / move.releaseDuration()),
                    track.advance(move, 41, -2, -1, 13));
            track.advance(move, 44, -2, -1, 13);
            assertSame(REST, track.advance(move, 49, -2, -1, 13));
            track.reset();
            track.advance(move, 45, -2, 20, 13);
            track.advance(move, 46, -2, -1, 13);
            track.advance(move, 49, -2, -1, 13);
            track.advance(move, 50, -1, -1, 13);
            track.release(move, 51);
            assertEquals(move.stroke(0).sample(REST, 2 / MeleeTrack.pace(move, 0, 13), 0, false),
                    track.advance(move, 52, 1, -1, 13));
        }
    }

    @Test
    void thePennantLetsGoForItsSpinAndEveryOtherReleaseKeepsItsGrip() {
        for (MeleeMove move : CHARGED) {
            MeleeTrack track = new MeleeTrack();
            for (int i = 0; i <= 22; i++) track.advance(move, i, -2, i, 20);
            assertTrue(track.grip() > .9F);
            assertEquals(move.twoHanded(), track.offGrip() > .9F);
            track.release(move, 22);
            track.advance(move, 24, -2, -1, 20);
            track.advance(move, 22 + .4 * move.releaseDuration(), -2, -1, 20);
            assertEquals(move != PENNANT, track.grip() > .9F, move.name());
            for (int t = 1; t <= 6; t++) {
                track.advance(move, 22 + (.4 + .1 * t) * move.releaseDuration(), -2, -1, 20);
            }
            assertEquals(1, track.grip(), .001, move.name());
        }
    }
}
