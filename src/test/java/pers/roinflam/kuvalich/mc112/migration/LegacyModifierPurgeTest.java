package pers.roinflam.kuvalich.mc112.migration;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyModifierPurgeTest {

    private static final UUID FIXED_HEALTH = UUID.fromString("a1b2c3d4-1111-2222-3333-444444444444");
    private static final UUID FIXED_ARMOR = UUID.fromString("a1b2c3d4-5555-6666-7777-888888888888");

    // 2.0.0 隐藏药水登记的 (属性, UUID)，29 处、26 个不同的 UUID（2.0.0 的 potion/hide）
    private static final Object[][] HIDDEN = {
            {SharedMonsterAttributes.ARMOR, "526ce451-3186-4ad8-9875-eac501ca6973"},
            {SharedMonsterAttributes.ARMOR_TOUGHNESS, "96cfa4a3-4759-49b9-bcc3-5649e0f9329a"},
            {SharedMonsterAttributes.ATTACK_SPEED, "9d273c20-b591-cb58-3a87-68818010a6d3"},
            {SharedMonsterAttributes.ARMOR, "24bd151e-db46-5104-a839-2f622ee2b7b7"},
            {SharedMonsterAttributes.ARMOR_TOUGHNESS, "73f4e5dc-7089-33f4-4167-6af8c0b9a71e"},
            {SharedMonsterAttributes.ARMOR, "35999521-78bc-9f76-6449-2f2c3d1d02e6"},
            {SharedMonsterAttributes.ARMOR_TOUGHNESS, "6e85e3ef-5533-45f1-532a-4f48fb5370bd"},
            {SharedMonsterAttributes.ATTACK_SPEED, "6618726d-bbc7-4abf-6585-513b401e96e8"},
            {SharedMonsterAttributes.MAX_HEALTH, "58a0e999-d0c7-4832-8bc5-e3865bcce871"},
            {SharedMonsterAttributes.MOVEMENT_SPEED, "d689c26c-5a98-1eb9-90ab-0c014b0f1875"},
            {SharedMonsterAttributes.ATTACK_SPEED, "a8ad62d9-ffa8-ccd1-b93f-b6dc3ceb2602"},
            {SharedMonsterAttributes.FLYING_SPEED, "09d42c58-64d7-d9e9-00d4-59a0cf236283"},
            {SharedMonsterAttributes.KNOCKBACK_RESISTANCE, "045a487e-3764-4a6c-b37e-f55e59a45535"},
            {SharedMonsterAttributes.MOVEMENT_SPEED, "668f048e-5669-4f2d-a173-31121de3eecd"},
            {SharedMonsterAttributes.ARMOR, "a87e8a34-c4bc-469d-9998-5ee2b7981582"},
            {SharedMonsterAttributes.ARMOR_TOUGHNESS, "5477e61e-19a6-4c54-9df9-1b0c4a09a411"},
            {SharedMonsterAttributes.ATTACK_SPEED, "cc2c413f-a688-c135-335d-f8c0cb2a890d"},
            {SharedMonsterAttributes.MAX_HEALTH, "ac5c03ba-a248-4ca2-b87e-6fc2b876e3b9"},
            {SharedMonsterAttributes.KNOCKBACK_RESISTANCE, "5612ee20-975d-b1de-2c5c-fe08c0e07fd8"},
            {SharedMonsterAttributes.MOVEMENT_SPEED, "d7c96c9d-8be3-4711-af76-605d3e8eb3f7"},
            {EntityPlayer.REACH_DISTANCE, "593af4a4-1610-40b9-8781-e4d6458b02ab"},
            {SharedMonsterAttributes.ATTACK_DAMAGE, "f9f7ca3a-efb5-9198-4d57-fb867b06a861"},
            {SharedMonsterAttributes.ATTACK_SPEED, "dcf8e47c-7bfe-fc43-fc4b-0c54f0d2cce0"},
            {EntityPlayer.REACH_DISTANCE, "a4460772-4f4d-4f3d-8a4f-f613956f5688"},
            {SharedMonsterAttributes.ATTACK_DAMAGE, "54e6650c-bbb5-e71b-c23b-05b914976ddc"},
            {SharedMonsterAttributes.ATTACK_SPEED, "54e6650c-bbb5-e71b-c23b-05b914976ddc"},
            {SharedMonsterAttributes.ARMOR, "54e6650c-bbb5-e71b-c23b-05b914976ddc"},
            {SharedMonsterAttributes.ARMOR_TOUGHNESS, "1d2a4d76-3443-62d4-2288-3e8767921e5c"},
            {SharedMonsterAttributes.MOVEMENT_SPEED, "d689c26c-5a98-1eb9-90ab-0c014b0f1875"},
    };

    @BeforeAll
    static void boot() {
        Bootstrap.register();
    }

    private static AbstractAttributeMap fullMap() {
        AbstractAttributeMap map = new AttributeMap();
        for (IAttribute a : new IAttribute[]{SharedMonsterAttributes.MAX_HEALTH, SharedMonsterAttributes.FOLLOW_RANGE,
                SharedMonsterAttributes.KNOCKBACK_RESISTANCE, SharedMonsterAttributes.MOVEMENT_SPEED,
                SharedMonsterAttributes.FLYING_SPEED, SharedMonsterAttributes.ATTACK_DAMAGE,
                SharedMonsterAttributes.ATTACK_SPEED, SharedMonsterAttributes.ARMOR,
                SharedMonsterAttributes.ARMOR_TOUGHNESS, SharedMonsterAttributes.LUCK, EntityPlayer.REACH_DISTANCE}) {
            map.registerAttribute(a);
        }
        return map;
    }

    @Test
    void listMatchesHiddenPotions() {
        java.util.Set<UUID> fromTable = new java.util.HashSet<>();
        for (Object[] row : HIDDEN) {
            fromTable.add(UUID.fromString((String) row[1]));
        }
        assertEquals(26, LegacyModifierPurge.LEGACY_UUIDS.size());
        assertEquals(fromTable, LegacyModifierPurge.LEGACY_UUIDS);
    }

    @Test
    void allHiddenModifiersGoOthersStay() {
        AbstractAttributeMap map = fullMap();
        int applied = 0;
        for (Object[] row : HIDDEN) {
            IAttributeInstance inst = map.getAttributeInstance((IAttribute) row[0]);
            UUID uuid = UUID.fromString((String) row[1]);
            // 冰冻和 vitrica 在移速上用的是同一个 UUID，同时生效时后一个盖掉前一个
            if (inst.getModifier(uuid) == null) {
                inst.applyModifier(new AttributeModifier(uuid, "effect", 0.1, 2));
                applied++;
            }
        }
        assertEquals(28, applied);
        UUID spawnBonus = UUID.randomUUID();
        map.getAttributeInstance(SharedMonsterAttributes.FOLLOW_RANGE)
                .applyModifier(new AttributeModifier(spawnBonus, "Random spawn bonus", 0.05, 1));
        map.getAttributeInstance(SharedMonsterAttributes.ARMOR)
                .applyModifier(new AttributeModifier(FIXED_ARMOR, "Warframe Fixed Armor Cap", 8.0, 0));

        assertEquals(applied, LegacyModifierPurge.purgeAttributes(map));
        for (IAttributeInstance inst : map.getAllAttributes()) {
            for (UUID uuid : LegacyModifierPurge.LEGACY_UUIDS) {
                assertNull(inst.getModifier(uuid));
            }
        }
        assertNotNull(map.getAttributeInstance(SharedMonsterAttributes.FOLLOW_RANGE).getModifier(spawnBonus));
        assertNotNull(map.getAttributeInstance(SharedMonsterAttributes.ARMOR).getModifier(FIXED_ARMOR));
        assertEquals(0, LegacyModifierPurge.purgeAttributes(map));
    }

    @Test
    void s0PlayerAttributes() throws IOException {
        NBTTagCompound player;
        try (InputStream in = getClass().getResourceAsStream("/pers/roinflam/kuvalich/legacy/S0Player-2.0.0.dat")) {
            assertNotNull(in);
            player = CompressedStreamTools.readCompressed(in);
        }
        AbstractAttributeMap map = fullMap();
        SharedMonsterAttributes.setAttributeModifiers(map, player.getTagList("Attributes", Constants.NBT.TAG_COMPOUND));
        assertEquals(30.0001, map.getAttributeInstance(SharedMonsterAttributes.MAX_HEALTH).getAttributeValue(), 1e-3);

        // 样本里 15 条修饰符：13 条隐藏药水的，加战甲卡的固定生命、固定护甲
        assertEquals(13, LegacyModifierPurge.purgeAttributes(map));
        IAttributeInstance health = map.getAttributeInstance(SharedMonsterAttributes.MAX_HEALTH);
        IAttributeInstance armor = map.getAttributeInstance(SharedMonsterAttributes.ARMOR);
        assertEquals(1, health.getModifiers().size());
        assertEquals(9.918e-05, health.getModifier(FIXED_HEALTH).getAmount(), 1e-8);
        assertEquals(0, health.getModifier(FIXED_HEALTH).getOperation());
        assertEquals(1, armor.getModifiers().size());
        assertEquals(8.0, armor.getModifier(FIXED_ARMOR).getAmount(), 1e-9);
        assertEquals(20.0001, health.getAttributeValue(), 1e-3);
        assertEquals(0, map.getAttributeInstance(SharedMonsterAttributes.ATTACK_SPEED).getModifiers().size());
        assertEquals(0, map.getAttributeInstance(EntityPlayer.REACH_DISTANCE).getModifiers().size());
        assertEquals(0, LegacyModifierPurge.purgeAttributes(map));
    }

    @Test
    void healthClampedAfterPurge() {
        EntityZombie zombie = new EntityZombie(null);
        zombie.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).applyModifier(new AttributeModifier(
                UUID.fromString("58a0e999-d0c7-4832-8bc5-e3865bcce871"), "effect.health 4", 0.5, 2));
        zombie.setHealth(30.0F);
        assertEquals(30.0F, zombie.getHealth(), 1e-4);

        assertEquals(1, LegacyModifierPurge.purge(zombie));
        assertEquals(20.0F, zombie.getMaxHealth(), 1e-4);
        assertEquals(20.0F, zombie.getHealth(), 1e-4);
        assertEquals(0, LegacyModifierPurge.purge(zombie));
        assertEquals(20.0F, zombie.getHealth(), 1e-4);
    }

    @Test
    void healthUntouchedWhenNothingRemoved() {
        EntityZombie zombie = new EntityZombie(null);
        zombie.setHealth(7.0F);
        assertEquals(0, LegacyModifierPurge.purge(zombie));
        assertEquals(7.0F, zombie.getHealth(), 1e-4);
    }
}
