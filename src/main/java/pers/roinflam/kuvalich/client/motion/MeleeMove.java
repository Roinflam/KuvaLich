package pers.roinflam.kuvalich.client.motion;

import javax.annotation.Nullable;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Kick;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Path;
import pers.roinflam.kuvalich.client.motion.MeleeStyle.Stroke;
import pers.roinflam.kuvalich.item.weapon.Caustacyst;
import pers.roinflam.kuvalich.item.weapon.DestrezaPrime;

import static pers.roinflam.kuvalich.client.motion.MeleeStyle.k;
import com.github.bsideup.jabel.Desugar;

/**
 * 每件武器的握法和节奏。偏移单位为物品像素，转角单位为度。
 * hold 是主手在模型柄轴上的高度，span 是副手沿柄离主手的距离（画面像素，负数靠柄尾，0 为单手），
 * impact 是下坠落地那一下的时长。
 */
enum MeleeMove {
    KUVA_SHILDEG(MeleeStyle.HAMMER, 1.05F, 2.68F, 7.38F, 8.9F, p(1.97, .74, -4.83, -23, -2, 12, 27.164),
            k(1.094, -1.87, 5.963, -6, 60.542, -28.946, -18.729, .297),
            arc(.07F, .16F, .42F, .70F,
                    k(-.254, -1.11, 5.321, -30, 58.225, -37.121, -29.814, .097),
                    k(-2.52, -.515, 4.56, -47.372, 44.69, -29.093, -37.451, -.175),
                    k(-6.385, -3.856, 5.286, -52, 28.65, -2.016, -27.109, -.243),
                    k(-4.63, -3.06, 4.17, -18, 2, 31, 3.836, -.29)),
            MeleeCombo.kuvaShildeg()),
    ARCA_TITRON(MeleeStyle.HAMMER, 1, 2.3F, 7.21F, 8.5F, p(1.93, .54, -4.42, -19, -1, 18, 20.6),
            k(-.516, -1.287, 5.197, -14, 34.881, -17.684, 3.884, .19),
            arc(.07F, .16F, .42F, .70F,
                    k(-1.399, .121, 5.632, -35, 47.76, -35.325, -27.073, .048),
                    k(-2.788, 1.374, 6.01, -49.77, 41.26, -35.417, -42.023, -.159),
                    k(-4.56, -3.593, 4.397, -56, 16.739, -11.925, -19.768, -.304),
                    k(-6.13, -2.94, 3.53, -15, 1, 35, 15.4, -.23)),
            MeleeCombo.arcaTitron()),
    SANCTI_MAGISTAR(MeleeStyle.HAMMER, .95F, 2.49F, 7.9F, 8, p(1.69, 1.65, -2.59, -28, 2, 19, 17.391),
            k(.621, -3.824, 2.906, -7, 51.071, -37.079, -6.481, .079),
            arc(.07F, .16F, .42F, .70F,
                    k(-.707, -2.655, 2.868, -29, 51.659, -46.974, -14.6, -.015),
                    k(-2.338, -1.287, 2.515, -43.563, 38.688, -37.76, -24.506, -.235),
                    k(-4.216, -4.05, 2.865, -46.5, 34.227, -11.047, -4.186, -.251),
                    k(-6.75, -4.08, 2.12, -13, -2, 39, 31.609, -.21)),
            MeleeCombo.sanctiMagistar()),
    GRAM_PRIME(MeleeStyle.GREATSWORD, 1.05F, 2.89F, -5.94F, 8.1F, p(1.87, 2.15, -1.16, 4, 1, 27, 11.169),
            p(0.35,0.3,-1, 2,-13,-12),
            crush(p(-.62,2.05,-1.61, 5,-14,-8,8), p(-6.94,.57,-2.3, -23,9,10,26), p(-8.4,-2.64,-4.94, -70,4,12,40), p(-7.35,-2.89,-3.83, -52,-19,17,39)),
            MeleeCombo.gramPrime()),
    PARACESIS(MeleeStyle.CURVED_GREATSWORD, 1, 2.9F, -5.535F, 7.8F, p(1.341, 2.333, -1.13, 12, -2, 35.5, 10.427),
            p(0.4,0.8,-1, 4,-17,-5),
            thrust(p(1.32,.33,.25, -27,-11,-12,-8), p(-5.26,1.35,-4.97, -47,11,6,-23), p(-6.35,.2,-7.38, -59,6,6,-39), p(-3.22,-1.6,-4.38, -47,13,16,-26)),
            MeleeCombo.paracesis()),
    PENNANT(MeleeStyle.GREATSWORD, .85F, 1.65F, -5.69F, 7.5F, p(1.66, 2.22, -1.88, -14, 0, 42, 8.116),
            p(1.47,0.88,-1.4, 5,-17,-11),
            rise(p(-7.85,-2.74,-4.02, -48,24,56,16), p(-6.08,-.6,-2.22, -15,26,15,37), p(1.69,1.05,-1.01, 2,-13,-34,28), p(1.44,-1.35,-1.54, -23,-26,-13,11)),
            MeleeCombo.pennant()),
    PRISMA_VERITUX(MeleeStyle.GREATSWORD, 1.25F, 2.39F, -6.22F, 8.8F, p(2.47, 1.87, -1.8, 6, -3, 24, 16.874),
            p(-0.3,0.39,-2.1, -7,-9,-11),
            crush(p(-1.71,1.64,-3.11, -8,9,-9,3), p(-7.36,.51,-5.11, -39,4,11,34), p(-9.33,-2.46,-8.15, -78,-7,17,49), p(-5.7,-3.4,-7.18, -71,-18,11,35)),
            MeleeCombo.prismaVeritux()),
    VITRICA(MeleeStyle.GREATSWORD, 1.1F, 2.17F, -5.54F, 8, p(1.66, 2.31, -1.56, 10, -3, 36, 11.79),
            p(0.94,0.75,-1.27, 3,17,8),
            drop(p(-8.6,1.04,-2.73, -5,23,43,14), p(-6.83,0,-3, -18,7,7,23), p(-2.33,-2.3,-5.47, -59,-15,-29,43), p(-1.31,-2.8,-3.76, -41,6,-17,16)),
            MeleeCombo.vitrica()),
    MACHETE(MeleeStyle.SWORD, 1, 2.52F, 0, 5.9F, p(-2.39, 3.02, -.83, -32, 0, 16, 18),
            p(1.18,0.45,-0.65, 2,-13,-21),
            drop(p(-.5,1.73,-.61, 4,-16,-9,9), p(-6.25,.7,-1.76, -24,-4,14,-24), p(-8.92,-2.3,-2.71, -58,13,23,-41), p(-5.92,-2.49,-3.14, -47,11,20,-32)),
            MeleeCombo.machete()),
    DESTREZA_PRIME(MeleeStyle.RAPIER, 1, 1.48F, 0, 5.9F, p(.77, 2.45, -1.33, -19, 5, 33, 4.881),
            p(1.03,0.33,-0.41, -4,5,4),
            thrust(p(.81,2.64,.88, -40,5,-32,-37), p(-3.95,3.94,-5.41, -72,19,-7,-11), p(-5.06,3.11,-10.41, -69,16,-9,-12), p(-3.42,1.05,-4.6, -60,14,-14,-17)),
            MeleeCombo.destrezaPrime()),
    GUANDAO_PRIME(MeleeStyle.POLEARM, 1, 2.08F, 7.39F, 7.4F, p(1.48, .91, -4.42, -17, -4, 29, 18.09),
            k(1.33, -2.49, 3.08, 2, -8, -11, 4, -1.45),
            arc(.08F, .18F, .45F, .71F,
                    k(-2.4, -2.44, 2.92, -37, 3, 12, -14, -1.38),
                    k(-6.32, -4.14, 2.1, -63, 4, 32, -37, -1.9),
                    k(-6.88, -4.28, 2.19, -64, 6, 31, -36, -1.92),
                    k(-4.7, -3.81, 2.36, -37, -9, 21, -24, -1.48)),
            MeleeCombo.guandaoPrime()),
    REAPER_PRIME(MeleeStyle.SCYTHE, 1, -1.58F, 8.86F, 7.9F, p(1.83, 1.4, -2.69, -18, -1, 14, 20.317),
            k(1.13, -5.16, 2.68, 4, -8, -3, 14, -.29),
            arc(.08F, .18F, .45F, .71F,
                    k(-1.34, -4.24, 2.42, -35, -2, 30, 31, -.25),
                    k(-6.17, -4.46, 2.24, -55, 1, 43, 52, -.29),
                    k(-6.38, -4.73, 2.37, -56, 2, 44, 51, -.27),
                    k(-3.57, -4.33, 2.56, -31, 0, 35, 28, -.25)),
            MeleeCombo.reaperPrime()),
    CAUSTACYST(MeleeStyle.LOW_SCYTHE, 1.05F, -.47F, 10.4F, 7.7F, p(-2.46, 1.42, -1.28, -10, 0, 77, -23.214),
            k(6.26, -2.08, .82, -23, -14, -75, 43.707, -3.24),
            arc(.08F, .18F, .45F, .71F,
                    k(-.053, -2.16, -2.52, -53.04, .36, -48.32, 19.947, -3.24),
                    k(-1.461, -3.072, -4.39, -73.92, 7.56, -37.44, -2.373, -3.24),
                    k(-1.094, -2.963, -4.08, -69.272, 6.576, -37.727, .429, -3.24),
                    k(.698, -2.76, -2.73, -46.58, 1.77, -39.13, 14.107, -3.24)),
            MeleeCombo.caustacyst()),
    KUVA_GHOULSAW(MeleeStyle.SAW, 1, 4.3F, 2.6F, 5.9F, p(-.35, .34, -1.06, -17, 2, 6, -5),
            p(1.18,0.45,-0.65, 2,-13,-21),
            drop(p(-.5,1.73,-.61, 4,-16,-9,9), p(-6.25,.7,-1.76, -24,-4,14,-24), p(-8.92,-2.3,-2.71, -58,13,23,-41), p(-5.92,-2.49,-3.14, -47,11,20,-32)),
            MeleeCombo.kuvaGhoulsaw());

