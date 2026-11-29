package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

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

    private static void dropModule(ServerPlayer p, double raw) {
        ItemStack stack = new ItemStack(Items.PAPER);
        KuvaItemData.updateSub(stack, "kuvalich_modules", mt -> {
            mt.putInt("ModuleLevel", 10);
            ListTag list = new ListTag();
            CompoundTag a = new CompoundTag();
            a.putString("attributeType", "itemDropMultiplier");
            a.putDouble("attributeValue", raw);
            list.add(a);
            mt.put("attributeList", list);
        });
        p.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).ifPresent(m -> m.setOne(stack));
    }

    private static Zombie victim(GameTestHelper h) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        z.setPos(at.x, at.y, at.z);
        return z;
    }

    private static LivingDropsEvent post(GameTestHelper h, Zombie z, ServerPlayer killer, int nuggets) {
        List<ItemEntity> drops = new ArrayList<>();
        drops.add(new ItemEntity(z.level(), z.getX(), z.getY(), z.getZ(), new ItemStack(Items.GOLD_NUGGET, nuggets)));
        LivingDropsEvent evt = new LivingDropsEvent(z, h.getLevel().damageSources().playerAttack(killer), drops, 0, true);
        MinecraftForge.EVENT_BUS.post(evt);
        return evt;
    }

    private static int nuggets(LivingDropsEvent evt) {
        int n = 0;
        for (ItemEntity e : evt.getDrops()) {
            if (e.getItem().is(Items.GOLD_NUGGET)) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void multipliedOnceThroughBus(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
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
        ServerPlayer p = KuvaTestKit.player(h);
        dropModule(p, 1.0);
        h.runAfterDelay(2, () -> {
            Zombie z = victim(h);
            Consumer<LivingDropsEvent> cancel = e -> {
                if (e.getEntity() == z) {
                    e.setCanceled(true);
                }
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, false, LivingDropsEvent.class, cancel);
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

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
