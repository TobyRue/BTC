package io.github.tobyrue.btc.block.entities;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class AcceleratorBlockEntity extends BlockEntity implements BlockEntityTicker<AcceleratorBlockEntity> {
    public int delay = 10;
    private int ticksElapsed = 0;

    public AcceleratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ACCELERATOR_BLOCK_ENTITY, pos, state);
    }

    @Override
    public void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.writeNbt(nbt, registryLookup);
        nbt.putInt("Delay", delay);
        nbt.putInt("TicksElapsed", ticksElapsed);
    }

    @Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.readNbt(nbt, registryLookup);
        if (nbt.contains("Delay")) {
            delay = nbt.getInt("Delay");
        }
        if (nbt.contains("TicksElapsed")) {
            ticksElapsed = nbt.getInt("TicksElapsed");
        }
    }

    @Override
    public void tick(World world, BlockPos pos, BlockState state, AcceleratorBlockEntity blockEntity) {
        int targetDelay = Math.max(1, blockEntity.delay);
        blockEntity.ticksElapsed++;

        if (blockEntity.ticksElapsed < targetDelay) {
            return;
        }

        blockEntity.ticksElapsed = 0;

        if (world.getBlockState(pos.offset(state.get(Properties.FACING))).hasRandomTicks() && world instanceof ServerWorld serverWorld) {
            System.out.println("Tick");
            world.getBlockState(pos.offset(state.get(Properties.FACING))).randomTick(serverWorld, pos.offset(state.get(Properties.FACING)), serverWorld.getRandom());
        }
    }
}