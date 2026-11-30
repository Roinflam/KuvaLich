package pers.roinflam.kuvalich.dynamicattribute;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mc112.attr.Operation;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

// 同级重复施加的快速路径只给没有 onTick 的定义走；带 onTick 的七种元素状态照旧换成新实例。
class DynamicAttributeTickPathTest {

    private static final List<String> WITH_ON_TICK =
            Arrays.asList("corrosion", "fire", "ice", "poison", "puncture", "radiation", "virus");

    public static class Dummy extends EntityLivingBase {
        public Dummy() {
            super(null);
        }

        @Override
        public Iterable<ItemStack> getArmorInventoryList() {
            return Collections.emptyList();
        }

        @Override
        public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public void setItemStackToSlot(EntityEquipmentSlot slot, ItemStack stack) {
        }

        @Override
        public EnumHandSide getPrimaryHand() {
            return EnumHandSide.RIGHT;
        }
    }

    private static EntityLivingBase newEntity() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Dummy entity = (Dummy) ((Unsafe) f.get(null)).allocateInstance(Dummy.class);
        entity.setUniqueId(UUID.randomUUID());
        for (IAttribute a : new IAttribute[]{SharedMonsterAttributes.MAX_HEALTH, SharedMonsterAttributes.ARMOR,
                SharedMonsterAttributes.ARMOR_TOUGHNESS, SharedMonsterAttributes.MOVEMENT_SPEED,
                SharedMonsterAttributes.ATTACK_SPEED, SharedMonsterAttributes.FLYING_SPEED,
                SharedMonsterAttributes.ATTACK_DAMAGE, SharedMonsterAttributes.KNOCKBACK_RESISTANCE}) {
            entity.getAttributeMap().registerAttribute(a);
        }
        return entity;
    }

    private static DynamicAttributeInstance current(EntityLivingBase entity, DynamicAttribute attribute) {
        for (DynamicAttributeInstance i : DynamicAttributeManager.getInstances(entity)) {
            if (i.getAttribute().equals(attribute)) {
                return i;
            }
        }
        return null;
    }

    private static void tick(EntityLivingBase entity, int times) throws Exception {
        Method m = DynamicAttributeManager.class.getDeclaredMethod("processEntityTick", EntityLivingBase.class);
        m.setAccessible(true);
        for (int i = 0; i < times; i++) {
            m.invoke(null, entity);
        }
    }

    @Test
    void exactlySevenDefinitionsHaveOnTick() {
        DynamicAttributes.HEALTH.getRegistryName();
        TreeSet<String> names = new TreeSet<>();
        for (DynamicAttribute d : DynamicAttribute.getAll()) {
            if (d.getOnTickCallback() != null) {
                names.add(d.getRegistryName());
                assertEquals(10, d.getTickInterval(), d.getRegistryName());
            }
        }
        assertEquals(new TreeSet<>(WITH_ON_TICK), names);
    }

    @Test
    void sameLevelReapplyReplacesInstanceOnlyWhenOnTick() throws Exception {
        DynamicAttributes.HEALTH.getRegistryName();
        for (DynamicAttribute d : DynamicAttribute.getAll()) {
            EntityLivingBase entity = newEntity();
            // 火焰的 onTick 会升级，这里不 tick，只看施加时走哪条路
            DynamicAttributeInstance first = d.createInstance(100, 0);
            DynamicAttributeManager.apply(entity, first);
            DynamicAttributeInstance second = d.createInstance(200, 0);
            DynamicAttributeManager.apply(entity, second);

            DynamicAttributeInstance now = current(entity, d);
            assertNotNull(now, d.getRegistryName());
            assertEquals(200, now.getDuration(), d.getRegistryName());
            if (d.getOnTickCallback() != null) {
                assertSame(second, now, d.getRegistryName() + " 应换成新实例");
            } else {
                assertSame(first, now, d.getRegistryName() + " 应走快速路径留着旧实例");
            }
            assertEquals(1, DynamicAttributeManager.getInstances(entity).size(), d.getRegistryName());
            DynamicAttributeManager.clearAll(entity);
        }
    }

    @Test
    void modifiersWrittenWithExpectedValues() throws Exception {
        EntityLivingBase entity = newEntity();
        DynamicAttributeManager.apply(entity, DynamicAttributes.CORROSION.createInstance(100, 4));
        for (Map.Entry<IAttribute, DynamicAttribute.ModifierConfig> e
                : DynamicAttributes.CORROSION.getModifierConfigs().entrySet()) {
            IAttributeInstance inst = entity.getEntityAttribute(e.getKey());
            AttributeModifier found = null;
            for (AttributeModifier m : inst.getModifiers()) {
                if (m.getName().equals("DynamicAttribute:corrosion")) {
                    found = m;
                }
            }
            assertNotNull(found);
            assertEquals(Operation.MULTIPLY_TOTAL.id(), found.getOperation());
            assertEquals(-(0.26 + 4 * 0.06), found.getAmount(), 1e-12);
        }
        DynamicAttributeManager.remove(entity, DynamicAttributes.CORROSION);
        for (IAttribute a : DynamicAttributes.CORROSION.getModifierConfigs().keySet()) {
            assertEquals(0, entity.getEntityAttribute(a).getModifiers().size());
        }
    }

    @Test
    void fireEscalatesEveryTenTicksUpToThree() throws Exception {
        EntityLivingBase entity = newEntity();
        DynamicAttributeManager.apply(entity, DynamicAttributes.FIRE.createInstance(200, 0));
        int[] expected = {0, 1, 2, 3, 3};
        double[] armor = {-0.15, -0.30, -0.40, -0.50, -0.50};
        for (int step = 0; step < expected.length; step++) {
            if (step > 0) {
                tick(entity, 10);
            }
            DynamicAttributeInstance now = current(entity, DynamicAttributes.FIRE);
            assertNotNull(now);
            assertEquals(expected[step], now.getAmplifier(), "第 " + step + " 段");
            IAttributeInstance inst = entity.getEntityAttribute(SharedMonsterAttributes.ARMOR);
            assertEquals(1, inst.getModifiers().size());
            assertEquals(armor[step], inst.getModifiers().iterator().next().getAmount(), 1e-12);
        }
        // 升级时用的是剩余时长：200 - 40 tick
        assertEquals(160, current(entity, DynamicAttributes.FIRE).getDuration());
        tick(entity, 160);
        assertEquals(null, DynamicAttributeManager.getInstances(entity));
        assertEquals(0, entity.getEntityAttribute(SharedMonsterAttributes.ARMOR).getModifiers().size());
    }
}
