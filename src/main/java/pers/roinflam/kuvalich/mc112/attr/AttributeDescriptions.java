package pers.roinflam.kuvalich.mc112.attr;

import net.minecraft.entity.ai.attributes.IAttribute;

import javax.annotation.Nonnull;
import java.util.HashMap;
import java.util.Map;

// 1.12.2：属性没有 descriptionId，按 1.20.1 的写法对回去，拿它算的 UUID 才和 1.20.1 逐个相同。
// 别的模组的属性对不上就用 1.12.2 的名字，只要求自己前后一致。
public final class AttributeDescriptions {

    private static final Map<String, String> DESCRIPTION_IDS = new HashMap<>();

    static {
        DESCRIPTION_IDS.put("generic.maxHealth", "attribute.name.generic.max_health");
        DESCRIPTION_IDS.put("generic.followRange", "attribute.name.generic.follow_range");
        DESCRIPTION_IDS.put("generic.knockbackResistance", "attribute.name.generic.knockback_resistance");
        DESCRIPTION_IDS.put("generic.movementSpeed", "attribute.name.generic.movement_speed");
        DESCRIPTION_IDS.put("generic.flyingSpeed", "attribute.name.generic.flying_speed");
        DESCRIPTION_IDS.put("generic.attackDamage", "attribute.name.generic.attack_damage");
        DESCRIPTION_IDS.put("generic.attackSpeed", "attribute.name.generic.attack_speed");
        DESCRIPTION_IDS.put("generic.armor", "attribute.name.generic.armor");
        DESCRIPTION_IDS.put("generic.armorToughness", "attribute.name.generic.armor_toughness");
        DESCRIPTION_IDS.put("generic.luck", "attribute.name.generic.luck");
        DESCRIPTION_IDS.put("generic.reachDistance", "forge.block_reach");
        DESCRIPTION_IDS.put("kuvalich.entity_reach", "forge.entity_reach");
    }

    private AttributeDescriptions() {
    }

    @Nonnull
    public static String descriptionId(@Nonnull IAttribute attribute) {
        String id = DESCRIPTION_IDS.get(attribute.getName());
        return id != null ? id : attribute.getName();
    }
}
