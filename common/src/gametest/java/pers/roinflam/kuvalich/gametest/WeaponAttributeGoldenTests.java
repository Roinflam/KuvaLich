package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.base.item.KuvaWeaponAttributes;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;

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

    /** 1.21.1 的修饰符没有 UUID 和名字，只剩 id；每行是「属性 id 数值 运算」 */
    private static List<String> lines(ItemAttributeModifiers mods, EquipmentSlot slot) {
        List<String> out = new ArrayList<>();
        for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
            if (!e.slot().test(slot)) {
                continue;
            }
            AttributeModifier m = e.modifier();
            out.add(e.attribute().unwrapKey().map(k -> k.location().toString()).orElse("?") + " " + m.id()
                    + " " + m.amount() + " " + m.operation());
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
                    List<String> ls = lines(KuvaWeaponAttributes.compute(s), slot);
                    out.line(slot.getName() + " " + ls.size());
                    ls.forEach(l -> out.line("  " + l));
                }
                h.assertTrue(!lines(KuvaWeaponAttributes.compute(s), EquipmentSlot.MAINHAND).isEmpty(), id + " 主手应当有修饰符");
            }
        }
        out.write(h.getLevel().getServer());
        h.succeed();
    }
}
