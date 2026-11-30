package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.config.ModConfig;
import sun.misc.Unsafe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 1.20.1 用例里出现过的伤害类型，在默认配置下分类结果要和 1.20.1 一样：只有 indirect_magic 算魔法。
// 配置快照用反射塞进去（配置文件在单元测试里不加载），列表解析走类里自己的解析方法。
class MagicDamageClassifierTest {

    @AfterEach
    void reset() {
        MagicDamageClassifier.invalidateCache();
    }

    @Test
    void gametestDamageTypesMatch120() throws Exception {
        useDefaults();
        // 1.20.1 用例：playerAttack、mobAttack、mobProjectile、arrow、generic、genericKill、fall、
        // fellOutOfWorld、lava、cactus 不算魔法，indirectMagic 算
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causePlayerDamage(null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeMobDamage(null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeIndirectDamage(null, null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeArrowDamage(null, null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.GENERIC));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.OUT_OF_WORLD));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.FALL));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.LAVA));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.CACTUS));
        assertTrue(MagicDamageClassifier.isMagic(DamageSource.causeIndirectMagicDamage(null, null)));
    }

    @Test
    void otherVanillaTypesMatch120() throws Exception {
        useDefaults();
        // 1.20.1 的 witch_resistant_to 是 magic、indirect_magic、sonic_boom、thorns
        assertTrue(MagicDamageClassifier.isMagic(DamageSource.MAGIC));
        assertTrue(MagicDamageClassifier.isMagic(DamageSource.causeThornsDamage(null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.WITHER));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.DRAGON_BREATH));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.IN_FIRE));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.ON_FIRE));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.LIGHTNING_BOLT));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeExplosionDamage((net.minecraft.world.Explosion) null)));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.DROWN));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.ANVIL));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeFireballDamage(null, null)));
    }

    @Test
    void minionMeleeIsNotMagic() throws Exception {
        useDefaults();
        Entity minion = alloc(EntityZombie.class);
        Entity owner = alloc(EntityZombie.class);
        DamageSource src = new EntityDamageSourceIndirect("indirectMagic", minion, owner).setMagicDamage();
        assertFalse(MagicDamageClassifier.isMagic(src));
        // 施法者自己打出的：直接实体 == 归属实体
        assertTrue(MagicDamageClassifier.isMagic(new EntityDamageSource("indirectMagic", owner).setMagicDamage()));
    }

    @Test
    void configListsUseDamageTypeName() throws Exception {
        useDefaults();
        // 默认命名空间里的模组：类型名带命名空间时整组算魔法
        assertTrue(MagicDamageClassifier.isMagic(new DamageSource("irons_spellbooks:fire")));
        // 默认黑名单压过原版规则
        assertFalse(MagicDamageClassifier.isMagic(new DamageSource("goety:summon").setMagicDamage()));
        // 模组自己的伤害只打了魔法标记：第三方开关开着才算（1.20.1 的 forge:is_magic）
        assertTrue(MagicDamageClassifier.isMagic(new DamageSource("arcaneBolt").setMagicDamage()));
        assertFalse(MagicDamageClassifier.isMagic(new DamageSource("arcaneBolt")));

        install(true, Collections.<String>emptyList(), Arrays.asList("ArcaneBolt", "bad id!"),
                Collections.<String>emptyList());
        assertTrue(MagicDamageClassifier.isMagic(new DamageSource("arcaneBolt")));
        assertTrue(MagicDamageClassifier.isMagic(new DamageSource("minecraft:arcaneBolt")));
        assertFalse(MagicDamageClassifier.isMagic(new DamageSource("other")));

        install(true, Collections.<String>emptyList(), Collections.<String>emptyList(), Arrays.asList("indirectMagic"));
        assertFalse(MagicDamageClassifier.isMagic(DamageSource.causeIndirectMagicDamage(null, null)));
    }

    @Test
    void switchOffKeepsVanillaRuleOnly() throws Exception {
        install(false, ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_NAMESPACES, Arrays.asList("arcanebolt"),
                ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_TYPE_BLACKLIST);
        assertFalse(MagicDamageClassifier.isMagic(new DamageSource("irons_spellbooks:fire")));
        assertFalse(MagicDamageClassifier.isMagic(new DamageSource("arcaneBolt")));
        // 开关关着时黑名单也不读
        assertTrue(MagicDamageClassifier.isMagic(new DamageSource("goety:summon").setMagicDamage()));
        assertTrue(MagicDamageClassifier.isMagic(DamageSource.MAGIC));
        assertFalse(MagicDamageClassifier.isMagic(null));
    }

    private static void useDefaults() throws Exception {
        install(true, ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_NAMESPACES,
                ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_TYPE_WHITELIST,
                ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_TYPE_BLACKLIST);
    }

    private static void install(boolean enabled, List<String> namespaces, List<String> whitelist,
                                List<String> blacklist) throws Exception {
        Class<?> c = MagicDamageClassifier.class;
        Method ns = c.getDeclaredMethod("parseNamespaces", List.class);
        Method ids = c.getDeclaredMethod("parseIds", List.class, String.class);
        ns.setAccessible(true);
        ids.setAccessible(true);
        Class<?> snap = Class.forName(c.getName() + "$Snapshot");
        Constructor<?> ctor = snap.getDeclaredConstructor(boolean.class, Set.class, Set.class, Set.class);
        ctor.setAccessible(true);
        Object s = ctor.newInstance(enabled, ns.invoke(null, namespaces),
                ids.invoke(null, whitelist, "w"), ids.invoke(null, blacklist, "b"));
        Field f = c.getDeclaredField("cachedSnapshot");
        f.setAccessible(true);
        f.set(null, s);
        assertEquals(s, f.get(null));
    }

    private static Entity alloc(Class<? extends Entity> type) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return type.cast(((Unsafe) f.get(null)).allocateInstance(type));
    }
}
