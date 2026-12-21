package io.github.tobyrue.btc.mixin;

import io.github.tobyrue.btc.entity.custom.HuggerEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RaiderEntity.class)
public class RaiderEntityMixin {

    @Inject(method = "initGoals", at = @At("TAIL"))
    protected void initGoals(CallbackInfo ci) {
        ((RaiderEntity)(Object)this).targetSelector .add(1, new ActiveTargetGoal<>(((RaiderEntity)(Object)this), HuggerEntity.class, true));
    }
}
