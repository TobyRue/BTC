package io.github.tobyrue.btc.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

public class GloomVeinBlock extends MultifaceGrowthBlock implements Waterloggable {
    public static final MapCodec<GloomVeinBlock> CODEC = createCodec(GloomVeinBlock::new);
    private static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;

    private final LichenGrower noOpGrower = new LichenGrower(new LichenGrower.GrowChecker() {
        @Override
        public @Nullable BlockState getStateWithDirection(BlockState state, BlockView world, BlockPos pos, Direction direction) {
            return null;
        }

        @Override
        public boolean canGrow(BlockView world, BlockPos pos, LichenGrower.GrowPos growPos) {
            return false;
        }

        @Override
        public boolean canGrow(BlockState state) {
            return false;
        }

        @Override
        public boolean canGrow(BlockState state, Direction direction) {
            return false;
        }
    });

    public GloomVeinBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.getDefaultState().with(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends MultifaceGrowthBlock> getCodec() {
        return CODEC;
    }

    @Override
    public LichenGrower getGrower() {
        return this.noOpGrower;
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (state.get(WATERLOGGED)) {
            world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        }

        return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(WATERLOGGED);
    }

    @Override
    protected boolean canReplace(BlockState state, ItemPlacementContext context) {
        return !context.getStack().isOf(Item.fromBlock(ModBlocks.GLOOM_VEIN)) || super.canReplace(state, context);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.get(WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state);
    }
}