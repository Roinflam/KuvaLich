package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import javax.annotation.Nonnull;

public final class Entities {

    private Entities() {
    }

    // 1.20.1 的 isRemoved()：死了、被移走、区块卸载、换维度都算。1.12.2 后两种不置 isDead，
    // 只能看实体还在不在世界里；还没加进世界的新实体在这里也算已移除，别拿它判刚 new 出来的实体。
    public static boolean isRemoved(@Nonnull Entity entity) {
        return entity.isDead || !entity.isAddedToWorld();
    }

    // 1.20.1 的 Player.giveExperiencePoints：负数时进度扣到负就降一级、从上一级里接着扣。
    // 1.12.2 的 addExperience 传负数只把进度扣成负数，不降级。
    public static void giveExperiencePoints(@Nonnull EntityPlayer player, int amount) {
        if (amount >= 0) {
            player.addExperience(amount);
            return;
        }
        player.addScore(amount);
        player.experience += (float) amount / (float) player.xpBarCap();
        player.experienceTotal = Math.max(0, player.experienceTotal + amount);
        while (player.experience < 0.0F) {
            float owed = player.experience * (float) player.xpBarCap();
            if (player.experienceLevel > 0) {
                player.addExperienceLevel(-1);
                player.experience = 1.0F + owed / (float) player.xpBarCap();
            } else {
                player.addExperienceLevel(-1);
                player.experience = 0.0F;
            }
        }
    }
}
