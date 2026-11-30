package pers.roinflam.kuvalich.dynamicattribute;

import net.minecraft.entity.ai.attributes.IAttribute;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 修饰符 UUID 必须和 1.20.1 逐个相同。下面的表是照 1.20.1 的 DynamicAttributes 和各属性的 descriptionId 算出来的，
// 不经过这边的代码。
class DynamicAttributeModifierUuidTest {

    private static final Map<String, String> EXPECTED = new TreeMap<>();
    private static final Map<String, String> DESCRIPTION = new TreeMap<>();

    private static void e(String name, String descriptionId, String uuid) {
        String key = name + "|" + descriptionId;
        EXPECTED.put(key, uuid);
        DESCRIPTION.put(key, descriptionId);
    }

    static {
        e("health", "attribute.name.generic.max_health", "385aa95e-5e69-3eea-b4f7-f45b71e377f6");
        e("negative_health", "attribute.name.generic.max_health", "c0b981fd-13e1-3936-8ac3-8c49ed246d73");
        e("armor", "attribute.name.generic.armor", "ff444eba-aa84-3490-a075-30ab3d5b8738");
        e("armor", "attribute.name.generic.armor_toughness", "b114c2b2-6f75-388d-a068-32c65b2abb42");
        e("negative_armor", "attribute.name.generic.armor", "d81383c7-c33c-39d8-9a48-0e4300e66b61");
        e("negative_armor", "attribute.name.generic.armor_toughness", "5d5e094d-564c-35d3-9f30-956ca806952b");
        e("movement_speed", "attribute.name.generic.movement_speed", "3aa48f46-4932-30cd-abbf-1a7085c83972");
        e("negative_movement_speed", "attribute.name.generic.movement_speed", "e7e7d7e9-d479-3d26-aeb6-970e55380368");
        e("attack_speed", "attribute.name.generic.attack_speed", "218aeb7f-d4db-34af-9a2f-c857dbab9c6a");
        e("negative_attack_speed", "attribute.name.generic.attack_speed", "20fe5e14-0369-395a-9045-b7ff0ad01137");
        e("knockback_resistance", "attribute.name.generic.knockback_resistance", "ea8c09e6-27ff-39a2-b78c-6840c5f7f783");
        e("negative_knockback_resistance", "attribute.name.generic.knockback_resistance", "b1cb014a-a7fa-36f3-98d0-6854579433ac");
        e("reach_distance", "forge.block_reach", "7c3a5fe8-fef8-3593-b917-aef326abb7a9");
        e("negative_reach_distance", "forge.block_reach", "2e8f7ca7-81cb-3cc9-b4ca-4b92d753bec9");
        e("attack_range", "forge.entity_reach", "1b3bc4ee-c171-3a33-8842-3456017a913f");
        e("negative_attack_range", "forge.entity_reach", "406e75aa-4e09-3955-98b0-a834b50b96e5");
        e("fire", "attribute.name.generic.armor", "d7a54eaa-f8c2-37eb-bb88-8de94dfc4824");
        e("fire", "attribute.name.generic.armor_toughness", "49371a4d-fefd-361d-bf1e-8e475b90f556");
        e("ice", "attribute.name.generic.movement_speed", "3a91c3a5-aeec-3845-875a-abeab8ce8ee4");
        e("ice", "attribute.name.generic.attack_speed", "67464965-8ed9-39ab-9e0d-3a2b708c3a2e");
        e("ice", "attribute.name.generic.flying_speed", "04657a47-79c9-3b21-8d90-48e2758b33ab");
        e("electricity_paralysis", "attribute.name.generic.movement_speed", "89ba272f-bf48-3954-ad76-5c66ba5b1ec9");
        e("electricity_paralysis", "attribute.name.generic.flying_speed", "27641a58-4973-3873-bd8f-38914c3f7a13");
        e("corrosion", "attribute.name.generic.armor", "b078cd31-c840-3d45-90d2-0a32ca2a6e31");
        e("corrosion", "attribute.name.generic.armor_toughness", "f8b3dc9e-79d9-3730-9a2f-1342cd6bbdd8");
        e("vitrica", "attribute.name.generic.attack_damage", "907f84b1-8db1-3eb4-af74-9ed6c9355275");
        e("vitrica", "attribute.name.generic.attack_speed", "931a96e7-df9a-386a-a968-9ce67f06cf2f");
        e("vitrica", "attribute.name.generic.armor", "f7c818a4-c962-387f-80c4-1c4251c35b26");
        e("vitrica", "attribute.name.generic.armor_toughness", "c88dbc16-881a-388f-a76e-109e8c838d5c");
        e("vitrica", "attribute.name.generic.movement_speed", "f6f5e471-a640-3c59-8d89-f14880c97b1c");
        e("guandao_prime", "attribute.name.generic.attack_speed", "4dc505a2-8364-3ca6-956c-c333f461d951");
        e("virus", "attribute.name.generic.max_health", "6eb488c5-c52b-3bb4-9727-66d5dcb2a4bc");
    }

    @Test
    void expectedTableMatchesTheFormula() {
        for (Map.Entry<String, String> entry : EXPECTED.entrySet()) {
            String name = entry.getKey().substring(0, entry.getKey().indexOf('|'));
            String full = "kuvalich:dynamic_attribute:" + name + ":" + DESCRIPTION.get(entry.getKey());
            assertEquals(entry.getValue(),
                    UUID.nameUUIDFromBytes(full.getBytes(StandardCharsets.UTF_8)).toString(), entry.getKey());
        }
    }

    @Test
    void everyModifierUuidMatches1201() throws Exception {
        Method uuidOf = DynamicAttributeManager.class.getDeclaredMethod("getModifierUUID", String.class, IAttribute.class);
        uuidOf.setAccessible(true);

        DynamicAttributes.HEALTH.getRegistryName();
        TreeSet<String> expected = new TreeSet<>();
        for (Map.Entry<String, String> entry : EXPECTED.entrySet()) {
            expected.add(entry.getKey().substring(0, entry.getKey().indexOf('|')) + " " + entry.getValue());
        }
        TreeSet<String> actual = new TreeSet<>();
        int count = 0;
        for (DynamicAttribute definition : DynamicAttribute.getAll()) {
            for (IAttribute target : definition.getModifierConfigs().keySet()) {
                UUID id = (UUID) uuidOf.invoke(null, definition.getRegistryName(), target);
                actual.add(definition.getRegistryName() + " " + id);
                count++;
            }
        }
        assertEquals(expected, actual);
        assertEquals(EXPECTED.size(), count);
    }
}
