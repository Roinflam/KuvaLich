package pers.roinflam.kuvalich.mc112.migration;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 2.0.0 的 22 个隐藏药水从没注册过，存档时生效着的那几个读档就丢了，挂上去的属性修饰符却跟着实体存了下来，
 * 成了永久加减。旧档世界里活体进世界时按这 26 个固定 UUID 摘掉，玩家和生物都摘；摘完血量高出上限的夹回上限。
 * <p>
 * 战甲卡的固定生命、固定护甲两个修饰符两版 UUID 相同、新版接着管，不在这里。
 * 摘过的不会再出现，反复跑结果一样。
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public final class LegacyModifierPurge {

    // 2.0.0 的 potion/hide/*：同一个 UUID 挂在几个属性上的（vitrica、ice）只列一次
    public static final Set<UUID> LEGACY_UUIDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            UUID.fromString("526ce451-3186-4ad8-9875-eac501ca6973"),
            UUID.fromString("96cfa4a3-4759-49b9-bcc3-5649e0f9329a"),
            UUID.fromString("9d273c20-b591-cb58-3a87-68818010a6d3"),
            UUID.fromString("24bd151e-db46-5104-a839-2f622ee2b7b7"),
            UUID.fromString("73f4e5dc-7089-33f4-4167-6af8c0b9a71e"),
            UUID.fromString("35999521-78bc-9f76-6449-2f2c3d1d02e6"),
            UUID.fromString("6e85e3ef-5533-45f1-532a-4f48fb5370bd"),
            UUID.fromString("6618726d-bbc7-4abf-6585-513b401e96e8"),
            UUID.fromString("58a0e999-d0c7-4832-8bc5-e3865bcce871"),
            UUID.fromString("d689c26c-5a98-1eb9-90ab-0c014b0f1875"),
            UUID.fromString("a8ad62d9-ffa8-ccd1-b93f-b6dc3ceb2602"),
            UUID.fromString("09d42c58-64d7-d9e9-00d4-59a0cf236283"),
            UUID.fromString("045a487e-3764-4a6c-b37e-f55e59a45535"),
            UUID.fromString("668f048e-5669-4f2d-a173-31121de3eecd"),
            UUID.fromString("a87e8a34-c4bc-469d-9998-5ee2b7981582"),
            UUID.fromString("5477e61e-19a6-4c54-9df9-1b0c4a09a411"),
            UUID.fromString("cc2c413f-a688-c135-335d-f8c0cb2a890d"),
            UUID.fromString("ac5c03ba-a248-4ca2-b87e-6fc2b876e3b9"),
            UUID.fromString("5612ee20-975d-b1de-2c5c-fe08c0e07fd8"),
            UUID.fromString("d7c96c9d-8be3-4711-af76-605d3e8eb3f7"),
            UUID.fromString("593af4a4-1610-40b9-8781-e4d6458b02ab"),
            UUID.fromString("f9f7ca3a-efb5-9198-4d57-fb867b06a861"),
            UUID.fromString("dcf8e47c-7bfe-fc43-fc4b-0c54f0d2cce0"),
            UUID.fromString("a4460772-4f4d-4f3d-8a4f-f613956f5688"),
            UUID.fromString("54e6650c-bbb5-e71b-c23b-05b914976ddc"),
            UUID.fromString("1d2a4d76-3443-62d4-2288-3e8767921e5c"))));

    private LegacyModifierPurge() {
    }

    /** 摘掉所有属性上的这 26 个修饰符，返回摘了几条 */
    public static int purgeAttributes(AbstractAttributeMap attributes) {
        int removed = 0;
        for (IAttributeInstance instance : attributes.getAllAttributes()) {
            for (UUID uuid : LEGACY_UUIDS) {
                if (instance.getModifier(uuid) != null) {
                    instance.removeModifier(uuid);
                    removed++;
                }
            }
        }
        return removed;
    }

    /** 摘修饰符；摘到了再把血量夹回上限（2.0.0 的生命加成留下过血量比上限高的） */
    public static int purge(EntityLivingBase living) {
        int removed = purgeAttributes(living.getAttributeMap());
        if (removed > 0 && living.getHealth() > living.getMaxHealth()) {
            living.setHealth(living.getMaxHealth());
        }
        return removed;
    }

    // 玩家登录、换维度、重生和区块里读出来的生物都会走这里；放在高档，别的监听看到的已经是摘干净的
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onJoinWorld(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (entity.world.isRemote || !(entity instanceof EntityLivingBase) || !LegacyWorld.isLegacyWorld()) {
            return;
        }
        purge((EntityLivingBase) entity);
    }
}
