package pers.roinflam.kuvalich.mixin.logic.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.bus.event.MobSpawnEvent;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;

/**
 * 刷怪笼的落点判定。原版是「没有自定义生成规则时 checkSpawnRules 要过，且 checkSpawnObstruction 要过」，
 * Forge 把整句换成先发 PositionCheck、默认结果才照原判定走。带自定义规则时 checkSpawnRules 不调，
 * 所以两处都包：同一只怪只在先到的那处发一次，结果两处共用。
 */
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerPositionCheckMixin {

    @WrapOperation(method = "serverTick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;checkSpawnRules(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/MobSpawnType;)Z"))
    private boolean kuvalich$spawnRules(Mob mob, LevelAccessor level, MobSpawnType type, Operation<Boolean> original,
                                        @Local(argsOnly = true) ServerLevel serverLevel,
                                        @Share("checkedMob") LocalRef<Mob> checkedMob,
                                        @Share("checkResult") LocalRef<MobSpawnEvent.PositionCheck.Result> checkResult) {
        MobSpawnEvent.PositionCheck.Result r = kuvalich$check(mob, serverLevel, checkedMob, checkResult);
        if (r == MobSpawnEvent.PositionCheck.Result.DEFAULT) {
            return original.call(mob, level, type);
        }
        return r == MobSpawnEvent.PositionCheck.Result.SUCCEED;
    }

    @WrapOperation(method = "serverTick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;checkSpawnObstruction(Lnet/minecraft/world/level/LevelReader;)Z"))
    private boolean kuvalich$obstruction(Mob mob, LevelReader level, Operation<Boolean> original,
                                         @Local(argsOnly = true) ServerLevel serverLevel,
                                         @Share("checkedMob") LocalRef<Mob> checkedMob,
                                         @Share("checkResult") LocalRef<MobSpawnEvent.PositionCheck.Result> checkResult) {
        MobSpawnEvent.PositionCheck.Result r = kuvalich$check(mob, serverLevel, checkedMob, checkResult);
        if (r == MobSpawnEvent.PositionCheck.Result.DEFAULT) {
            return original.call(mob, level);
        }
        return r == MobSpawnEvent.PositionCheck.Result.SUCCEED;
    }

    // 共享的局部变量整个 serverTick 只有一份，循环里每次是新的实体，按对象认
    @Unique
    private MobSpawnEvent.PositionCheck.Result kuvalich$check(Mob mob, ServerLevel level, LocalRef<Mob> checkedMob,
                                                              LocalRef<MobSpawnEvent.PositionCheck.Result> checkResult) {
        if (checkedMob.get() != mob) {
            checkedMob.set(mob);
            checkResult.set(InteractEvents.spawnerCheck(mob, level, (BaseSpawner) (Object) this));
        }
        return checkResult.get();
    }
}
