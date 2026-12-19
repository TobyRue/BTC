package io.github.tobyrue.btc.mixin;

import io.github.tobyrue.btc.ducks.RandomFunctionRunnerAccess;
import net.minecraft.block.BlockState;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DecoratedPotBlock.class)
public class DecoratedPotBlockMixin {
    @Inject(method = "onBreak", at = @At("HEAD"))
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player, CallbackInfoReturnable<BlockState> cir) {
        if (world instanceof ServerWorld serverWorld && world.getBlockEntity(pos) instanceof DecoratedPotBlockEntity blockEntity && blockEntity instanceof RandomFunctionRunnerAccess runnerAccess) {
            if (!runnerAccess.getBtc$functions().isEmpty()) {
                if (serverWorld.getRandom().nextFloat() < runnerAccess.getBtc$chanceToRun()) {
                    runnerAccess.btc$runRandomFunction(serverWorld);
                }
            }
        }
    }
}
