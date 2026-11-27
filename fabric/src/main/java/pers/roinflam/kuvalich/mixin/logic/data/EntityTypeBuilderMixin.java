package pers.roinflam.kuvalich.mixin.logic.data;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.types.Type;
import net.minecraft.Util;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

// build 里查数据修复类型只为在缺的时候打一行 ERROR，返回值直接丢掉；Forge 上看不到这行，
// Fabric 上每个本模组实体都会打一行，跳过只影响日志
@Mixin(EntityType.Builder.class)
public abstract class EntityTypeBuilderMixin {

    private static final Set<String> KUVALICH$OWN = Set.of("kuva_slave", "kuva_master", "kuva_larvling");

    @WrapOperation(method = "build",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/Util;fetchChoiceType(Lcom/mojang/datafixers/DSL$TypeReference;Ljava/lang/String;)Lcom/mojang/datafixers/types/Type;"))
    private Type<?> kuvalich$skipFixerLookup(DSL.TypeReference ref, String name, Operation<Type<?>> original) {
        if (KUVALICH$OWN.contains(name)) {
            return null;
        }
        return original.call(ref, name);
    }
}
