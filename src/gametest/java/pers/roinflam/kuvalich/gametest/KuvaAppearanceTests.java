package pers.roinflam.kuvalich.gametest;

import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.nemesis.KuvaAppearance;
import pers.roinflam.kuvalich.nemesis.LichPersona;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KuvaAppearanceTests {
    @GameTest(template = "empty", batch = "kl_appearance")
    public static void larvlingPredictsLich(GameTestHelper h) {
        KuvaLarvlingEntity larvling = (KuvaLarvlingEntity) KuvaLichEntities.KUVA_LARVLING.get().newInstance(h.getLevel());
        h.assertTrue(larvling != null, "不能创建幼体");
        Set<KuvaAppearance> seen = EnumSet.noneOf(KuvaAppearance.class);
        Set<String> equipment = new HashSet<>();
        for (int i = 0; i < 256; i++) {
            long seed = 0xABCD123400000000L | i;
            larvling.setup(null, seed);
            KuvaAppearance before = KuvaAppearance.of(larvling);
            KuvaAppearance after = KuvaAppearance.lich((int) larvling.getLichSeed());
            boolean scorpion = before == KuvaAppearance.SCORPION;
            h.assertTrue(scorpion == (LichPersona.of(i) == LichPersona.LOGICAL), "幼体与性格不符");
            h.assertTrue(scorpion == (after == KuvaAppearance.MATRON || after == KuvaAppearance.HUNTRESS),
                    "幼体与玄骸形态不符");
            h.assertTrue(before.femaleVoice() == scorpion && after.femaleVoice() == scorpion, "幼体变为玄骸后声线不符");
            h.assertTrue(after == KuvaAppearance.lich(i), "档案低位种子和世界外观不符");
            seen.add(before);
            seen.add(after);
            equipment.add(after.name() + KuvaAppearance.ornaments(i));
        }
        h.assertTrue(seen.size() == 6 && equipment.size() == 16, "幼体或玄骸装束不全");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "kl_appearance")
    public static void thrallAppearanceSurvivesEntityIdChange(GameTestHelper h) {
        KuvaSlaveEntity mob = (KuvaSlaveEntity) KuvaLichEntities.KUVA_SLAVE.get().newInstance(h.getLevel());
        h.assertTrue(mob != null, "不能创建奴仆");
        Set<KuvaAppearance> seen = EnumSet.noneOf(KuvaAppearance.class);
        for (int i = 0; i < 48; i++) {
            UUID id = new UUID(41L, i);
            mob.setUniqueId(id);
            KuvaAppearance look = KuvaAppearance.of(mob);
            mob.setEntityId(40000 + i);
            h.assertTrue(look == KuvaAppearance.of(mob), "实体数字编号改变导致换装");
            seen.add(look);
        }
        h.assertTrue(seen.equals(EnumSet.of(KuvaAppearance.TROOPER, KuvaAppearance.RAIDER, KuvaAppearance.HEAVY)),
                "三种奴仆必须都可生成");
        h.succeed();
    }
}
