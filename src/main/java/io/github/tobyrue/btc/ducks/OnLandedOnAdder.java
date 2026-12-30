package io.github.tobyrue.btc.ducks;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public interface OnLandedOnAdder {
    void onLandedOn(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance);

    void onEntityLandAt(World world, BlockState state, BlockPos pos, Entity entity);
}