    static final Pose REST = Pose.NEUTRAL;
    private static final Path LUNGE = arc(.074F,.235F,.5F,.76F,
            p(-4.3,-4.85,1.2, -44.5,-14,-23,-1), p(-6.3,-1.1,-10.6, -52.5,2.5,-28,10.5),
            p(-6.5,-.75,-11.8, -53,3.5,-31,13.5), p(-3.6,-.6,-4, -42,0,-16,3));
    private static final Path REAP = arc(.16F,.37F,.52F,.74F,
            k(5.58, -.94, .48, -8, -13, -107, 105.707, -3.24), k(-.02, -2.26, -2.66, -40, 9, -25, 138.707, -3.24),
            k(-6.52, -2.44, -2.48, -44, 19, 13, 138.707, -3.24), k(-3.52, -1.26, -1.45, -34, 9, -11, 83.707, -3.24));
    private static final Path HORN_DROP = new Path(new float[]{.078F, .17F, .28F, .445F, .64F, .81F, 1}, new Pose[]{
            k(-.254, -1.11, 5.321, -30, 58.225, -37.121, -29.814, .097),
            k(-2.042, -.102, 4.47, -46.8, 46.672, -32.44, -38.729, -.167),
            k(-2.52, -.515, 4.56, -47.372, 44.69, -29.093, -37.451, -.175),
            k(-6.385, -3.856, 5.286, -52, 28.65, -2.016, -27.109, -.243),
            k(-4.63, -3.06, 4.17, -18, 2, 31, 3.836, -.29),
            k(-1.48, -2.85, 3.21, -12, 2, 8, -5.164, -.25), REST});
    private static final Path ARC_DROP = new Path(new float[]{.078F, .17F, .28F, .445F, .64F, .81F, 1}, new Pose[]{
            k(-1.399, .121, 5.632, -35, 47.76, -35.325, -27.073, .048),
            k(-2.569, 1.988, 6.209, -49, 44.29, -38.321, -44.774, -.141),
            k(-2.788, 1.374, 6.01, -49.77, 41.26, -35.417, -42.023, -.159),
            k(-4.56, -3.593, 4.397, -56, 16.739, -11.925, -19.768, -.304),
            k(-6.13, -2.94, 3.53, -15, 1, 35, 15.4, -.23),
            k(-1.49, -2.87, 3.2, -15, 1, 5, .4, -.16), REST});

