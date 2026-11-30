package pers.roinflam.kuvalich.mc112test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.FMLCommonHandler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 测试用的玩家。两种：
 * <ul>
 *   <li>{@link GameTestHelper#makeMockPlayer()} 造的 {@link MockPlayer}：不进世界、没有网络连接、不会受伤；</li>
 *   <li>{@link #joinServer} 造的真 {@link EntityPlayerMP}：挂一条空的内存连接走完整的登录，进世界、能受伤、能收包
 *   （包写进内存通道就丢掉，本模组的自定义包找不到 FML 的分发器，直接不发）。</li>
 * </ul>
 * 两种默认都<b>不跑玩家 tick</b>，和 1.20.1 一样（1.20.1 的测试连接不在服务器的连接表里，{@code doTick} 从来不调），
 * 所以 {@code PlayerTickEvent} 不发、攻击冷却不涨。要它们像真玩家那样每 tick 发 {@code PlayerTickEvent}、
 * 攻击冷却每 tick 加一，调 {@link #tickHooks}；到用例结束自动停。
 */
public final class MockPlayers {
    private static final Map<EntityPlayer, Ticked> TICKED = new IdentityHashMap<>();
    private static final Map<EntityPlayerMP, EmbeddedChannel> JOINED = new IdentityHashMap<>();
    private static Field swingField;

    private MockPlayers() {
    }

    /**
     * 只把药水的加、改、去回调换成生物那一份（标记刷新 + 套 / 撤属性修饰符），
     * 不走 {@code EntityPlayerMP} 的发包：连接是 null，发包会空指针
     */
    public static final class MockPlayer extends FakePlayer {
        private final boolean creative;

        MockPlayer(WorldServer world, GameProfile profile, boolean creative) {
            super(world, profile);
            this.creative = creative;
        }

        @Override
        public boolean isCreative() {
            return creative;
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        protected void onNewPotionEffect(PotionEffect effect) {
            markPotionsDirty();
            if (!world.isRemote) {
                effect.getPotion().applyAttributesModifiersToEntity(this, getAttributeMap(), effect.getAmplifier());
            }
        }

        @Override
        protected void onChangedPotionEffect(PotionEffect effect, boolean reapply) {
            markPotionsDirty();
            if (reapply && !world.isRemote) {
                Potion potion = effect.getPotion();
                potion.removeAttributesModifiersFromEntity(this, getAttributeMap(), effect.getAmplifier());
                potion.applyAttributesModifiersToEntity(this, getAttributeMap(), effect.getAmplifier());
            }
        }

        @Override
        protected void onFinishedPotionEffect(PotionEffect effect) {
            markPotionsDirty();
            if (!world.isRemote) {
                effect.getPotion().removeAttributesModifiersFromEntity(this, getAttributeMap(), effect.getAmplifier());
            }
        }
    }

    private static final class Ticked {
        final GameTestInfo owner;
        int fixedSwingTicks = -1;

        Ticked(GameTestInfo owner) {
            this.owner = owner;
        }
    }

    static MockPlayer create(GameTestInfo info, boolean creative) {
        MockPlayer p = new MockPlayer(info.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-player"), creative);
        // 1.20.1 放在 (0, 0, 0)；这里放到本条用例的场地中心，免得和别的场地的东西算距离
        int[] size = info.getStructureSize();
        Vec3d at = new GameTestHelper(info).absoluteVec(new Vec3d(size[0] / 2.0D, 1.0D, size[2] / 2.0D));
        p.setPosition(at.x, at.y, at.z);
        return p;
    }

    /**
     * 让这个玩家从下一 tick 起每 tick 发 {@code PlayerTickEvent} 的 START / END，并把攻击冷却计数加一，
     * 直到这条用例结束。只发事件，不跑 {@code onUpdate} 本身（不回血、不饿、不推进药水计时）
     */
    public static void tickHooks(GameTestHelper h, EntityPlayer player) {
        TICKED.put(player, new Ticked(h.info()));
    }

    public static void stopTickHooks(EntityPlayer player) {
        TICKED.remove(player);
    }

    /**
     * 开着 {@link #tickHooks} 时把攻击冷却计数钉在这个值，不再每 tick 加一；传 -1 恢复。
     * 有的逻辑读的是上一 tick 在 {@code PlayerTickEvent} 里记下的蓄力，只在出手前一刻 {@link #setSwingTicks} 骗不过它
     */
    public static void fixSwingTicks(EntityPlayer player, int ticks) {
        Ticked t = TICKED.get(player);
        if (t == null) {
            throw new IllegalStateException("没开 tickHooks 的玩家不用钉蓄力，直接 setSwingTicks");
        }
        t.fixedSwingTicks = ticks;
    }

    /** 攻击冷却计数（{@code ticksSinceLastSwing}）。冷却满之后再大也是满蓄力，0 是刚出过手 */
    public static void setSwingTicks(EntityLivingBase e, int ticks) {
        try {
            swing().setInt(e, ticks);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static int swingTicks(EntityLivingBase e) {
        try {
            return swing().getInt(e);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** 蓄满。100 比任何武器的冷却都长 */
    public static void readySwing(EntityLivingBase e) {
        setSwingTicks(e, 100);
    }

    private static Field swing() {
        if (swingField == null) {
            Field f;
            try {
                f = EntityLivingBase.class.getDeclaredField("ticksSinceLastSwing");
            } catch (NoSuchFieldException e) {
                try {
                    f = EntityLivingBase.class.getDeclaredField("field_184617_aD");
                } catch (NoSuchFieldException e2) {
                    throw new IllegalStateException("找不到攻击冷却字段", e2);
                }
            }
            f.setAccessible(true);
            swingField = f;
        }
        return swingField;
    }

    /**
     * 造一个走完登录流程的真玩家：读存档里的玩家数据、进世界、发登录事件。游戏模式取世界的默认（测试世界是创造），
     * 要生存自己 {@code setGameType}。用完调 {@link #leaveServer}，不然会一直留在玩家列表里
     */
    public static EntityPlayerMP joinServer(WorldServer world, GameProfile profile) {
        MinecraftServer server = world.getMinecraftServer();
        EntityPlayerMP player = new EntityPlayerMP(server, world, profile, new PlayerInteractionManager(world));
        NetworkManager manager = new NetworkManager(EnumPacketDirection.SERVERBOUND);
        // 通道一建好就触发 channelActive，NetworkManager 在那里记下通道，之后的发包才不会空指针
        EmbeddedChannel channel = new EmbeddedChannel(manager);
        JOINED.put(player, channel);
        server.getPlayerList().initializeConnectionToPlayer(manager, player, new NetHandlerPlayServer(server, manager, player));
        return player;
    }

    public static void leaveServer(EntityPlayerMP player) {
        TICKED.remove(player);
        MinecraftServer server = player.getServer();
        if (server != null && server.getPlayerList().getPlayers().contains(player)) {
            server.getPlayerList().playerLoggedOut(player);
        }
        EmbeddedChannel channel = JOINED.remove(player);
        if (channel != null) {
            channel.releaseOutbound();
            channel.close();
        }
    }

    static void preTick() {
        Iterator<Map.Entry<EntityPlayer, Ticked>> it = TICKED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EntityPlayer, Ticked> e = it.next();
            if (e.getValue().owner.isDone()) {
                it.remove();
                continue;
            }
            EntityPlayer p = e.getKey();
            int fixed = e.getValue().fixedSwingTicks;
            // 真玩家在 EntityLivingBase.onUpdate 里每 tick 加一
            setSwingTicks(p, fixed >= 0 ? fixed : swingTicks(p) + 1);
            FMLCommonHandler.instance().onPlayerPreTick(p);
        }
    }

    static void postTick() {
        for (Map.Entry<EntityPlayer, Ticked> e : new ArrayList<>(TICKED.entrySet())) {
            if (!e.getValue().owner.isDone()) {
                FMLCommonHandler.instance().onPlayerPostTick(e.getKey());
            }
        }
        // 内存通道里攒下的出站包没人读，每 tick 清掉，不然一个玩家光区块包就能攒几十 MB
        for (EmbeddedChannel c : JOINED.values()) {
            c.releaseOutbound();
        }
    }
}
