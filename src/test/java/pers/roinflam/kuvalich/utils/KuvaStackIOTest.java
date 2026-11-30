package pers.roinflam.kuvalich.utils;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuvaStackIOTest {

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static byte[] bytes(NBTTagCompound tag) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CompressedStreamTools.write(tag, new DataOutputStream(out));
        return out.toByteArray();
    }

    private static ItemStack sampleSword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD, 1, 37);
        s.setStackDisplayName("abc");
        NBTTagCompound mod = new NBTTagCompound();
        mod.setFloat("damage", 1.5F);
        NBTTagList list = new NBTTagList();
        list.appendTag(new NBTTagString("x"));
        mod.setTag("modules", list);
        s.getTagCompound().setTag("kuvalich_weaponModules", mod);
        return s;
    }

    private static NBTTagCompound unknownRaw() {
        NBTTagCompound raw = new NBTTagCompound();
        raw.setString("id", "missingmod:gizmo");
        raw.setByte("Count", (byte) 3);
        raw.setShort("Damage", (short) 2);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("k", "v");
        raw.setTag("tag", tag);
        return raw;
    }

    @Test
    void knownItemRoundTripUnchanged() throws IOException {
        ItemStack sword = sampleSword();
        NBTTagCompound saved = KuvaStackIO.save(sword);
        KuvaStackIO.Loaded loaded = KuvaStackIO.load(saved);
        assertFalse(loaded.unreadable());
        assertTrue(ItemStack.areItemStacksEqual(sword, loaded.stack()));
        assertArrayEquals(bytes(saved), bytes(KuvaStackIO.save(loaded)));

        ItemStack diamonds = new ItemStack(Items.DIAMOND, 64);
        KuvaStackIO.Loaded d = KuvaStackIO.load(KuvaStackIO.save(diamonds));
        assertFalse(d.unreadable());
        assertEquals(64, d.stack().getCount());
        assertTrue(d.stack().getItem() == Items.DIAMOND);
    }

    @Test
    void unknownIdKeptAsIsAndWrittenBackByteForByte() throws IOException {
        NBTTagCompound raw = unknownRaw();
        byte[] before = bytes(raw);
        KuvaStackIO.Loaded loaded = KuvaStackIO.load(raw);
        assertTrue(loaded.unreadable());
        assertTrue(loaded.stack().isEmpty());
        assertArrayEquals(before, bytes(KuvaStackIO.save(loaded)));
        // 原始数据和留下来的那份不是同一个对象：改源头不影响写回去的
        raw.getCompoundTag("tag").setString("k", "changed");
        assertArrayEquals(before, bytes(KuvaStackIO.save(loaded)));
        // 写出去的也是副本
        KuvaStackIO.save(loaded).setString("id", "other:thing");
        assertArrayEquals(before, bytes(KuvaStackIO.save(loaded)));
    }

    @Test
    void emptyOrAirIdIsEmpty() {
        for (String id : new String[]{"", "minecraft:air"}) {
            NBTTagCompound raw = new NBTTagCompound();
            raw.setString("id", id);
            raw.setByte("Count", (byte) 2);
            raw.setTag("tag", new NBTTagCompound());
            KuvaStackIO.Loaded loaded = KuvaStackIO.load(raw);
            assertFalse(loaded.unreadable(), id);
            assertTrue(loaded.stack().isEmpty(), id);
        }
        NBTTagCompound noId = new NBTTagCompound();
        noId.setByte("Count", (byte) 1);
        assertFalse(KuvaStackIO.load(noId).unreadable());
    }

    @Test
    void realIdZeroCountIsEmpty() {
        NBTTagCompound raw = new NBTTagCompound();
        raw.setString("id", "minecraft:diamond");
        raw.setByte("Count", (byte) 0);
        KuvaStackIO.Loaded loaded = KuvaStackIO.load(raw);
        assertFalse(loaded.unreadable());
        assertTrue(loaded.stack().isEmpty());

        NBTTagCompound unknownZero = unknownRaw();
        unknownZero.setByte("Count", (byte) 0);
        assertFalse(KuvaStackIO.load(unknownZero).unreadable());
    }

    @Test
    void emptyStackSavesAsAirPlaceholder() {
        NBTTagCompound saved = KuvaStackIO.save(ItemStack.EMPTY);
        assertEquals("minecraft:air", saved.getString("id"));
        KuvaStackIO.Loaded loaded = KuvaStackIO.load(saved);
        assertFalse(loaded.unreadable());
        assertTrue(loaded.stack().isEmpty());
    }

    @Test
    void editingSavedNbtDoesNotTouchItem() throws IOException {
        ItemStack sword = sampleSword();
        NBTTagCompound tagBefore = sword.getTagCompound().copy();
        NBTTagCompound saved = KuvaStackIO.save(sword);
        assertNotSame(sword.getTagCompound(), saved.getCompoundTag("tag"));
        saved.getCompoundTag("tag").getCompoundTag("kuvalich_weaponModules").setFloat("damage", 99.0F);
        saved.getCompoundTag("tag").setString("extra", "x");
        assertEquals(tagBefore, sword.getTagCompound());
    }

    @Test
    void editingLoadedItemDoesNotTouchSource() throws IOException {
        NBTTagCompound source = KuvaStackIO.save(sampleSword());
        byte[] before = bytes(source);
        ItemStack loaded = KuvaStackIO.load(source).stack();
        assertNotSame(source.getCompoundTag("tag"), loaded.getTagCompound());
        loaded.getTagCompound().getCompoundTag("kuvalich_weaponModules").setFloat("damage", 99.0F);
        loaded.getTagCompound().setString("extra", "x");
        loaded.setStackDisplayName("changed");
        loaded.setCount(5);
        assertArrayEquals(before, bytes(source));
    }

    @Test
    void readStacksKeepsUnreadableAndCopies() throws IOException {
        ItemStack weapon = new ItemStack(Items.DIAMOND_SWORD);
        NBTTagList list = new NBTTagList();
        list.appendTag(KuvaStackIO.save(new ItemStack(Items.DIAMOND, 1)));
        list.appendTag(unknownRaw());
        list.appendTag(KuvaStackIO.save(ItemStack.EMPTY));
        KuvaItemData.updateSub(weapon, "kuvalich_weaponModules", c -> c.setTag("modules", list));
        byte[] before = bytes(weapon.getTagCompound());

        java.util.List<KuvaStackIO.Loaded> slots = KuvaItemData.readStacks(weapon, "kuvalich_weaponModules", "modules");
        assertEquals(3, slots.size());
        assertFalse(slots.get(0).unreadable());
        assertTrue(slots.get(1).unreadable());
        assertTrue(slots.get(2).stack().isEmpty() && !slots.get(2).unreadable());
        slots.get(0).stack().setStackDisplayName("changed");
        assertArrayEquals(before, bytes(weapon.getTagCompound()));

        KuvaItemData.writeStacks(weapon, "kuvalich_weaponModules", "modules", KuvaItemData.readStacks(weapon,
                "kuvalich_weaponModules", "modules"));
        assertArrayEquals(before, bytes(weapon.getTagCompound()));
    }
}