    private static final Pose HORN_GATHER = k(.91, -3.22, 4.34, -12, 2, -2, 14.836, -.28);
    private static final Pose ARC_GATHER = k(.39, -2.57, 3.23, -15, 1, 3, 13.4, -.15);
    private static final Pose GATHER = k(.37, -3.77, 1.92, -9, -1, 0, 11, -.28);
    private static final Path RAISED_DROP = new Path(new float[]{.078F, .17F, .28F, .445F, .64F, .81F, 1}, new Pose[]{
            k(-.707, -2.655, 2.868, -29, 51.659, -46.974, -14.6, -.015),
            k(-2.106, -.946, 2.472, -43.2, 39.24, -41.062, -27.017, -.233),
            k(-2.338, -1.287, 2.515, -43.563, 38.688, -37.76, -24.506, -.235),
            k(-4.216, -4.05, 2.865, -46.5, 34.227, -11.047, -4.186, -.251),
            k(-6.75, -4.08, 2.12, -13, -2, 39, 31.609, -.21),
            k(-1.2, -3.8, 1.75, -9, -2, 7, 7.609, -.25), REST});

    final MeleeStyle style;
    final float tempo, hold, span, impact;
    private final Pose ready, airborne;
    private final MeleeCombo combo;
    private final Path landing;

