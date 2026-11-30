package pers.roinflam.kuvalich.mc112test.selftest;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;

import java.util.UUID;

/** 假玩家和运行器兜底的几件事，全部应当通过 */
@GameTestHolder("kuvalich")
@PrefixGameTestTemplate(false)
public final class PlayerSelfTests {
    static final String PLAYERS = "mc112test_players";
    static final String ENTITIES = "mc112test_entities";

    private PlayerSelfTests() {
    }

    /** 数某个玩家收到的 PlayerTickEvent */
    public static final class TickCounter {
        private final EntityPlayer player;
        int start;
        int end;

        TickCounter(EntityPlayer player) {
            this.player = player;
            MinecraftForge.EVENT_BUS.register(this);
        }

        @SubscribeEvent
        public void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.player == player) {
                if (event.phase == TickEvent.Phase.START) {
                    start++;
                } else {
                    end++;
                }
            }
        }

        void close() {
            MinecraftForge.EVENT_BUS.unregister(this);
        }
    }

    /** 默认和 1.20.1 一样不跑玩家 tick；能上药水不崩 */
    @GameTest(template = "empty", batch = PLAYERS, timeoutTicks = 40)
    public static void mockPlayerDoesNotTick(GameTestHelper h) {
        EntityPlayer p = h.makeMockPlayer();
        h.assertTrue(p.isCreative() && !p.isSpectator(), "makeMockPlayer 应当是创造、非旁观");
        h.assertTrue(!h.makeMockSurvivalPlayer().isCreative(), "makeMockSurvivalPlayer 不该是创造");
        p.addPotionEffect(new PotionEffect(MobEffects.SPEED, 200, 1));
        h.assertTrue(p.isPotionActive(MobEffects.SPEED), "假玩家上不了药水");
        MockPlayers.setSwingTicks(p, 3);
        TickCounter counter = new TickCounter(p);
        h.runAfterDelay(5, () -> {
            counter.close();
            h.assertTrue(counter.start == 0 && counter.end == 0, "默认不该发 PlayerTickEvent，实际 " + counter.start + "/" + counter.end);
            h.assertTrue(MockPlayers.swingTicks(p) == 3, "默认攻击冷却不该涨，实际 " + MockPlayers.swingTicks(p));
            h.succeed();
        });
    }

    /** 开了 tickHooks 每 tick 发一对 PlayerTickEvent、冷却加一；钉住后不再涨 */
    @GameTest(template = "empty", batch = PLAYERS, timeoutTicks = 40)
    public static void mockPlayerTickHooks(GameTestHelper h) {
        EntityPlayer p = h.makeMockPlayer();
        MockPlayers.setSwingTicks(p, 0);
        MockPlayers.tickHooks(h, p);
        TickCounter counter = new TickCounter(p);
        h.runAfterDelay(5, () -> {
            h.assertTrue(counter.start == 5 && counter.end == 5, "5 tick 应当各发 5 次，实际 " + counter.start + "/" + counter.end);
            h.assertTrue(MockPlayers.swingTicks(p) == 5, "冷却应当涨到 5，实际 " + MockPlayers.swingTicks(p));
            MockPlayers.fixSwingTicks(p, 2);
        });
        h.runAfterDelay(9, () -> {
            counter.close();
            h.assertTrue(MockPlayers.swingTicks(p) == 2, "钉住后冷却应当停在 2，实际 " + MockPlayers.swingTicks(p));
            h.succeed();
        });
    }

    /** joinServer 的玩家在玩家列表和世界里、过了登录后 60 tick 的无敌时间会受伤，leaveServer 后都没了 */
    @GameTest(template = "empty", batch = PLAYERS, timeoutTicks = 100)
    public static void joinedPlayerIsReal(GameTestHelper h) {
        EntityPlayerMP p = MockPlayers.joinServer(h.getLevel(), new GameProfile(UUID.randomUUID(), "mc112test_join"));
        Vec3d at = h.absoluteVec(new Vec3d(2.5D, 1.0D, 2.5D));
        p.connection.setPlayerLocation(at.x, at.y, at.z, 0.0F, 0.0F);
        p.setGameType(GameType.SURVIVAL);
        try {
            h.assertTrue(h.getLevel().getMinecraftServer().getPlayerList().getPlayers().contains(p), "不在玩家列表里");
            h.assertTrue(h.getLevel().playerEntities.contains(p), "不在世界里");
        } catch (RuntimeException e) {
            MockPlayers.leaveServer(p);
            throw e;
        }
        h.runAfterDelay(61, () -> {
            try {
                h.assertTrue(!p.isDead, "过了 61 tick 玩家不该没了");
                float before = p.getHealth();
                p.attackEntityFrom(DamageSource.GENERIC, 4.0F);
                h.assertTrue(p.getHealth() < before, "真玩家应当会受伤，血量 " + before + " → " + p.getHealth());
            } finally {
                MockPlayers.leaveServer(p);
            }
            h.assertTrue(!h.getLevel().getMinecraftServer().getPlayerList().getPlayers().contains(p), "leaveServer 后还在玩家列表里");
            h.assertTrue(!h.getLevel().playerEntities.contains(p), "leaveServer 后还在世界里");
            h.succeed();
        });
    }

    /** 世界里没有玩家时实体照样一直更新（原版过 300 tick 就停） */
    @GameTest(template = "empty", batch = ENTITIES, timeoutTicks = 420)
    public static void entitiesKeepUpdatingWithoutPlayers(GameTestHelper h) {
        h.assertTrue(h.getLevel().playerEntities.isEmpty(), "这一组跑的时候世界里不该有玩家");
        EntityPig pig = h.spawn(EntityPig.class, new Vec3d(2.5D, 1.0D, 2.5D));
        pig.setNoAI(true);
        int born = pig.ticksExisted;
        h.runAfterDelay(400, () -> {
            int lived = pig.ticksExisted - born;
            h.assertTrue(lived >= 395, "400 tick 里猪只更新了 " + lived + " 次");
            h.succeed();
        });
    }
}
