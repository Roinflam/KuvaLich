package pers.roinflam.kuvalich.network.packet;

import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.platform.KuvaNet;
import pers.roinflam.kuvalich.nemesis.AllyRoster;
import pers.roinflam.kuvalich.nemesis.LichArchiveService;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.PlayerFeedback;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 档案里对盟友名册的操作（客户端 → 服务器）：设为出战、遣散，带名册里的代数。
 *
 * <p>只能动发送者自己的名册，代数不在名册里就不做事。遣散的二次确认在客户端做，服务端收到就遣散。
 * 每人每秒最多收 {@link #MAX_PER_SECOND} 个，多出来的直接丢掉；名册真改了才回一份新的档案，界面跟着刷新。</p>
 */
public class AllyCommandPacket {

    public static final int SET_ACTIVE = 0;
    public static final int RELEASE = 1;

    public static final int MAX_PER_SECOND = 5;
    private static final long WINDOW_MS = 1000L;
    private static final int PRUNE_SIZE = 256;

    /** 玩家 → {窗口开始的时刻, 窗口里收了几个}。只在服务端主线程读写 */
    private static final Map<UUID, long[]> WINDOWS = new HashMap<>();
    private static int archivesSent;

    public enum Result {
        OK,
        UNCHANGED,
        RATE_LIMITED,
        NOT_IN_ROSTER,
        BAD_ACTION
    }

    private final int action;
    private final int generation;

    public AllyCommandPacket(int action, int generation) {
        this.action = action;
        this.generation = generation;
    }

    public static void encode(AllyCommandPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.action);
        buf.writeVarInt(Math.max(0, msg.generation));
    }

    public static AllyCommandPacket decode(FriendlyByteBuf buf) {
        return new AllyCommandPacket(buf.readByte(), buf.readVarInt());
    }

    public static void handle(AllyCommandPacket msg, EntityPlayerMP sender) {
        if (sender != null) {
            receive(sender, msg.action, msg.generation, System.nanoTime() / 1_000_000L);
        }
    }

    /** 限频之后执行，名册真改了才回一份档案 */
    public static Result receive(EntityPlayerMP player, int action, int generation, long nowMs) {
        if (!allow(player.getUniqueID(), nowMs)) {
            return Result.RATE_LIMITED;
        }
        Result r = apply(player, action, generation);
        // 档案请求包有自己的 500 ms 限频，这里不改状态也回档案的话，乱填代数就能绕开它逼服务端每秒组好几份
        if (r == Result.OK) {
            archivesSent++;
            LichArchiveService.handleRequest(player);
        }
        return r;
    }

    public static Result apply(EntityPlayerMP player, int action, int generation) {
        if (action != SET_ACTIVE && action != RELEASE) {
            return Result.BAD_ACTION;
        }
        NBTTagCompound entry = find(player, generation);
        if (entry == null) {
            return Result.NOT_IN_ROSTER;
        }
        String name = entry.getString(AllyRoster.NAME);
        if (action == RELEASE) {
            if (!AllyRoster.release(player, generation)) {
                return Result.NOT_IN_ROSTER;
            }
            player.sendStatusMessage(Component.translatable("message.kuvalich.ally.released", PlayerFeedback.allyName(name)).toVanilla(), true);
            return Result.OK;
        }
        if (PlayerLedger.getActiveAlly(player) == generation) {
            return Result.UNCHANGED;
        }
        PlayerLedger.setActiveAlly(player, generation);
        player.sendStatusMessage(Component.translatable("message.kuvalich.ally.active", PlayerFeedback.allyName(name)).toVanilla(), true);
        return Result.OK;
    }

    private static NBTTagCompound find(EntityPlayerMP player, int generation) {
        if (generation < 0) {
            return null;
        }
        for (NBTTagCompound a : PlayerLedger.getAllies(player)) {
            if (a.getInteger(AllyRoster.GENERATION) == generation) {
                return a;
            }
        }
        return null;
    }

    static boolean allow(UUID id, long now) {
        if (WINDOWS.size() > PRUNE_SIZE) {
            WINDOWS.values().removeIf(w -> now - w[0] >= WINDOW_MS);
        }
        long[] w = WINDOWS.get(id);
        if (w == null || now - w[0] >= WINDOW_MS || now < w[0]) {
            WINDOWS.put(id, new long[]{now, 1});
            return true;
        }
        if (w[1] >= MAX_PER_SECOND) {
            return false;
        }
        w[1]++;
        return true;
    }

    /** 测试用：清掉限频记录 */
    public static void resetRateLimit() {
        WINDOWS.clear();
    }

    /** 测试用：回过几次档案 */
    public static int archivesSentForTest() {
        return archivesSent;
    }

    public static void send(int action, int generation) {
        if (KuvaNet.ready()) {
            KuvaNet.toServer(new AllyCommandPacket(action, generation));
        }
    }
}