    MeleeMove(MeleeStyle style, float tempo, float hold, float span, float impact,
              Pose ready, Pose airborne, Path heavy, MeleeCombo combo) {
        this.style = style;
        this.tempo = tempo;
        this.hold = hold;
        this.span = span;
        this.impact = impact;
        this.ready = ready;
        this.airborne = airborne;
        this.combo = combo;
        if (span > 0 && style != MeleeStyle.SAW) {
            this.landing = heavy;
            return;
        }
        Pose fall = heavy.key(1).mix(p(-4.8, -.4, -3.1, -36, -6, 11, -24), .76F);
        Pose floor = heavy.key(2).mix(p(-4.7, -7.4, -2.9, -68, -7, 12, -42), .66F);
        Pose lift = heavy.key(3).mix(p(-2.7, -1.8, -2.9, -26, -18, 18, -21), .57F);
        this.landing = arc(.08F, .18F, .45F, .71F, fall, floor, floor.mix(lift, .17F), lift);
    }

    private static Pose p(double x, double y, double z, double pitch, double yaw, double roll) {
        return p(x, y, z, pitch, yaw, roll, 0);
    }

    private static Pose p(double x, double y, double z, double pitch, double yaw, double roll, double twist) {
        return new Pose((float)x, (float)y, (float)z, (float)pitch, (float)yaw, (float)roll, (float)twist, 0);
    }

    private static Path arc(float wind, float meet, float pass, float gather, Pose a, Pose b, Pose c, Pose d) {
        return new Path(new float[]{wind, meet, pass, gather, 1}, new Pose[]{a, b, c, d, Pose.NEUTRAL});
    }

    private static Path thrust(Pose a, Pose b, Pose c, Pose d) {
        return arc(.10F, .24F, .392F, .67F, a, b, c, d);
    }

    private static Path rise(Pose a, Pose b, Pose c, Pose d) {
        return arc(.18F, .322F, .507F, .735F, a, b, c, d);
    }

    private static Path drop(Pose a, Pose b, Pose c, Pose d) {
        return arc(.137F, .292F, .477F, .701F, a, b, c, d);
    }

    private static Path crush(Pose a, Pose b, Pose c, Pose d) {
        return arc(.166F, .298F, .468F, .655F, a, b, c, d);
    }

    // twist 只绕局部柄轴转腕，刃面能转向视野，挥动轴线不随之偏转。slide 是副手沿柄的滑动量。
    @Desugar record Pose(float x, float y, float z, float pitch, float yaw, float roll, float twist, float slide) {
        static final Pose NEUTRAL = new Pose(0, 0, 0, 0, 0, 0, 0, 0);

        static Pose of(float[] v) {
            return new Pose(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]);
        }

        float[] values() {
            return new float[]{x, y, z, pitch, yaw, roll, twist, slide};
        }

