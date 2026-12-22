package pers.roinflam.kuvalich.client.motion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.client.motion.MeleeMove.Pose;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Stroke;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.mc112.math.Vector3f;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 武器落到目标上时，走在前面的必须是刃口、镰尖、锤面或剑尖。握向和手腕朝向改坏了这里会拦住。 */
class MeleeEdgeTest {
    private static final float RAD = (float) (Math.PI / 180);

    private static final class Display {
        final Vector3f shift;
        final Quaternionf turn;
        final float scale;

        Display(Vector3f shift, Quaternionf turn, float scale) {
            this.shift = shift;
            this.turn = turn;
            this.scale = scale;
        }
    }

    // 打人的那一面在模型里朝 +x 还是 -x。单刃看刃口薄的那一侧，镰刀看刀尖指的方向，喷射锤看锤面。
    private static int face(MeleeMove move) {
        return switch (move) {
            case MACHETE, PARACESIS, PENNANT, PRISMA_VERITUX, KUVA_SHILDEG -> 1;
            case GUANDAO_PRIME, REAPER_PRIME, CAUSTACYST -> -1;
            default -> 0;
        };
    }

    private static boolean twoFaced(MeleeMove move) {
        return move == MeleeMove.GRAM_PRIME || move == MeleeMove.VITRICA || move == MeleeMove.ARCA_TITRON;
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static Display display(MeleeMove move) throws Exception {
        String path = "/assets/kuvalich/models/item/" + move.name().toLowerCase(Locale.ROOT) + ".json";
        try (Reader in = new InputStreamReader(MeleeEdgeTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            JsonObject hand = new JsonParser().parse(in).getAsJsonObject().getAsJsonObject("display")
                    .getAsJsonObject("firstperson_righthand");
            Vector3f turn = vec(hand.getAsJsonArray("rotation")).mul(RAD);
            return new Display(vec(hand.getAsJsonArray("translation")).div(16),
                    new Quaternionf().rotateX(turn.x).rotateY(turn.y).rotateZ(turn.z), hand.getAsJsonArray("scale").get(0).getAsFloat());
        }
    }

    private static Quaternionf wrist(Pose pose) {
        return new Quaternionf().rotationZYX(pose.roll() * RAD, pose.yaw() * RAD, pose.pitch() * RAD).rotateY(pose.twist() * RAD);
    }

    // 模型上的一点在画面里的位置，单位格。
    private static Vector3f place(Pose pose, Display display, float x, float y, float z) {
        Vector3f point = new Vector3f(x - 8, y - 8, z - 8).mul(display.scale / 16);
        display.turn.transform(point).add(display.shift);
        return wrist(pose).transform(point).add(pose.x() / 16, pose.y() / 16, pose.z() / 16);
    }

    private static Vector3f facing(Pose pose, Display display, float x, float y, float z) {
        return wrist(pose).transform(display.turn.transform(new Vector3f(x, y, z)));
    }

    @Test
    void eachContactShowsAHandButKeepsTheCrosshairClear() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            Display show = display(move);
            for (int step = 0; step < 3; step++) {
                Pose pose = move.held(move.stroke(step).meet);
                boolean visible = false;
                for (int i = 0; i < (move.twoHanded() ? 2 : 1); i++) {
                    float x = i == 0 ? 8 : 8 + move.lateral();
                    float y = i == 0 ? move.rearGrip(1, show.scale) : move.hold + (move.span + pose.slide()) / show.scale;
                    Vector3f hand = place(pose, show, x, y, 8).add(.56F, -.52F, -.72F);
                    String at = move + " " + step + " " + hand;
                    assertTrue(hand.z < 0, at);
                    assertTrue(Math.hypot(hand.x, hand.y) > -.18 * hand.z, at);
                    // 默认 70° 视野、16:9 下至少一个握点在画面内。
                    visible |= Math.abs(hand.y) < -.70F * hand.z && Math.abs(hand.x) < -1.24F * hand.z;
                }
                assertTrue(visible, move + " " + step);
            }
        }
    }


    private static boolean thrust(MeleeMove move, int step) {
        return switch (move) {
            case DESTREZA_PRIME -> step != 1;
            case GUANDAO_PRIME -> step == 1;
            case PENNANT -> step == 2;
            default -> false;
        };
    }

