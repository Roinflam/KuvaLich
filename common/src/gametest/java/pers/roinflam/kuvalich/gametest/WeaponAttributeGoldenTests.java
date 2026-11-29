package pers.roinflam.kuvalich.gametest;

import com.google.common.collect.Multimap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 13 把开光武器在几种固定 NBT 下的主手 / 副手属性修饰符写成文本。
 *
 * <p>武器的 {@code getBaseAttribute} 会掷骰，这里不调它，基础面板直接写死；等级只看 {@code kuvalich.Number}。
 * 用来盯住「属性按 NBT 现算」这条路，尤其棱镜真理那个 {@code super.getAttributeModifiers} 不能换成默认修饰符。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WeaponAttributeGoldenTests {

    private static final String[] WEAPONS = {
            "arca_titron", "caustacyst", "destreza_prime", "gram_prime", "guandao_prime", "kuva_shildeg", "machete",
            "paracesis", "pennant", "prisma_veritux", "reaper_prime", "sancti_magistar", "vitrica"
    };
    private static final int[] LEVELS = {-1, 0, 60, 100};

    private WeaponAttributeGoldenTests() {
    }

    private static ItemStack sample(Item item, int level) {
        ItemStack s = new ItemStack(item);
        if (level < 0) {
            return s;
        }
        KuvaItemData.update(s, tag -> {
            CompoundTag own = new CompoundTag();
            own.putInt("Number", level);
            tag.put(Reference.MOD_ID, own);
            CompoundTag base = new CompoundTag();
            base.putDouble("damage", 1.1);
            base.putDouble("criticalStrikeProbability", 0.3);
            base.putDouble("criticalStrikeMultiplier", 2.5);
            base.putDouble("triggerChance", 0.25);
            tag.put(Reference.MOD_ID + "_weaponModules", base);
        });
        return s;
    }

    private static List<String> lines(Multimap<Attribute, AttributeModifier> map) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<Attribute, AttributeModifier> e : map.entries()) {
            AttributeModifier m = e.getValue();
            out.add(BuiltInRegistries.ATTRIBUTE.getKey(e.getKey()) + " " + m.getId() + " " + m.getName()
                    + " " + m.getAmount() + " " + m.getOperation());
        }
        out.sort(null);
        return out;
    }

    @GameTest(template = "empty")
    public static void weaponAttributeGolden(GameTestHelper h) {
        GoldenText out = new GoldenText("WeaponAttributeGolden");
        for (String id : WEAPONS) {
            Item item = BuiltInRegistries.ITEM.get(KuvaIds.of(Reference.MOD_ID, id));
            h.assertTrue(item instanceof AbstractKuvaWeapon, "找不到开光武器 " + id);
            for (int level : LEVELS) {
                ItemStack s = sample(item, level);
                out.line("== " + id + (level < 0 ? " 无 NBT" : " Number=" + level));
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                    List<String> ls = lines(s.getAttributeModifiers(slot));
                    out.line(slot.getName() + " " + ls.size());
                    ls.forEach(l -> out.line("  " + l));
                }
                h.assertTrue(!s.getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty(), id + " 主手应当有修饰符");
            }
        }
        out.write(h.getLevel().getServer());
        h.succeed();
    }
}
