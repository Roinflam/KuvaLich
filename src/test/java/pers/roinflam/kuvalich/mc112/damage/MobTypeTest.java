package pers.roinflam.kuvalich.mc112.damage;

import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.monster.EntityElderGuardian;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntitySquid;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class MobTypeTest {

    @Test
    void waterMobs() {
        assertSame(MobType.WATER, MobType.classify(EntitySquid.class, EnumCreatureAttribute.UNDEFINED));
        assertSame(MobType.WATER, MobType.classify(EntityGuardian.class, EnumCreatureAttribute.UNDEFINED));
        assertSame(MobType.WATER, MobType.classify(EntityElderGuardian.class, EnumCreatureAttribute.UNDEFINED));
    }

    @Test
    void othersFollowVanilla() {
        assertSame(MobType.UNDEAD, MobType.classify(EntityZombie.class, EnumCreatureAttribute.UNDEAD));
        assertSame(MobType.ARTHROPOD, MobType.classify(EntitySpider.class, EnumCreatureAttribute.ARTHROPOD));
        assertSame(MobType.UNDEFINED, MobType.classify(EntityCow.class, EnumCreatureAttribute.UNDEFINED));
        for (EnumCreatureAttribute a : EnumCreatureAttribute.values()) {
            assertSame(MobType.fromVanilla(a), MobType.classify(EntityCow.class, a), a.name());
            assertEquals(a, MobType.fromVanilla(a).toVanilla());
        }
    }

    @Test
    void ownAttributeWinsOverWater() {
        // 水生生物自己报了类型（比如别的模组的亡灵鱼）就照它报的
        assertSame(MobType.UNDEAD, MobType.classify(EntitySquid.class, EnumCreatureAttribute.UNDEAD));
    }

    @Test
    void waterRoundTripsAsUndefined() {
        assertEquals(EnumCreatureAttribute.UNDEFINED, MobType.WATER.toVanilla());
    }
}