    @Test
    void theStrikingFaceLeadsIntoTheTarget() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            Display display = display(move);
            for (int n = 0; n < 3; n++) {
                Stroke stroke = move.stroke(n);
                boolean stab = thrust(move, n);
                for (int i = 1; i <= 4; i++) {
                    float age = stroke.hit - .1F * i * stroke.strike;
                    Pose before = move.held(stroke.sample(MeleeMove.REST, age - .05F, 0, false));
                    Pose now = move.held(stroke.sample(MeleeMove.REST, age, 0, false));
                    Pose after = move.held(stroke.sample(MeleeMove.REST, age + .05F, 0, false));
                    Vector3f way = place(after, display, 8, 19, 8).sub(place(before, display, 8, 19, 8)).normalize();
                    String at = move.name() + " " + n + " -" + i;
                    if (stab) {
                        assertTrue(way.dot(facing(now, display, 0, 1, 0)) > .7F, at);
                    } else if (move == MeleeMove.KUVA_GHOULSAW) {
                        // 锯片在自己的盘面里走，不拿盘面去拍；走在前面的是露在机身外的那半圈。
                        assertTrue(Math.abs(way.dot(facing(now, display, 0, 0, 1))) < .6F, at);
                        assertTrue(way.dot(facing(now, display, -1, 0, 0)) > .6F, at);
                    } else if (face(move) != 0) {
                        assertTrue(way.dot(facing(now, display, face(move), 0, 0)) > .6F, at);
                    } else if (twoFaced(move)) {
                        assertTrue(Math.abs(way.dot(facing(now, display, 1, 0, 0))) > .6F, at);
                    }
                }
            }
        }
    }

    @Test
    void actualContactPointsCrossTheTargetWithTheEdgeLeading() throws Exception {
        // 弧刃、锤面、锯齿在模型上偏离中轴，不能只量柄轴上一点的速度。
        // 双刃大剑反手回斩用的是另一侧的刃。
        checkContacts(MeleeMove.GRAM_PRIME, 10.14F, 16.1F, 5.88F, 15.7F, 10.15F, 14.8F);
        checkContacts(MeleeMove.PENNANT, 10.1F, 16, 9.93F, 19.7F, 6.38F, 26.81F);
        checkContacts(MeleeMove.PRISMA_VERITUX, 9.68F, 11.7F, 9.73F, 12.3F, 9.82F, 12.05F);
        checkContacts(MeleeMove.VITRICA, 9.56F, 16.15F, 6.39F, 15.48F, 9.54F, 16.42F);
        checkContacts(MeleeMove.MACHETE, 9.26F, 15);
        checkContacts(MeleeMove.DESTREZA_PRIME, 8, 29.6F, 8.32F, 20, 8, 29.6F);
        checkContacts(MeleeMove.GUANDAO_PRIME, 6.93F, 19.6F, 11.55F, 27.65F, 7, 18.98F);
        checkContacts(MeleeMove.KUVA_SHILDEG, 9.7F, 18.86F);
        checkContacts(MeleeMove.ARCA_TITRON, 4.25F, 17.06F);
        checkContacts(MeleeMove.SANCTI_MAGISTAR, 9.7F, 18.95F);
        checkContacts(MeleeMove.REAPER_PRIME, .5F, 12.5F);
        checkContacts(MeleeMove.CAUSTACYST, -6, 22);
        checkContacts(MeleeMove.KUVA_GHOULSAW, -2.3F, 18.4F);
    }

    private static void checkContacts(MeleeMove move, float... points) throws Exception {
        Display display = display(move);
        for (int i = 0; i < 3; i++) {
            Stroke s = move.stroke(i);
            int j = points.length == 2 ? 0 : i * 2;
            float x = points[j], y = points[j + 1];
            Pose at = move.held(s.meet);
            Vector3f point = place(at, display, x, y, 8).add(.56F, -.52F, -.72F);
            String key = move + " " + i;
            assertTrue(point.z < 0 && Math.hypot(point.x, point.y) < -.06F * point.z, key);
            boolean stab = thrust(move, i);
            for (int step = -3; step <= 1; step++) {
                float t = s.hit + .04F * step;
                Pose before = move.held(s.sample(MeleeMove.REST, t - .01F, 0, false));
                Pose during = move.held(s.sample(MeleeMove.REST, t, 0, false));
                Pose after = move.held(s.sample(MeleeMove.REST, t + .01F, 0, false));
                Vector3f v = place(after, display, x, y, 8).sub(place(before, display, x, y, 8)).normalize();
                Vector3f leading = stab ? facing(during, display, 0, 1, 0)
                        : facing(during, display, Math.signum(x - 8), 0, 0);
                assertTrue(v.dot(leading) > .90F, key + " " + step);
                assertTrue(Math.abs(v.dot(facing(during, display, 0, 0, 1))) < .2F, key + " " + step);
            }
        }
    }

    @Test
    void theThrustAndNeighbouringSweepReadFromDifferentDirections() throws Exception {
        for (MeleeMove move : new MeleeMove[]{MeleeMove.GUANDAO_PRIME, MeleeMove.PENNANT}) {
            Display show = display(move);
            Pose second = move.held(move.stroke(1).meet);
            Pose third = move.held(move.stroke(2).meet);
            Vector3f a = place(second, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            Vector3f b = place(third, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            assertTrue(a.x > -.4F * a.z, move.name());
            if (move == MeleeMove.GUANDAO_PRIME) assertTrue(b.x < .35F * b.z);
            else assertTrue(Math.abs(b.x) < -.1F * b.z && b.y < .32F * b.z);
        }
    }

    @Test
    void idleGripStaysVisibleAndLongHaftsHaveRoomForBothHands() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            Display display = display(move);
            Vector3f idle = place(move.held(MeleeMove.REST), display, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            assertTrue(idle.z < 0 && idle.x > 0 && idle.x < -.96F * idle.z, move.name());
            assertTrue(idle.y < 0 && idle.y > .62F * idle.z, move.name());
            if (move.span <= 0 || move.lateral() != 0) continue;
            for (int i = 0; i < 3; i++) {
                Stroke s = move.stroke(i);
                for (float t = 0; t < s.settle; t += .125F) {
                    Pose p = move.held(s.sample(i == 0 ? MeleeMove.REST : move.stroke(i - 1).guard, t, 0, true));
                    Vector3f front = place(p, display, 8, move.hold + (move.span + p.slide()) / display.scale, 8)
                            .add(.56F, -.52F, -.72F);
                    // 抡到身侧时双手已经出画，只管还看得见的那些帧。
                    if (Math.abs(front.x) > -1.24F * front.z) continue;
                    assertTrue(front.z < -.6F && front.y < -.32F * front.z, move + " " + i + " " + t);
                }
                Pose p = move.held(s.meet);
                Vector3f a = place(p, display, 8, move.hold, 8).add(.56F, -.52F, -.72F);
                Vector3f b = place(p, display, 8, move.hold + (move.span + p.slide()) / display.scale, 8)
                        .add(.56F, -.52F, -.72F);
                assertTrue(Math.hypot(a.x / a.z - b.x / b.z, a.y / a.z - b.y / b.z) > .29, move + " " + i);
            }
        }
    }

    @Test
    void paracesisCarriesTheHiltAcrossAndKeepsTheBladeInView() throws Exception {
        MeleeMove move = MeleeMove.PARACESIS;
        Display show = display(move);
        for (int n = 0; n < 3; n++) {
            Stroke s = move.stroke(n);
            Pose p = move.held(s.meet);
            Vector3f hand = place(p, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            Vector3f tip = place(p, show, 5.95F, 28.1F, 8).add(.56F, -.52F, -.72F);
            assertTrue(tip.z < 0);
            assertTrue(Math.hypot(tip.x / tip.z - hand.x / hand.z, tip.y / tip.z - hand.y / hand.z) > .85);
            Vector3f ready = place(move.held(s.lift), show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            if (n < 2) {
                float side = n == 0 ? 1 : -1;
                assertTrue(side * ready.x > -.65F * ready.z);
                assertTrue(side * hand.x < .4F * hand.z);
            } else {
                assertTrue(ready.y > hand.y + .32F);
            }
        }
    }

    @Test
    void paracesisEdgeAndBothHandsStayInFrameAtContact() throws Exception {
        MeleeMove move = MeleeMove.PARACESIS;
        Display show = display(move);
        Vector3f idleHand = place(move.held(MeleeMove.REST), show, 8, move.hold, 8)
                .add(.56F, -.52F, -.72F);
        assertTrue(idleHand.z < 0 && idleHand.x > 0 && idleHand.x < -idleHand.z);
        assertTrue(idleHand.y < 0 && idleHand.y > .59F * idleHand.z);
        assertTrue(move.hold < 3.5F && move.hold > 2.5F && move.span < -5);
        Pose carry = move.held(MeleeMove.REST);
        Vector3f toTarget = new Vector3f(0,0,-2.74F).sub(idleHand);
        Vector3f shaft = facing(carry, show, 0, 1, 0);
        toTarget.fma(-shaft.dot(toTarget), shaft).normalize();
        assertTrue(toTarget.dot(facing(carry, show, 1, 0, 0)) > .999F);
        assertTrue(Math.abs(toTarget.dot(facing(carry, show, 0, 0, 1))) < .01F);
        for (int step = 0; step < 3; step++) {
            Stroke stroke = move.stroke(step);
            Pose pose = move.held(stroke.meet);
            Vector3f a = place(pose, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            Vector3f b = place(pose, show, 8, move.hold + move.span / show.scale, 8).add(.56F, -.52F, -.72F);
            assertTrue(a.z < 0 && b.z < 0);
            assertTrue(Math.abs(a.y / a.z) < .61 && Math.abs(b.y / b.z) < .61);
            assertTrue(Math.abs(a.x / a.z) < 1 && Math.abs(b.x / b.z) < 1);
            assertTrue(Math.hypot(a.x / a.z - b.x / b.z, a.y / a.z - b.y / b.z) > .2);
            boolean vertical = step == 2 && Math.abs(a.x / a.z) < .12F;
            float edgeX = vertical ? 8.60F : 8.68F;
            float edgeY = vertical ? 10.81F : 14.875F;
            // 模型银色窄边的接触点。按中线量会漏掉刀面横着经过的情况。
            Vector3f edge = place(pose, show, edgeX, edgeY, 8).add(.56F, -.52F, -.72F);
            assertTrue(Math.hypot(edge.x, edge.y) < -.085F * edge.z);
            assertTrue(Math.abs(facing(pose, show, 0, 0, 1).z) < .68F);
            for (int k = -5; k <= 2; k++) {
                float age = stroke.hit + .06F * k;
                Pose before = move.held(stroke.sample(MeleeMove.REST, age - .01F, 0, false));
                Pose at = move.held(stroke.sample(MeleeMove.REST, age, 0, false));
                Pose after = move.held(stroke.sample(MeleeMove.REST, age + .01F, 0, false));
                Vector3f velocity = place(after, show, edgeX, edgeY, 8)
                        .sub(place(before, show, edgeX, edgeY, 8)).normalize();
                assertTrue(velocity.dot(facing(at, show, 1, 0, 0)) > .93F, step + " / " + k);
                assertTrue(Math.abs(velocity.dot(facing(at, show, 0, 0, 1))) < .18F, step + " / " + k);
            }
        }
    }

    private static Vector3f machetePalm(Pose pose, Display display) {
        MeleeMove move = MeleeMove.MACHETE;
        return place(move.held(pose), display, 8, move.hold, 8).add(.56F, -.52F, -.72F);
    }

    @Test
    void macheteSleeveStaysLowAndTheNextCutStartsAtTheRightEdge() throws Exception {
        MeleeMove move = MeleeMove.MACHETE;
        Display display = display(move);
        for (int n : new int[]{0, 2}) {
            Stroke swing = move.stroke(n);
            Pose start = n == 0 ? MeleeMove.REST : move.stroke(1).guard;
            int crossings = 0;
            for (float t = swing.antic; t < swing.hit; t += .04F) {
                Vector3f palm = machetePalm(swing.sample(start, t, 0, false), display);
                if (Math.abs(palm.x) < -.21F * palm.z) {
                    assertTrue(palm.y < .265F * palm.z, "sleeve " + n + " " + palm);
                    crossings++;
                }
            }
            assertTrue(crossings >= 3);
        }
        Stroke previous = move.stroke(1), last = move.stroke(2);
        for (float t = 0; t < last.antic; t += .06F) {
            Vector3f palm = machetePalm(last.sample(previous.guard, t, 0, true), display);
            assertTrue(palm.x > -.68F * palm.z && palm.x < -1.24F * palm.z, "return " + palm);
        }
    }

    @Test
    void machetePassesTheCentreWithTheHandToTheSide() throws Exception {
        MeleeMove move = MeleeMove.MACHETE;
        Display display = display(move);
        for (int n = 0; n < 3; n++) {
            Stroke stroke = move.stroke(n);
            Pose pose = move.held(stroke.meet);
            Vector3f palm = place(pose, display, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            assertTrue(palm.z < -.6F && Math.abs(palm.x) > .14F && palm.y < 0, "palm " + n);
            assertTrue(n == 1 ? palm.x > 0 : palm.x < 0);
            Vector3f edge = place(pose, display, 8, 15, 8).add(.56F, -.52F, -.72F);
            assertTrue(edge.z < 0 && Math.hypot(edge.x, edge.y) < -.19 * edge.z, "edge " + n + " " + edge);
            Vector3f exit = place(move.held(stroke.past), display, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            assertTrue(n == 1 ? exit.x > -1.24F * exit.z : exit.y < .7F * exit.z, "exit " + n + " " + exit);
        }
    }

    @Test
    void hammerHeadsReachTheTargetOnTheFirstHit() throws Exception {
        for (MeleeMove move : new MeleeMove[]{MeleeMove.KUVA_SHILDEG, MeleeMove.ARCA_TITRON}) {
            boolean shildeg = move == MeleeMove.KUVA_SHILDEG;
            Vector3f face = place(move.held(move.stroke(0).meet), display(move), shildeg ? 9.7F : 4.25F,
                    shildeg ? 18.86F : 17.06F, 8).add(.56F, -.52F, -.72F);
            assertTrue(face.z < 0 && Math.hypot(face.x, face.y) < -.10 * face.z, move + " " + face);
        }
    }

    @Test
    void theSawRimStaysInViewAsTheFirstTwoSwingsWindUp() throws Exception {
        MeleeMove saw = MeleeMove.KUVA_GHOULSAW;
        Display show = display(saw);
        for (int step = 0; step < 2; step++) {
            Stroke stroke = saw.stroke(step);
            Pose from = step == 0 ? MeleeMove.REST : saw.stroke(0).guard;
            for (int i = 0; i <= 50; i++) {
                Pose pose = saw.held(stroke.sample(from, stroke.hit * i / 50, 0, false));
                for (int j = 0; j < 24; j++) {
                    double angle = Math.PI * j / 12;
                    Vector3f rim = place(pose, show, 3.7F + 6 * (float) Math.cos(angle),
                            18.4F + 6 * (float) Math.sin(angle), 8).add(.56F, -.52F, -.72F);
                    assertTrue(Math.abs(rim.x) < -1.22F * rim.z && Math.abs(rim.y) < -.69F * rim.z,
                            step + " " + i + " " + rim);
                }
            }
        }
    }

    @Test
    void theLongGripsMakeRoomForBothCuffsAndReturnToRest() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            float scale = display(move).scale;
            assertTrue(move.rearGrip(0, scale) == move.hold);
            float travel = (move.hold - move.rearGrip(1, scale)) * scale;
            float expected = switch (move) {
                case KUVA_SHILDEG -> .86F;
                case ARCA_TITRON -> .96F;
                case SANCTI_MAGISTAR -> 2;
                case REAPER_PRIME -> 1;
                case CAUSTACYST -> 1.18F;
                default -> 0;
            };
            assertTrue(Math.abs(travel - expected) < .001F);
            assertTrue(Math.abs((move.hold - move.rearGrip(.5F, scale)) * scale - travel / 2) < .001F);
            if (expected == 0) continue;
            float minimum = switch (move) {
                case KUVA_SHILDEG, ARCA_TITRON -> 7.7F;
                case CAUSTACYST -> 7.05F;
                default -> 9.5F;
            };
            for (int step = 0; step < 3; step++) {
                Stroke stroke = move.stroke(step);
                for (int i = 0; i <= 50; i++) {
                    Pose pose = stroke.sample(MeleeMove.REST, stroke.settle * i / 50, 0, true);
                    float gap = move.span + pose.slide() + travel;
                    assertTrue(gap > minimum, move + " " + step + " " + gap);
                }
            }
        }
    }

    @Test
    void theMagistarSwingsInFromTheSideAndDropsFromAbove() throws Exception {
        MeleeMove move = MeleeMove.SANCTI_MAGISTAR;
        Display display = display(move);
        Pose ready = move.charge(move.windup());
        Vector3f high = hammerFace(move.held(ready), display);
        Vector3f side = hammerFace(move.held(move.stroke(0).lift), display);
        assertTrue(high.y > 0 && side.x / -side.z > high.x / -high.z + .15F, high + " " + side);
        for (float t : new float[]{.17F, move.releaseHit()}) {
            Pose pose = move.held(move.release(ready, t));
            Vector3f head = hammerFace(pose, display);
            assertTrue(head.z < 0 && Math.hypot(head.x, head.y) < -.08F * head.z, head.toString());
            for (float y : new float[]{move.rearGrip(1, display.scale), move.hold + (move.span + pose.slide()) / display.scale}) {
                Vector3f palm = place(pose, display, 8, y, 8).add(.56F, -.52F, -.72F);
                assertTrue(Math.hypot(palm.x / palm.z - head.x / head.z, palm.y / palm.z - head.y / head.z) > .24, palm.toString());
            }
        }
    }

    private static Vector3f hammerFace(Pose pose, Display display) {
        return place(pose, display, 9.7F, 18.95F, 8).add(.56F, -.52F, -.72F);
    }

    @Test
    void forearmsMirrorWithoutChangingLengthOrGrippingTheOtherWay() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            Display display = display(move);
            for (int i = 0; i < 3; i++) {
                Stroke stroke = move.stroke(i);
                for (Pose key : new Pose[]{stroke.lift, stroke.meet, stroke.past, stroke.guard}) {
                    Pose pose = move.held(key);
                    Vector3f shaft = facing(pose, display, 0, 1, 0).normalize();
                    for (boolean main : new boolean[]{true, false}) {
                        float y = main ? move.rearGrip(1, display.scale) : move.hold + (move.span + pose.slide()) / display.scale;
                        Vector3f point = place(pose, display, main ? 8 : 8 + move.lateral(), y, 8).add(.56F, -.52F, -.72F);
                        point.x += (main ? 1 : -1) * move.palmOffset(1, shaft, .56F + pose.x()/16, -.72F + pose.z()/16);
                        if (main && move == MeleeMove.KUVA_GHOULSAW) point.z += 1.44F / 16;
                        boolean straight = move.twoHanded() && move.lateral() == 0;
                        Vector3f arm = move.forearm(main, 1, straight ? shaft : null, point);
                        Vector3f mirror = move.forearm(main, -1, straight ? new Vector3f(-shaft.x, shaft.y, shaft.z) : null,
                                new Vector3f(-point.x, point.y, point.z));
                        assertTrue(arm.y > 0 && Math.abs(arm.length() - 1) < .0001F);
                        assertTrue(mirror.equals(-arm.x, arm.y, arm.z));
                    }
                }
            }
        }
    }

    @Test
    void theSecondBiteLeavesTheLowerRimVisible() throws Exception {
        MeleeMove saw = MeleeMove.KUVA_GHOULSAW;
        Pose contact = saw.held(saw.stroke(1).meet);
        Display display = display(saw);
        Vector3f tooth = place(contact, display, -2.3F, 18.4F, 8).add(.56F, -.52F, -.72F);
        assertTrue(tooth.z < 0 && Math.hypot(tooth.x, tooth.y) < -.05 * tooth.z, tooth.toString());
        float height = saw.hold + (saw.span + contact.slide()) / display.scale;
        Vector3f hand = place(contact, display, 8 + saw.lateral(), height, 8).add(.56F, -.52F, -.72F);
        assertTrue(hand.z < 0 && hand.x / -hand.z > .25F && hand.y < 0, hand.toString());
        Stroke stroke = saw.stroke(1);
        for (int i = 0; i <= 20; i++) {
            Pose pose = saw.held(stroke.sample(saw.stroke(0).guard, stroke.hit + stroke.follow * i / 20, 0, true));
            Vector3f housing = place(pose, display, 7, 14, 8).add(.56F, -.52F, -.72F);
            Vector3f edge = place(pose, display, -2.3F, 18.4F, 8).add(.56F, -.52F, -.72F);
            assertTrue(housing.z < 0 && housing.x > -.24F * housing.z, housing.toString());
            assertTrue(Math.hypot(edge.x, edge.y) < -.08 * edge.z, edge.toString());
        }
    }

    @Test
    void theScytheBladesMeetTheCrosshair() throws Exception {
        // 分别取银刃和骨刃的刃腹。第一人称手部原点与视野由渲染器固定。
        for (MeleeMove move : new MeleeMove[]{MeleeMove.REAPER_PRIME, MeleeMove.CAUSTACYST}) {
            Display display = display(move);
            boolean reaper = move == MeleeMove.REAPER_PRIME;
            for (int n = 0; n < 3; n++) {
                Pose contact = move.held(move.stroke(n).meet);
                Vector3f edge = place(contact, display, reaper ? .5F : -6, reaper ? 12.5F : 22, 8)
                        .add(.56F, -.52F, -.72F);
                // 70° 视野下偏移不超过画面高度的 5%。
                assertTrue(edge.z < 0 && Math.hypot(edge.x, edge.y) < -.07 * edge.z, move + " " + n + " " + edge);
            }
        }
    }

    @Test
    void theSpinAndTheReapLeadWithTheEdge() throws Exception {
        for (MeleeMove move : new MeleeMove[]{MeleeMove.PENNANT, MeleeMove.CAUSTACYST}) {
            Display display = display(move);
            Pose from = move.charge(move.windup());
            for (float t = move.releaseHit() - .08F; t <= move.releaseHit() + .021F; t += .02F) {
                Vector3f way = place(move.held(move.release(from, t + .005F)), display, 8, 19, 8)
                        .sub(place(move.held(move.release(from, t - .005F)), display, 8, 19, 8)).normalize();
                assertTrue(way.dot(facing(move.held(move.release(from, t)), display, face(move), 0, 0)) > .6F, move.name() + " " + t);
            }
        }
    }

    @Test
    void caustacystRestsAcrossTheLowerViewWithTheHeadClearOfCenter() throws Exception {
        MeleeMove move = MeleeMove.CAUSTACYST;
        Display show = display(move);
        Pose rest = move.held(MeleeMove.REST);
        Vector3f rear = place(rest, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
        Vector3f front = place(rest, show, 8, move.hold + move.span / show.scale, 8)
                .add(.56F, -.52F, -.72F);
        Vector3f edge = place(rest, show, -6, 22, 8).add(.56F, -.52F, -.72F);
        assertTrue(rear.x > .35F && front.x < -.18F && front.y > rear.y);
        assertTrue(front.y < .28F * front.z && rear.y < .45F * rear.z);
        assertTrue(edge.z < 0 && edge.x < .18F * edge.z && edge.x > 1.18F * edge.z);
        assertTrue(facing(rest, show, 0, 1, 0).x < -.9F);
        Pose carrying = move.held(MeleeMove.REST, 0);
        Vector3f head = place(carrying, show, 8, 22, 8).add(.56F, -.52F, -.72F);
        assertTrue(head.x < 0 && head.y > .12F * head.z);
        assertTrue(place(carrying, show, 8, move.hold, 8).add(.56F, -.52F, -.72F).distance(rear) < .001F);
    }

    @Test
    void theEdgeFacesAwayFromThePlayerAtRest() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            if (face(move) == 0) continue;
            Display show = display(move);
            Pose pose = move.held(MeleeMove.REST);
            Vector3f hand = place(pose, show, 8, move.hold, 8).add(.56F, -.52F, -.72F);
            Vector3f view = new Vector3f(0, 0, -2.74F).sub(hand);
            Vector3f axis = facing(pose, show, 0, 1, 0);
            view.fma(-axis.dot(view), axis).normalize();
            assertTrue(view.dot(facing(pose, show, face(move), 0, 0)) > .96F, move.name());
        }
    }

    @Test
    void theTwoHammerHeadsStayAheadOfTheHandsOnRelease() throws Exception {
        for (MeleeMove move : new MeleeMove[]{MeleeMove.KUVA_SHILDEG, MeleeMove.ARCA_TITRON}) {
            Display show = display(move);
            boolean horn = move == MeleeMove.KUVA_SHILDEG;
            float x = horn ? 9.7F : 4.25F;
            float y = horn ? 18.86F : 17.06F;
            Pose raised = move.charge(move.windup());
            Vector3f ready = place(move.held(raised), show, x, y, 8).add(.56F, -.52F, -.72F);
            assertTrue(ready.y > 0 && ready.x > 0 && ready.z < 0, move + " " + ready);
            for (float t : new float[]{.17F, move.releaseHit()}) {
                Pose pose = move.held(move.release(raised, t));
                Vector3f face = place(pose, show, x, y, 8).add(.56F, -.52F, -.72F);
                assertTrue(face.z < 0 && Math.hypot(face.x, face.y) < -.08F * face.z, move + " " + face);
                for (float h : new float[]{move.rearGrip(1, show.scale), move.hold + (move.span + pose.slide()) / show.scale}) {
                    Vector3f palm = place(pose, show, 8, h, 8).add(.56F, -.52F, -.72F);
                    assertTrue(Math.hypot(palm.x / palm.z - face.x / face.z, palm.y / palm.z - face.y / face.z) > .24,
                            move + " " + t + " " + palm);
                }
            }
        }
    }

    @Test
    void theHornSwingsBackFromTheLeftAndFinishesWithAVerticalDrop() throws Exception {
        MeleeMove move = MeleeMove.KUVA_SHILDEG;
        Display show = display(move);
        for (int i = 0; i < 3; i++) {
            Stroke s = move.stroke(i);
            Vector3f lift = place(move.held(s.lift), show, 9.7F, 18.86F, 8).add(.56F, -.52F, -.72F);
            Vector3f past = place(move.held(s.past), show, 9.7F, 18.86F, 8).add(.56F, -.52F, -.72F);
            float dx = lift.x / -lift.z - past.x / -past.z;
            float dy = lift.y / -lift.z - past.y / -past.z;
            if (i == 0) assertTrue(dx > .7F && dy > .3F);
            if (i == 1) assertTrue(dx < -.85F && dy < -.24F);
            if (i == 2) assertTrue(dy > .58F && dy > Math.abs(dx));
        }
    }

    @Test
    void theVerituxPommelPassesBesideTheFrontSleeve() throws Exception {
        MeleeMove move = MeleeMove.PRISMA_VERITUX;
        Display show = display(move);
        Stroke hit = move.stroke(0);
        for (int i = 0; i <= 40; i++) {
            float t = hit.antic + hit.strike * i / 40;
            Pose pose = move.held(hit.sample(MeleeMove.REST, t, 0, false));
            Vector3f axis = facing(pose, show, 0, 1, 0).normalize();
            float x = .56F + pose.x() / 16, z = -.72F + pose.z() / 16;
            float offset = move.palmOffset(1, axis, x, z);
            assertTrue(move.palmOffset(-1, new Vector3f(-axis.x, axis.y, axis.z), -x, z) == -offset);
            float spread = 32 * offset - axis.x * (move.span + pose.slide());
            assertTrue(spread > 4.5F, "t=" + t + ", gap=" + spread);
        }
    }

    @Test
    void rigidSleevesReachOutsideTheView() throws Exception {
        for (MeleeMove move : MeleeMove.values()) {
            Display show = display(move);
            for (int n = 0; n < 3; n++) {
                Stroke s = move.stroke(n);
                Pose from = n == 0 ? MeleeMove.REST : move.stroke(n - 1).guard;
                for (int i = 0; i <= 100; i++) {
                    float t = s.settle * i / 100;
                    float joinAt = move == MeleeMove.KUVA_GHOULSAW ? .49F : .82F;
                    float off = n == 0 && move != MeleeMove.CAUSTACYST ? MeleeMove.ease(t / (s.antic * joinAt)) : 1;
                    sleeves(move, show, s.sample(from, t, 0, true), 1, move.twoHanded() ? off : 0);
                }
            }
            MeleeTrack fall = new MeleeTrack();
            fall.advance(move, 0, -2, -1, 20);
            fall.onSlam(move, 1, 0);
            for (int i = 0; i <= 128; i++) {
                float t = 1 + i / 8F;
                if (i == 32) fall.onSlam(move, t, 1);
                Pose pose = fall.advance(move, t, -2, -1, 20);
                sleeves(move, show, pose, fall.grip(), fall.offGrip(true));
            }
            if (!move.charges()) continue;
            MeleeTrack track = new MeleeTrack();
            for (int i = 0; i < 38 * 8; i++) {
                float t = i / 8F;
                if (t == 24) track.release(move, t);
                Pose pose = track.advance(move, t, -2, t < 24 ? t : -1, 20);
                sleeves(move, show, pose, track.grip(), track.offGrip(true));
            }
        }
    }

    private static void sleeves(MeleeMove move, Display show, Pose frame, float grip, float off) {
        Pose pose = move.held(frame);
        Vector3f shaft = move.twoHanded() && move.lateral() == 0 ? facing(pose, show, 0, 1, 0).normalize() : null;
        for (boolean main : new boolean[]{true, false}) {
            if ((main ? grip : off) <= 0) continue;
            float h = main ? move.rearGrip(off, show.scale) : move.hold + (move.span + pose.slide()) / show.scale;
            Vector3f hand = place(pose, show, main ? 8 : 8 + move.lateral(), h, 8).add(.56F, -.52F, -.72F);
            hand.x += move.palmOffset(1, shaft, .56F + pose.x()/16, -.72F + pose.z()/16) * (main ? off : -1);
            if (main && move == MeleeMove.KUVA_GHOULSAW) hand.z += 1.44F / 16;
            if (main) hand.lerp(new Vector3f(.61F, -.97F, -.5F), 1 - grip);
            else hand.lerp(new Vector3f(-.54F, -.98F, -.58F), 1 - off);
            Vector3f arm = move.forearm(main, 1, shaft, hand);
            float length = shaft == null ? (main ? 10.1F : 12) : (main ? 10.35F : 10.68F);
            Vector3f elbow = new Vector3f(hand).mul(16).fma(.25F - length, arm);
            Vector3f up = new Vector3f(0, 1, 0).fma(-arm.y, arm).normalize();
            Vector3f side = arm.cross(up, new Vector3f());
            if (shaft != null) {
                up.mul(.62F).fma(.38F, shaft).fma(main ? -.075F : .075F, side);
                up.fma(-up.dot(arm), arm).normalize();
            } else {
                float lean = Math.min(50, Math.max(-50, pose.roll() * .5F));
                float low = MeleeMove.ease((-pose.pitch() - 13) / 78);
                float roll = main ? (move.twoHanded() ? -11 - 14 * low + .28F * lean
                        : -14 + pose.roll() * .23F + pose.twist() * .11F) : 13 - 24 * low + .42F * lean;
                up.rotateAxis(roll * RAD, arm.x, arm.y, arm.z);
            }
            arm.cross(up, side);
            // 16:9 画面下沿或侧边至少有一边能盖住整块袖口，包括外层皮肤。
            float bottom = outside(new Vector3f(0, -1, .705F), elbow, up, side);
            float edge = outside(new Vector3f(Math.signum(elbow.x), 0, 1.25F), elbow, up, side);
            float margin = Math.max(bottom, edge);
            assertTrue(arm.isFinite() && Math.abs(arm.length() - 1) < .0001F && margin > 0,
                    () -> move + " " + main + " " + margin + " " + frame);
        }
    }

    private static float outside(Vector3f plane, Vector3f elbow, Vector3f up, Vector3f side) {
        return plane.dot(elbow) - 2.25F * (Math.abs(plane.dot(up)) + Math.abs(plane.dot(side)));
    }
}
