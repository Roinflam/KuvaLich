package pers.roinflam.kuvalich.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.utils.InventoryUtil;

import java.util.UUID;

/**
 * 创造模式下背包满时往身上发东西：1.12.2 的 add / addItemStackToInventory 放不下会把剩余清零，
 * giveOrDrop 必须一个不少，背包里多出来的加上地上的等于发出去的
 */
@GameTestHolder("kuvalich")
@PrefixGameTestTemplate(false)
public final class InventoryGiveTests {
    static final String BATCH = "kl_inventory_give";

    private InventoryGiveTests() {
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void creativeFullInventoryGiveDrops(GameTestHelper h) {
        run(h, false);
    }

    /** 有一格还能并 24 个：并进去 24 个，剩下 40 个落地 */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void creativePartialRoomGiveSplits(GameTestHelper h) {
        run(h, true);
    }

    private static void run(GameTestHelper h, boolean partialRoom) {
        EntityPlayerMP p = MockPlayers.joinServer(h.getLevel(),
                new GameProfile(UUID.randomUUID(), partialRoom ? "kl_give_b" : "kl_give_a"));
        try {
            p.setGameType(GameType.CREATIVE);
            Vec3d at = h.absoluteVec(new Vec3d(2.5D, 1.0D, 2.5D));
            p.setPositionAndUpdate(at.x, at.y, at.z);
            InventoryPlayer inv = p.inventory;
            for (int i = 0; i < inv.mainInventory.size(); i++) {
                inv.mainInventory.set(i, new ItemStack(Items.ROTTEN_FLESH, 64));
            }
            inv.offHandInventory.set(0, new ItemStack(Items.ROTTEN_FLESH, 64));
            inv.armorInventory.clear();
            int before = 0;
            if (partialRoom) {
                inv.mainInventory.set(5, new ItemStack(Items.DIAMOND, 40));
                before = 40;
            }
            AxisAlignedBB around = p.getEntityBoundingBox().grow(8.0D);
            for (EntityItem it : h.getLevel().getEntitiesWithinAABB(EntityItem.class, around)) {
                it.setDead();
            }

            boolean intoInventory = InventoryUtil.giveOrDrop(p, new ItemStack(Items.DIAMOND, 64));

            int ground = 0;
            for (EntityItem it : h.getLevel().getEntitiesWithinAABB(EntityItem.class, around)) {
                if (!it.isDead && it.getItem().getItem() == Items.DIAMOND) {
                    ground += it.getItem().getCount();
                }
                it.setDead();
            }
            int held = count(inv, Items.DIAMOND);
            h.assertTrue(held - before + ground == 64,
                    "背包多出来的加地上应等于 64，实际背包 " + (held - before) + "、地上 " + ground);
            h.assertTrue(!intoInventory, "放不全时应返回 false");
            if (partialRoom) {
                h.assertTrue(held == 64 && ground == 40, "应并进 24 个、落地 40 个，实际背包 " + held + "、地上 " + ground);
            } else {
                h.assertTrue(held == 0 && ground == 64, "背包全满应 64 个都落地，实际背包 " + held + "、地上 " + ground);
            }
            h.succeed();
        } finally {
            MockPlayers.leaveServer(p);
        }
    }

    private static int count(InventoryPlayer inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }
}
