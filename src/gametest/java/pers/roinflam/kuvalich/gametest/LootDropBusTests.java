package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;

/**
 * 掉落事件经 Forge 总线真发一次：战利品倍率只乘一次；被别人取消了就不乘。
 *
 * <p>{@code LootDropTests} 是直接调处理方法的，换了总线接法以后挂两次、挂漏都看不出来，这里补上。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LootDropBusTests {

    private static final String BATCH = "kl_loot_drop_bus";

    private LootDropBusTests() {
    }

    private static void dropModule(EntityPlayerMP p, double raw) {
        ItemStack stack = new ItemStack(Items.PAPER);
        KuvaItemData.updateSub(stack, "kuvalich_modules", mt -> {
            mt.setInteger("ModuleLevel", 10);
            NBTTagList list = new NBTTagList();
            NBTTagCompound a = new NBTTagCompound();
            a.setString("attributeType", "itemDropMultiplier");
            a.setDouble("attributeValue", raw);
            list.appendTag(a);
            mt.setTag("attributeList", list);
        });
        KuvaTestKit.ifPresent(p.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES, null), m -> m.setOne(stack));
    }

    private static EntityZombie victim(GameTestHelper h) {
        EntityZombie z = new EntityZombie(h.getLevel());
        Vec3d at = h.absoluteVec(new Vec3d(1.5, 1, 1.5));
        z.setPosition(at.x, at.y, at.z);
        return z;
    }

    private static LivingDropsEvent post(GameTestHelper h, EntityZombie z, EntityPlayerMP killer, int nuggets) {
        List<EntityItem> drops = new ArrayList<>();
        drops.add(new EntityItem(z.world, z.posX, z.posY, z.posZ, new ItemStack(Items.GOLD_NUGGET, nuggets)));
        LivingDropsEvent evt = new LivingDropsEvent(z, DamageSource.causePlayerDamage(killer), drops, 0, true);
        MinecraftForge.EVENT_BUS.post(evt);
        return evt;
    }

    private static int nuggets(LivingDropsEvent evt) {
        int n = 0;
        for (EntityItem e : evt.getDrops()) {
            if (e.getItem().getItem() == Items.GOLD_NUGGET) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void multipliedOnceThroughBus(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        dropModule(p, 1.0);
        // 战甲词条按 tick 缓存，隔一 tick 再发
        h.runAfterDelay(2, () -> {
            LivingDropsEvent evt = post(h, victim(h), p, 10);
            h.assertTrue(!evt.isCanceled(), "没人取消，事件不该被取消");
            h.assertTrue(nuggets(evt) == 20, "×2 经总线只该乘一次：应为 20，实际 " + nuggets(evt));
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void canceledEarlierNotMultiplied(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        dropModule(p, 1.0);
        h.runAfterDelay(2, () -> {
            EntityZombie z = victim(h);
            CancelDrops cancel = new CancelDrops(z);
            MinecraftForge.EVENT_BUS.register(cancel);
            LivingDropsEvent evt;
            try {
                evt = post(h, z, p, 10);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(cancel);
            }
            h.assertTrue(evt.isCanceled(), "LOW 那条应当把事件取消了");
            h.assertTrue(nuggets(evt) == 10, "取消后不该再乘：应为 10，实际 " + nuggets(evt));
            h.succeed();
        });
    }

    public static final class CancelDrops {
        private final EntityZombie z;

        CancelDrops(EntityZombie z) {
            this.z = z;
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public void on(LivingDropsEvent e) {
            if (e.getEntity() == z) {
                e.setCanceled(true);
            }
        }
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
