package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.platform.Services;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Better Combat 一次挥砍在同一刻里对每个目标各调一次 {@code Player.attack}，每次之前还清掉目标的受击保护。
 * 范围附伤和溅射先记在这里，刻末每个目标只补一次，直接砍到的不补。没装它时不记账。
 */
public final class CleaveLedger {
    private static final Map<UUID, Cleave> OPEN = new HashMap<>();
    private static Boolean loaded;

    private CleaveLedger() {
    }

    private static final class Cleave {
        final Set<UUID> struck = new HashSet<>();
        final Map<LivingEntity, Echo> echoes = new LinkedHashMap<>();
        float healed;
    }

    private record Echo(float damage, Runnable hit) {
    }

    private static boolean loaded() {
        if (loaded == null) loaded = Services.platform().isModLoaded("bettercombat");
        return loaded;
    }

    static void strike(Player player, UUID target) {
        if (!loaded()) return;
        synchronized (OPEN) {
            OPEN.computeIfAbsent(player.getUUID(), id -> new Cleave()).struck.add(target);
        }
    }

    /** 返回 true 表示已记下，刻末再打。 */
    static boolean defer(LivingEntity attacker, LivingEntity target, float damage, Runnable hit) {
        if (!loaded() || !(attacker instanceof Player) || !WeaponCombatHandler.inVanillaAttack()) return false;
        synchronized (OPEN) {
            Cleave cleave = OPEN.get(attacker.getUUID());
            if (cleave == null) return false;
            Echo echo = cleave.echoes.get(target);
            if (echo == null || echo.damage < damage) cleave.echoes.put(target, new Echo(damage, hit));
            return true;
        }
    }

    /** 这一挥打中的第一个目标。按挥叠的层数只在这时加。 */
    public static boolean first(Player player) {
        if (!loaded()) return true;
        synchronized (OPEN) {
            Cleave cleave = OPEN.get(player.getUUID());
            return cleave == null || cleave.struck.size() <= 1;
        }
    }

    /** 这一挥还能回多少血，几个目标共用 cap。 */
    public static float heal(Player player, float amount, float cap) {
        float whole = Math.min(amount, cap);
        if (!loaded()) return whole;
        synchronized (OPEN) {
            Cleave cleave = OPEN.get(player.getUUID());
            if (cleave == null) return whole;
            float granted = Math.max(0, Math.min(whole, cap - cleave.healed));
            cleave.healed += granted;
            return granted;
        }
    }

    static void settle() {
        if (OPEN.isEmpty()) return;
        Map<UUID, Cleave> closed;
        synchronized (OPEN) {
            closed = new HashMap<>(OPEN);
            OPEN.clear();
        }
        for (Cleave cleave : closed.values()) {
            cleave.echoes.forEach((target, echo) -> {
                if (!cleave.struck.contains(target.getUUID())) echo.hit.run();
            });
        }
    }
}
