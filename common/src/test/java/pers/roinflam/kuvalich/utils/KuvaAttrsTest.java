package pers.roinflam.kuvalich.utils;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 旧 id 推导要和 1.20.1 一模一样，差一点旧修饰符就摘不掉、和新的叠成两份。
 * 期望值是拿 1.20.1 版 jar 里编好的 {@code DynamicAttributeManager.getModifierUUID} 反射调出来的，不是照公式重算的。
 */
class KuvaAttrsTest {

    private static final String[][] DYNAMIC = {
            {"health", "attribute.name.generic.max_health", "385aa95e-5e69-3eea-b4f7-f45b71e377f6"},
            {"negative_health", "attribute.name.generic.max_health", "c0b981fd-13e1-3936-8ac3-8c49ed246d73"},
            {"armor", "attribute.name.generic.armor", "ff444eba-aa84-3490-a075-30ab3d5b8738"},
            {"armor", "attribute.name.generic.armor_toughness", "b114c2b2-6f75-388d-a068-32c65b2abb42"},
            {"fire", "attribute.name.generic.armor", "d7a54eaa-f8c2-37eb-bb88-8de94dfc4824"},
            {"ice", "attribute.name.generic.flying_speed", "04657a47-79c9-3b21-8d90-48e2758b33ab"},
            {"virus", "attribute.name.generic.max_health", "6eb488c5-c52b-3bb4-9727-66d5dcb2a4bc"},
            {"vitrica", "attribute.name.generic.attack_damage", "907f84b1-8db1-3eb4-af74-9ed6c9355275"},
            {"knockback_resistance", "attribute.name.generic.knockback_resistance", "ea8c09e6-27ff-39a2-b78c-6840c5f7f783"},
            {"movement_speed", "attribute.name.generic.movement_speed", "3aa48f46-4932-30cd-abbf-1a7085c83972"},
    };

    @Test
    void dynamicUuidMatches1201() {
        for (String[] c : DYNAMIC) {
            assertEquals(UUID.fromString(c[2]), KuvaAttrs.legacyDynamicUuid(c[0], c[1]), c[0] + " / " + c[1]);
        }
    }

    @Test
    void legacyIdIsWhatTheFixerWrites() {
        // 修复器把认不出的 UUID 写成 minecraft:<小写 uuid>
        assertEquals("minecraft:385aa95e-5e69-3eea-b4f7-f45b71e377f6",
                KuvaAttrs.legacyId(KuvaAttrs.legacyDynamicUuid("health", "attribute.name.generic.max_health")).toString());
        assertEquals("minecraft:a1b2c3d4-1111-2222-3333-444444444444",
                KuvaAttrs.legacyId(KuvaAttrs.LEGACY_FIXED_HEALTH).toString());
        assertEquals("minecraft:a1b2c3d4-5555-6666-7777-888888888888",
                KuvaAttrs.legacyId(KuvaAttrs.LEGACY_FIXED_ARMOR).toString());
        assertEquals("minecraft:abcdef01-0000-0000-0000-00000000000a",
                KuvaAttrs.legacyId(UUID.fromString("ABCDEF01-0000-0000-0000-00000000000A")).toString());
    }
}
