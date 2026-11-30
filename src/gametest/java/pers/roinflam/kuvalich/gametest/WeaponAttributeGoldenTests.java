package pers.roinflam.kuvalich.gametest;

import com.google.common.collect.Multimap;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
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
            NBTTagCompound own = new NBTTagCompound();
            own.setInteger("Number", level);
            tag.setTag(Reference.MOD_ID, own);
            NBTTagCompound base = new NBTTagCompound();
            base.setDouble("damage", 1.1);
            base.setDouble("criticalStrikeProbability", 0.3);
            base.setDouble("criticalStrikeMultiplier", 2.5);
            base.setDouble("triggerChance", 0.25);
            tag.setTag(Reference.MOD_ID + "_weaponModules", base);
        });
        return s;
    }

    private static List<String> lines(Multimap<String, AttributeModifier> map) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, AttributeModifier> e : map.entries()) {
            AttributeModifier m = e.getValue();
            out.add(e.getKey() + " " + m.getID() + " " + m.getName()
                    + " " + m.getAmount() + " " + m.getOperation());
        }
        out.sort(null);
        return out;
    }

    @GameTest(template = "empty")
    public static void weaponAttributeGolden(GameTestHelper h) {
        GoldenText out = new GoldenText("WeaponAttributeGolden");
        for (String id : WEAPONS) {
            Item item = ForgeRegistries.ITEMS.getValue(KuvaIds.of(Reference.MOD_ID, id));
            h.assertTrue(item instanceof AbstractKuvaWeapon, "找不到开光武器 " + id);
            for (int level : LEVELS) {
                ItemStack s = sample(item, level);
                out.line("== " + id + (level < 0 ? " 无 NBT" : " Number=" + level));
                for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.MAINHAND, EntityEquipmentSlot.OFFHAND}) {
                    List<String> ls = lines(s.getAttributeModifiers(slot));
                    out.line(slot.getName() + " " + ls.size());
                    ls.forEach(l -> out.line("  " + l));
                }
                h.assertTrue(!s.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).isEmpty(), id + " 主手应当有修饰符");
            }
        }
        out.write(h.getLevel().getMinecraftServer());
        h.succeed();
    }
}
