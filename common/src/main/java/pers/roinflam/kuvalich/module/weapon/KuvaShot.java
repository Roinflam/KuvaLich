package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.utils.KuvaIds;

/** 只在服务器保留发射时的武器，延时命中不借用换手后的面板。 */
public interface KuvaShot {
    TagKey<DamageType> BULLETS = TagKey.create(Registries.DAMAGE_TYPE, KuvaIds.of("tacz", "bullets"));

    ItemStack kuvalich$weapon();

    static ItemStack weapon(Entity entity) {
        return entity instanceof KuvaShot shot ? shot.kuvalich$weapon() : ItemStack.EMPTY;
    }

    // TaCZ 对部分目标把直接伤害来源换成射手。此时仍有子弹标签。
    static boolean fromPlayer(DamageSource source) {
        return source.getEntity() instanceof ServerPlayer && (source.getDirectEntity() instanceof KuvaShot
                || source.is(BULLETS) || source instanceof FollowUp);
    }

    // 词条按普攻判定，只记录掉落归属，受击冷却不按分裂弹的规则算。
    final class FollowUp extends DamageSource {
        FollowUp(DamageSource attack) {
            super(attack.typeHolder(), attack.getDirectEntity(), attack.getEntity());
        }
    }

    final class Hit extends DamageSource {
        private final boolean secondary;

        public Hit(DamageSource source, boolean secondary) {
            super(source.typeHolder(), source.getDirectEntity(), source.getEntity());
            this.secondary = secondary;
        }

        public boolean secondary() {
            return secondary;
        }

        // 每枚副弹和每束传导各自计数，不改目标的全局受击计时。
        @Override
        public boolean is(TagKey<DamageType> tag) {
            return tag == DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
        }
    }
}