        Pose mix(Pose to, float weight) {
            return new Pose(x+(to.x-x)*weight, y+(to.y-y)*weight, z+(to.z-z)*weight,
                    pitch+(to.pitch-pitch)*weight, yaw+(to.yaw-yaw)*weight, roll+(to.roll-roll)*weight,
                    twist+(to.twist-twist)*weight, slide+(to.slide-slide)*weight);
        }

        Pose mirror() {
            return new Pose(-x, y, z, pitch, -yaw, -roll, -twist, slide);
        }

        Pose shaken(float dx, float dy, float turn) {
            return new Pose(x + dx, y + dy, z, pitch, yaw, roll + turn, twist, slide);
        }
    }

    boolean charges() {
        return this == PENNANT || this == DESTREZA_PRIME || this == CAUSTACYST || hammer();
    }

    float releaseDuration() {
        return this == PENNANT ? 13 : this == CAUSTACYST ? 12 : hammer() ? 11 : 7;
    }

    boolean hammer() {
        return style == MeleeStyle.HAMMER;
    }

    // 电锯的副手不在柄轴上，握在机身下方横把的圆柄上（模型像素）。
    float lateral() {
        return this == KUVA_GHOULSAW ? -3.3F : 0;
    }

    boolean twoHanded() {
        return span != 0;
    }

    // 握点落在拳头内侧。副手接上时两只手分别靠向柄的两边，换主手时一同镜像。
    float palmOffset(int sign, @Nullable Vector3f shaft, float x, float z) {
        // 重剑换侧后主手可能在画面左边，沿柄在画面里的方向分开双手。
        float side = sign;
        if (span < 0 && shaft != null) {
            float across = shaft.x - shaft.z * x / Math.min(-.25F, z);
            side = Math.max(-1, Math.min(1, 2 * across));
        }
        return side * palmInset() / 16;
    }

    private float palmInset() {
        return switch (this) {
            case GRAM_PRIME -> .84F;
            case PARACESIS -> .92F;
            case PRISMA_VERITUX -> 1;
            case VITRICA -> .64F;
            case PENNANT -> .47F;
            case GUANDAO_PRIME -> .23F;
            case CAUSTACYST -> .61F;
            case KUVA_GHOULSAW -> .83F;
            default -> 0;
        };
    }

    Vector3f forearm(boolean main, int sign, @Nullable Vector3f shaft, Vector3f fist) {
        float hand = fist.x * sign;
        float x = shaft == null ? 0 : shaft.x * sign;
        float z = shaft == null ? 0 : shaft.z;
        if (this == SANCTI_MAGISTAR) {
            return main ? new Vector3f(sign * (-1.22F - .47F * x), 1, -.26F - .47F * x).normalize()
                    : new Vector3f(sign * (.6F + .7F * x), 1, -.5F + .62F * x).normalize();
        }
        if (this == REAPER_PRIME) {
            if (main) return new Vector3f(sign * (-.37F - .23F * x), 1, -.15F - .63F * x).normalize();
            return new Vector3f(sign * Math.max(.125F, .18F - .14F * hand - .63F * x), 1,
                    .24F - .01F * x + .05F * hand + .52F * z).normalize();
        }
        if (this == KUVA_SHILDEG) {
            return main ? new Vector3f(sign * (-1.07F - .35F * x), 1, -.34F - .42F * x).normalize()
                    : new Vector3f(sign * (.58F + .4F * hand + .48F * x), 1, -.62F + .3F * x).normalize();
        }
        if (this == ARCA_TITRON) {
            return main ? new Vector3f(sign * (-1.15F - .4F * x), 1, -.34F - .5F * x).normalize()
                    : new Vector3f(sign * (.64F + .28F * hand + .55F * x), 1, -.55F + .42F * x).normalize();
        }

        float side, depth;
        switch (this) {
            case GUANDAO_PRIME -> {
                side = main ? -.38F + .18F * hand + .16F * z : .61F + .19F * hand - .1F * x + .28F * z;
                depth = main ? -.42F + .17F * hand + .22F * x : -.65F + .44F * x - .35F * z;
            }
            case CAUSTACYST -> {
                side = main ? -.85F + hand + 1.18F * z : .68F + .54F * x - .12F * z;
                depth = main ? -.27F + 1.02F * hand + .57F * z : -.68F - .32F * hand + .3F * z;
            }
            case KUVA_GHOULSAW -> {
                side = main ? -.57F - .05F * hand : .71F - .23F * hand;
                depth = main ? -.9F - .28F * hand : -.5F - .14F * hand;
            }
            case DESTREZA_PRIME -> {
                float down = Math.max(.44F, fist.y + .71F);
                side = Math.max(-.92F, (hand - .6F) / down);
                depth = Math.max(-1.52F, (fist.z - .09F) / down);
            }
            case MACHETE -> {
                side = Math.min(-.14F, -.82F + .81F * hand);
                depth = -.71F + .12F * hand;
            }
            default -> {
                // 双手剑的主手在护手下方，柄尾转到另一侧时让副肘跟过去。
                float sweep = switch (this) {
                    case PRISMA_VERITUX -> .39F;
                    case GRAM_PRIME -> .46F;
                    case VITRICA -> .61F;
                    default -> .57F;
                };
                side = main ? -.64F + .1F * hand - sweep * x - .1F * z
                        : .84F + .47F * hand + .27F * x - .26F * z;
                depth = main ? -.43F - sweep * x + .13F * z : -.61F + .24F * hand + .48F * x + .72F * z;
            }
        }
        // 70° 手部投影视野。高举和前送时让肘部靠近下沿，手臂本身不伸缩。
        float tuck = ease(((fist.y - .70F * fist.z) * 16 - 5.5F) / 4.5F);
        side += ((main ? -.32F : .32F) - side) * tuck;
        depth += (-.70F - depth) * tuck;
        return new Vector3f(sign * side, 1, depth).normalize();
    }

    float rearGrip(float support, float scale) {
        float slide = switch (this) {
            case SANCTI_MAGISTAR -> 2;
            case REAPER_PRIME -> 1;
            case KUVA_SHILDEG -> .86F;
            case ARCA_TITRON -> .96F;
            case CAUSTACYST -> 1.18F;
            default -> 0;
        };
        if (slide == 0) return hold;
        return hold - slide * support / Math.max(.1F, scale);
    }

    // 原速实录用的满级无加成攻速。只作动画基准，配置、等级和临时加成均由玩家实际冷却体现。
    float referenceSpeed() {
        return switch (this) {
            case KUVA_SHILDEG, GRAM_PRIME -> .7F;
            case ARCA_TITRON -> .75F;
            case SANCTI_MAGISTAR -> .85F;
            case PARACESIS -> .9F;
            case PENNANT -> 1.1F;
            case PRISMA_VERITUX -> .45F;
            case VITRICA -> .65F;
            case MACHETE -> 1.55F;
            case DESTREZA_PRIME -> 1.4F;
            case GUANDAO_PRIME -> 2;
            case REAPER_PRIME -> 1.75F;
            case CAUSTACYST -> 1.3F;
            case KUVA_GHOULSAW -> 1.2F;
        };
    }

    static float ease(float t) {
        t = Math.min(1, Math.max(0, t));
        return t*t*(3-2*t);
    }

    int windup() {
        return switch (this) {
            case DESTREZA_PRIME -> DestrezaPrime.WINDUP;
            case CAUSTACYST -> Caustacyst.WINDUP;
            case ARCA_TITRON -> 16;
            case KUVA_SHILDEG -> 18;
            default -> 20;
        };
    }

    Pose charge(float ticks) {
        if (!charges() || ticks <= 0) return REST;
        int windup = windup();
        Pose ready = switch (this) {
            case KUVA_SHILDEG, ARCA_TITRON, SANCTI_MAGISTAR -> airborne;
            case DESTREZA_PRIME -> p(-3.7,-5.76,4.2, -41,-23,-22,-5);
            case PENNANT -> p(1.72,.63,-.31, -21,-39,-37,-26);
            case CAUSTACYST -> k(4.48, -1.64, .55, -12, -9, -97, 103.707, -3.24);
            default -> REST;
        };
        float tense = ease(ticks / windup);
        Pose pose;
        if (hammer()) {
            Pose gather = this == KUVA_SHILDEG ? HORN_GATHER : this == ARCA_TITRON ? ARC_GATHER : GATHER;
            pose = ticks < 3 ? REST.mix(gather, ease(ticks / 3)) : gather.mix(ready, ease((ticks - 3) / (windup - 3)));
        } else {
            pose = REST.mix(ready, .69F * ease(2*ticks/windup) + .31F * tense);
        }
        float tremor = .085F * (float)Math.sin(ticks*.72F) * tense;
        float lock = lock(ticks);
        return new Pose(pose.x, pose.y + tremor + lock*.22F, pose.z + lock*.38F,
                pose.pitch + lock, pose.yaw, pose.roll + 3*tremor, pose.twist, pose.slide);
    }

    // 蓄满那一刻的一下顿挫，前后各约一个半 tick。
    float lock(float ticks) {
        return charges() ? 1 - ease(Math.abs(ticks - windup()) / 1.65F) : 0;
    }

    // 转的是握点和刀，视角始终朝前。后半圈从镜头后方绕回右手。
    private static Pose spin(Pose from, float t) {
        float u = ease((t-.045F)/.84F);
        float sweep = u - .47F*u*(1-u);
        float angle = -69 + 360*sweep;
        double a = Math.toRadians(angle);
        Pose edge = p(-8.96-10.2*Math.sin(a), 5.07-2.65*sweep, 9.35-11.1*Math.cos(a),
                -68-24*sweep, angle+20, 5, 96-14*sweep);
        if (t < .20F) return from.mix(edge, ease(t/.20F));
        if (t > .6F) return new Pose(edge.x,edge.y,edge.z,edge.pitch,edge.yaw-360,edge.roll,edge.twist,0)
                .mix(REST, ease((t-.6F)/.32F));
        return edge;
    }

    Stroke stroke(int index) {
        return combo.stroke(index);
    }

    // 收势到位后撑住架势的刻数。抡出去的那些不撑，一撑就像愣住；连击段数另有窗口，不受它影响。
    float poise(int index) {
        if (this == PARACESIS) return 3;
        if (this == MACHETE || this == KUVA_GHOULSAW) return 7;
        return stroke(index).sweep ? 0 : 4;
    }

    Pose held(Pose pose) {
        return held(pose, 1);
    }

    Pose held(Pose pose, float support) {
        // 副手持物时给左下角让位，接握后沿用同一条挥动轨迹。
        float lift = this == CAUSTACYST ? 19 * (1 - support) : 0;
        return new Pose(pose.x + ready.x, pose.y + ready.y, pose.z + ready.z,
                pose.pitch + ready.pitch, pose.yaw + ready.yaw, pose.roll + ready.roll - lift,
                pose.twist + ready.twist, pose.slide);
    }

    Pose plunge(Pose from, float t, boolean landed) {
        if (landed) return landing.sample(from, t);
        return t <= 0 ? from : t >= 1 ? airborne : from.mix(airborne, ease(t));
    }

    /** 蓄满放手的那一下，t 是 0 到 1 的进度。 */
    Pose release(Pose from, float t) {
        if (t <= 0) return from;
        if (t >= 1) return REST;
        if (this == PENNANT) return spin(from, t);
        if (this == DESTREZA_PRIME) return LUNGE.sample(from, t);
        if (this == CAUSTACYST) return REAP.sample(from, t);
        return dropPath().sample(from, t);
    }

    private Path dropPath() {
        return this == KUVA_SHILDEG ? HORN_DROP : this == ARCA_TITRON ? ARC_DROP : RAISED_DROP;
    }

    Pose startDrop(Pose from, float age) {
        Path drop = dropPath();
        return drop.sample(from, Math.min(drop.at[0], age / releaseDuration()));
    }

    Kick releaseKick() {
        if (this == CAUSTACYST) return new Kick(.8F, -1.6F, -1, 2);
        return hammer() ? new Kick(2.4F, 0, 0, 2) : this == DESTREZA_PRIME ? new Kick(-1, 0, 0, 0) : Kick.NONE;
    }

    float releaseHit() {
        if (hammer()) return dropPath().at[2];
        return this == DESTREZA_PRIME ? .33F : .37F;
    }
}
