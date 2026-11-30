package pers.roinflam.kuvalich.nemesis;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LichTraitsTest {

    static final long[] SEEDS = {
            0L, 1L, -1L, 42L, 7L, Long.MIN_VALUE, Long.MAX_VALUE, 0x9E3779B97F4A7C15L, 123456789L, -987654321L,
            0x0123456789ABCDEFL, 0xCAFEBABEL, 0xDEADBEEFDEADBEEFL, 31337L, 2147483647L, -2147483648L,
            0x5DEECE66DL, 1700000000000L, -42L, 0x7FFF0000FFFF0000L};

    private static String panel(long seed, int rank, double step) {
        LichTraits t = LichTraits.seeded(seed, rank, step);
        LichTraits u = LichTraits.uniform(seed, rank, step);
        StringBuilder sb = new StringBuilder();
        sb.append(seed).append(' ').append(rank).append(' ').append(step).append(' ').append(t.persona)
                .append(" | ").append(t.describe())
                .append(" | hp=").append(t.maxHealth).append(" atk=").append(t.attack).append(" armor=").append(t.armor)
                .append(" kb=").append(t.knockbackResist).append(" spd=").append(t.speedScale)
                .append(" scale=").append(t.rankScale).append(" aff=");
        for (int i = 0; i < LichTraits.CATEGORIES; i++) {
            sb.append(i == 0 ? "" : "/").append(t.affinity(i));
        }
        sb.append(" mask=").append(t.affinityMask()).append(" packed=").append(t.packedTiers())
                .append(" sig=").append(t.signature())
                .append(" adapt=").append(t.adaptPercent()).append('/').append(t.adaptStacks()).append('/').append(t.adaptDecayTicks())
                .append(" fury=").append(t.furyScale()).append(" regen=").append(t.regenScale())
                .append(" quake=").append(t.quakeRadius()).append('/').append(t.quakeKnock())
                .append(" steal=").append(t.lifesteal())
                .append(" | ").append(u.describe()).append(" packed=").append(u.packedTiers());
        return sb.toString();
    }

    private static String name(long seed) {
        String n = LichNames.generate(seed);
        return seed + " " + n + " " + LichNames.upper(n) + " " + LichNames.isAllowed(n);
    }

    // 1.20.1 版在 Java 17 上用同样的种子算出来的面板和名字；两边必须逐字相同，老玄骸换版本后不能变样
    private static final String[] GOLDEN = {
            "0 1 0.15 JOVIAL | varied hp=146 atk=15.6 armor=5.1 aff=140/85/100/135 adapt:W fury:S regen:M quake:W lifesteal:X | hp=145.945 atk=15.6 armor=5.1 kb=0.5 spd=1.08 scale=0.85 aff=1.4/0.85/1.0/1.35 mask=41 packed=1816 sig=4 adapt=3/4/60 fury=1.35 regen=1.0 quake=2.5/0.8 steal=0.45 | uniform hp=170 atk=13.0 armor=6.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "1 2 0.15 LOGICAL | varied hp=257 atk=10.8 armor=11.0 aff=85/135/100/70 adapt:M fury:W regen:M quake:X lifesteal:M | hp=256.8 atk=10.828999999999999 armor=11.0 kb=0.8 spd=0.95 scale=1.0 aff=0.85/1.35/1.0/0.7 mask=146 packed=1489 sig=3 adapt=5/6/80 fury=0.6 regen=1.0 quake=4.5/1.5 steal=0.2 | uniform hp=200 atk=13.0 armor=8.0 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-1 3 0.15 JOVIAL | varied hp=205 atk=14.5 armor=6.9 aff=100/130/80/125 adapt:W fury:S regen:W quake:X lifesteal:M | hp=205.27499999999998 atk=14.508 armor=6.8999999999999995 kb=0.5 spd=1.08 scale=1.15 aff=1.0/1.3/0.8/1.25 mask=74 packed=1480 sig=3 adapt=3/4/60 fury=1.35 regen=0.5 quake=4.5/1.5 steal=0.2 | uniform hp=230 atk=13.0 armor=9.2 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "42 4 0.15 LOGICAL | varied hp=303 atk=11.8 armor=14.3 aff=125/70/65/100 adapt:X fury:M regen:S quake:S lifesteal:M | hp=302.64 atk=11.8235 armor=14.3 kb=0.8 spd=0.95 scale=1.3 aff=1.25/0.7/0.65/1.0 mask=97 packed=1447 sig=0 adapt=7/6/120 fury=1.0 regen=1.5 quake=3.5/1.2 steal=0.2 | uniform hp=260 atk=13.0 armor=10.4 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "7 5 0.2 JOVIAL | varied hp=277 atk=15.1 armor=9.6 aff=135/130/100/80 adapt:W fury:M regen:M quake:S lifesteal:X | hp=277.44 atk=15.132 armor=9.600000000000001 kb=0.5 spd=1.08 scale=1.6 aff=1.35/1.3/1.0/0.8 mask=131 packed=1940 sig=4 adapt=3/4/60 fury=1.0 regen=1.0 quake=3.5/1.2 steal=0.45 | uniform hp=320 atk=13.0 armor=12.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-9223372036854775808 6 0.15 JOVIAL | varied hp=277 atk=15.0 armor=9.6 aff=85/130/100/130 adapt:S fury:S regen:M quake:S lifesteal:X | hp=277.44 atk=14.975999999999999 armor=9.600000000000001 kb=0.5 spd=1.08 scale=1.6 aff=0.85/1.3/1.0/1.3 mask=26 packed=1946 sig=4 adapt=6/6/100 fury=1.35 regen=1.0 quake=3.5/1.2 steal=0.45 | uniform hp=320 atk=13.0 armor=12.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "9223372036854775807 7 0.15 JOVIAL | varied hp=256 atk=15.9 armor=9.6 aff=140/140/85/100 adapt:S fury:S regen:W quake:X lifesteal:S | hp=255.67999999999998 atk=15.911999999999999 armor=9.600000000000001 kb=0.5 spd=1.08 scale=1.6 aff=1.4/1.4/0.85/1.0 mask=67 packed=1738 sig=3 adapt=6/6/100 fury=1.35 regen=0.5 quake=4.5/1.5 steal=0.3 | uniform hp=320 atk=13.0 armor=12.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-7046029254386353131 1 0.15 LOGICAL | varied hp=190 atk=11.2 armor=9.4 aff=85/125/100/70 adapt:X fury:W regen:M quake:S lifesteal:M | hp=189.72 atk=11.160499999999999 armor=9.35 kb=0.8 spd=0.95 scale=0.85 aff=0.85/1.25/1.0/0.7 mask=146 packed=1427 sig=0 adapt=7/6/120 fury=0.6 regen=1.0 quake=3.5/1.2 steal=0.2 | uniform hp=170 atk=13.0 armor=6.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "123456789 2 0.15 LOGICAL | varied hp=238 atk=11.3 armor=11.0 aff=130/70/70/100 adapt:X fury:W regen:S quake:W lifesteal:W | hp=237.6 atk=11.270999999999999 armor=11.0 kb=0.8 spd=0.95 scale=1.0 aff=1.3/0.7/0.7/1.0 mask=97 packed=1059 sig=0 adapt=7/6/120 fury=0.6 regen=1.5 quake=2.5/0.8 steal=0.1 | uniform hp=200 atk=13.0 armor=8.0 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-987654321 3 0.2 LOGICAL | varied hp=288 atk=11.6 armor=13.2 aff=85/140/75/100 adapt:X fury:M regen:M quake:M lifesteal:W | hp=288.0 atk=11.6025 armor=13.2 kb=0.8 spd=0.95 scale=1.2 aff=0.85/1.4/0.75/1.0 mask=82 packed=1111 sig=0 adapt=7/6/120 fury=1.0 regen=1.0 quake=3.0/1.0 steal=0.1 | uniform hp=240 atk=13.0 armor=9.6 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "81985529216486895 4 0.15 JOVIAL | varied hp=221 atk=16.1 armor=7.8 aff=100/85/135/135 adapt:M fury:S regen:W quake:X lifesteal:M | hp=221.0 atk=16.068 armor=7.800000000000001 kb=0.5 spd=1.08 scale=1.3 aff=1.0/0.85/1.35/1.35 mask=44 packed=1481 sig=3 adapt=5/6/80 fury=1.35 regen=0.5 quake=4.5/1.5 steal=0.2 | uniform hp=260 atk=13.0 armor=10.4 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "3405691582 5 0.15 JOVIAL | varied hp=249 atk=14.8 armor=8.7 aff=135/75/100/135 adapt:W fury:S regen:M quake:M lifesteal:X | hp=248.96499999999997 atk=14.819999999999999 armor=8.7 kb=0.5 spd=1.08 scale=1.45 aff=1.35/0.75/1.0/1.35 mask=41 packed=1880 sig=4 adapt=3/4/60 fury=1.35 regen=1.0 quake=3.0/1.0 steal=0.45 | uniform hp=290 atk=13.0 armor=11.6 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-2401053088876216593 6 0.15 LOGICAL | varied hp=361 atk=11.4 armor=17.6 aff=85/140/75/100 adapt:X fury:M regen:M quake:M lifesteal:M | hp=360.96000000000004 atk=11.381499999999999 armor=17.6 kb=0.8 spd=0.95 scale=1.6 aff=0.85/1.4/0.75/1.0 mask=82 packed=1367 sig=0 adapt=7/6/120 fury=1.0 regen=1.0 quake=3.0/1.0 steal=0.2 | uniform hp=320 atk=13.0 armor=12.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "31337 7 0.15 JOVIAL | varied hp=269 atk=15.0 armor=9.6 aff=100/75/125/140 adapt:W fury:M regen:W quake:X lifesteal:M | hp=269.28000000000003 atk=14.975999999999999 armor=9.600000000000001 kb=0.5 spd=1.08 scale=1.6 aff=1.0/0.75/1.25/1.4 mask=44 packed=1476 sig=3 adapt=3/4/60 fury=1.0 regen=0.5 quake=4.5/1.5 steal=0.2 | uniform hp=320 atk=13.0 armor=12.8 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "2147483647 1 0.2 LOGICAL | varied hp=188 atk=10.7 armor=8.8 aff=130/100/60/60 adapt:S fury:S regen:X quake:S lifesteal:M | hp=188.16 atk=10.718499999999999 armor=8.8 kb=0.8 spd=0.95 scale=0.8 aff=1.3/1.0/0.6/0.6 mask=193 packed=1466 sig=2 adapt=6/6/100 fury=1.35 regen=2.2 quake=3.5/1.2 steal=0.2 | uniform hp=160 atk=13.0 armor=6.4 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-2147483648 2 0.15 LOGICAL | varied hp=238 atk=10.9 armor=11.0 aff=100/130/60/65 adapt:W fury:W regen:X quake:M lifesteal:W | hp=237.6 atk=10.939499999999999 armor=11.0 kb=0.8 spd=0.95 scale=1.0 aff=1.0/1.3/0.6/0.65 mask=194 packed=1136 sig=2 adapt=3/4/60 fury=0.6 regen=2.2 quake=3.0/1.0 steal=0.1 | uniform hp=200 atk=13.0 armor=8.0 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "25214903917 3 0.15 LOGICAL | varied hp=293 atk=11.0 armor=12.6 aff=85/140/100/60 adapt:M fury:W regen:X quake:S lifesteal:M | hp=292.56 atk=11.049999999999999 armor=12.649999999999999 kb=0.8 spd=0.95 scale=1.15 aff=0.85/1.4/1.0/0.6 mask=146 packed=1457 sig=2 adapt=5/6/80 fury=0.6 regen=2.2 quake=3.5/1.2 steal=0.2 | uniform hp=230 atk=13.0 armor=9.2 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "1700000000000 4 0.15 JOVIAL | varied hp=239 atk=14.5 armor=7.8 aff=135/80/135/100 adapt:S fury:S regen:W quake:M lifesteal:X | hp=238.68000000000004 atk=14.508 armor=7.800000000000001 kb=0.5 spd=1.08 scale=1.3 aff=1.35/0.8/1.35/1.0 mask=37 packed=1866 sig=4 adapt=6/6/100 fury=1.35 regen=0.5 quake=3.0/1.0 steal=0.45 | uniform hp=260 atk=13.0 armor=10.4 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "-42 5 0.15 JOVIAL | varied hp=254 atk=14.5 armor=8.7 aff=100/125/140/80 adapt:S fury:X regen:W quake:M lifesteal:W | hp=253.89499999999998 atk=14.508 armor=8.7 kb=0.5 spd=1.08 scale=1.45 aff=1.0/1.25/1.4/0.8 mask=134 packed=1102 sig=1 adapt=6/6/100 fury=1.6 regen=0.5 quake=3.0/1.0 steal=0.1 | uniform hp=290 atk=13.0 armor=11.6 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341",
            "9223090566172966912 6 0.2 LOGICAL | varied hp=406 atk=11.5 armor=19.8 aff=85/75/100/125 adapt:X fury:W regen:S quake:W lifesteal:W | hp=406.08 atk=11.491999999999999 armor=19.8 kb=0.8 spd=0.95 scale=1.8 aff=0.85/0.75/1.0/1.25 mask=56 packed=1059 sig=0 adapt=7/6/120 fury=0.6 regen=1.5 quake=2.5/0.8 steal=0.1 | uniform hp=360 atk=13.0 armor=14.4 aff=100/125/75/75 adapt:M fury:M regen:M quake:M lifesteal:M packed=341"
    };

    private static final String[] GOLDEN_NAMES = {
            "0 Koon Tell KOON TELL true",
            "1 Dokgax Togg DOKGAX TOGG true",
            "-1 Zagba Gagg ZAGBA GAGG true",
            "42 Gak Vikk GAK VIKK true",
            "7 Gargtu Guss GARGTU GUSS true",
            "-9223372036854775808 Zozo Hukk ZOZO HUKK true",
            "9223372036854775807 Zhaxdat Grugg ZHAXDAT GRUGG true",
            "-7046029254386353131 Zhargvug Krerr ZHARGVUG KRERR true",
            "123456789 Zarg Mogg ZARG MOGG true",
            "-987654321 Ta Tekk TA TEKK true",
            "81985529216486895 Tokbag Surr TOKBAG SURR true",
            "3405691582 Dak Gress DAK GRESS true",
            "-2401053088876216593 Zer Sarr ZER SARR true",
            "31337 Khag Vukk KHAG VUKK true",
            "2147483647 Gook Rutt GOOK RUTT true",
            "-2147483648 Kok Kobb KOK KOBB true",
            "25214903917 Vramter Hoss VRAMTER HOSS true",
            "1700000000000 Zaak Terr ZAAK TERR true",
            "-42 Tuk Gull TUK GULL true",
            "9223090566172966912 Draukvok Rurr DRAUKVOK RURR true"
    };

    @Test
    void panelsMatchTheOtherVersion() {
        Locale saved = Locale.getDefault();
        Locale.setDefault(Locale.ROOT);
        try {
            assertEquals(GOLDEN.length, SEEDS.length);
            for (int i = 0; i < SEEDS.length; i++) {
                assertEquals(GOLDEN[i], panel(SEEDS[i], 1 + i % 7, i % 5 == 4 ? 0.2D : 0.15D), "seed " + SEEDS[i]);
            }
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void namesMatchTheOtherVersion() {
        for (int i = 0; i < SEEDS.length; i++) {
            assertEquals(GOLDEN_NAMES[i], name(SEEDS[i]), "seed " + SEEDS[i]);
        }
    }
}
