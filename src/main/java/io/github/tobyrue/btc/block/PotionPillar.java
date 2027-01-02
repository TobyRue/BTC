package io.github.tobyrue.btc.block;

import io.github.tobyrue.btc.block.entities.*;
import io.github.tobyrue.btc.item.SelectorItem;
import io.github.tobyrue.btc.misc.CornerStorage;
import io.github.tobyrue.btc.regestries.ModComponents;
import io.github.tobyrue.btc.wires.IDungeonWire;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.EntityEffectParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

public class PotionPillar extends Block implements ModBlockEntityProvider<PotionPillarBlockEntity>, ModTickBlockEntityProvider<PotionPillarBlockEntity>, CornerStorage, Waterloggable {
    public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    public static final EnumProperty<Direction.Axis> AXIS = Properties.AXIS;
    /*
     * Mirrored is only switched with the last state if for example it is mirrored along North to South while the block has a facing property of north, otherwise it will not change.
     * This is used to detect if the BlockBox needs to be mirrored, this is done by returning a new distance array with the opposite axis it was mirrored on with the same numbers but negative.
     */
    public static final EnumProperty<BlockMirror> MIRRORED = EnumProperty.of("mirrored", BlockMirror.class);

    private static final VoxelShape COLUMN_UP_DOWN = VoxelShapes.union(
            VoxelShapes.cuboid(0.25, 0, 0.25, 0.75, 1, 0.75)
    );
    private static final VoxelShape COLUMN_NORTH_SOUTH =  VoxelShapes.union(
            VoxelShapes.cuboid(0.25, 0.25, 0, 0.75, 0.75, 1)
    );
    private static final VoxelShape COLUMN_EAST_WEST = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0.25, 0.25, 1, 0.75, 0.75)
    );

    public PotionPillar(Settings settings) {
        super(settings);
        this.setDefaultState(this.stateManager.getDefaultState()
                .with(FACING, Direction.NORTH)
                .with(MIRRORED, BlockMirror.NONE).with(AXIS, Direction.Axis.Y)
                .with(Properties.WATERLOGGED, false));
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        Direction direction = ctx.getSide();
        BlockPos blockPos = ctx.getBlockPos();
        FluidState fluidState = ctx.getWorld().getFluidState(blockPos);

        return this.getDefaultState()
                .with(AXIS, direction.getAxis())
                .with(FACING, Direction.NORTH)
                .with(MIRRORED, BlockMirror.NONE)
                .with(Properties.WATERLOGGED, fluidState.getFluid() == Fluids.WATER);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        builder.add(MIRRORED);
        builder.add(AXIS);
        builder.add(Properties.WATERLOGGED);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (world.getBlockEntity(pos) instanceof PotionPillarBlockEntity be) {
            be.assignRandomRune(world);
        }
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState, WorldAccess world, BlockPos pos, BlockPos neighborPos) {

        FluidState currentFluidState = world.getFluidState(pos);
        FluidState currentFluidStateUp = world.getFluidState(pos.up());
        boolean isWaterlogged = state.get(Properties.WATERLOGGED);

        if (!isWaterlogged && ((currentFluidState.getFluid() == Fluids.WATER || currentFluidState.getFluid() == Fluids.FLOWING_WATER) || (currentFluidStateUp.getFluid() == Fluids.WATER || currentFluidStateUp.getFluid() == Fluids.FLOWING_WATER))) {
            state = state.with(Properties.WATERLOGGED, true);
            world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        } else if (isWaterlogged) {
            world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        }

        return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        BlockEntity be = world.getBlockEntity(pos);

        boolean isWrenchSelector = stack.getItem() instanceof io.github.tobyrue.btc.item.WrenchItem
                && stack.get(ModComponents.WRENCH_TYPE) == io.github.tobyrue.btc.enums.WrenchType.SELECTOR;

        if (!isWrenchSelector || player.isSneaking()) {
            if (be instanceof PotionPillarBlockEntity detector) {
                return detector.onUseWithItem(stack, state, world, pos, player, hand, hit);
            }
            return ItemActionResult.FAIL;
        }

        var corner1 = stack.get(ModComponents.CORNER_1_POSITION_COMPONENT);
        var corner2 = stack.get(ModComponents.CORNER_2_POSITION_COMPONENT);

        if (corner1 == null || corner2 == null) {
            return ItemActionResult.FAIL;
        }

        if (be instanceof PotionPillarBlockEntity detector) {
            var b1 = new BlockPos(corner1.x(), corner1.y(), corner1.z());
            var b2 = new BlockPos(corner2.x(), corner2.y(), corner2.z());
            detector.setDetectionBox(b1, b2);
            detector.markDirty();
            player.sendMessage(
                    Text.translatable("item.btc.wrench.selector.set_box", b1.toShortString(), b2.toShortString(), pos.toShortString()),
                    true
            );
            return ItemActionResult.SUCCESS;
        }
        return ItemActionResult.FAIL;
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        switch (state.get(AXIS)) {
            case X -> {
                return COLUMN_EAST_WEST;
            }
            case Y -> {
                return COLUMN_UP_DOWN;
            }
            case Z -> {
                return COLUMN_NORTH_SOUTH;
            }
        }
        return super.getOutlineShape(state, world, pos, context);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        switch (state.get(AXIS)) {
            case X -> {
                return COLUMN_EAST_WEST;
            }
            case Y -> {
                return COLUMN_UP_DOWN;
            }
            case Z -> {
                return COLUMN_NORTH_SOUTH;
            }
        }
        return super.getCollisionShape(state, world, pos, context);
    }

    @Override
    public VoxelShape getRaycastShape(BlockState state, BlockView world, BlockPos pos) {
        switch (state.get(AXIS)) {
            case X -> {
                return COLUMN_EAST_WEST;
            }
            case Y -> {
                return COLUMN_UP_DOWN;
            }
            case Z -> {
                return COLUMN_NORTH_SOUTH;
            }
        }
        return super.getRaycastShape(state, world, pos);
    }

    @Override
    public BlockEntityType<PotionPillarBlockEntity> getBlockEntityType() {
        return ModBlockEntities.POTION_PILLAR_BLOCK_ENTITY;
    }

    @Override
    public BlockBox getBox(ItemStack stack, BlockPos blockPos, BlockState state, World world) {
        BlockEntity be = world.getBlockEntity(blockPos);
        if (be instanceof PotionPillarBlockEntity detector) {
            return detector.getBox(stack, blockPos, state, world);
        }
        return null;
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING))).with(AXIS, switch (state.get(AXIS)) {
            case X -> switch (rotation) {
                case NONE, CLOCKWISE_180 -> state.get(AXIS);
                case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> Direction.Axis.Z;
            };
            case Y -> switch (rotation) {
                case NONE, CLOCKWISE_180, CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.get(AXIS);
            };
            case Z -> switch (rotation) {
                case NONE, CLOCKWISE_180 -> state.get(AXIS);
                case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> Direction.Axis.X;
            };
        });
    }
    @Override
    protected FluidState getFluidState(BlockState state) {
        if (state.get(Properties.WATERLOGGED)) {
            return Fluids.WATER.getStill(false);
        }
        return super.getFluidState(state);
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.with(MIRRORED, mirror);
    }

    public static class AncientPotionPillar extends PotionPillar implements ModBlockEntityProvider<PotionPillarBlockEntity>, Waterloggable  {

        @Override
        public BlockEntityType<PotionPillarBlockEntity> getBlockEntityType() {
            return ModBlockEntities.ANCIENT_POTION_PILLAR_BLOCK_ENTITY;
        }

        public AncientPotionPillar(Settings settings) {
            super(settings);
            this.setDefaultState(this.stateManager.getDefaultState()
                    .with(FACING, Direction.NORTH)
                    .with(MIRRORED, BlockMirror.NONE).with(AXIS, Direction.Axis.Y)
                    .with(Properties.WATERLOGGED, false));
        }

        @Nullable
        @Override
        public BlockState getPlacementState(ItemPlacementContext ctx) {
            Direction direction = ctx.getSide();
            BlockPos blockPos = ctx.getBlockPos();
            FluidState fluidState = ctx.getWorld().getFluidState(blockPos);

            return this.getDefaultState()
                    .with(AXIS, direction.getAxis())
                    .with(FACING, Direction.NORTH)
                    .with(MIRRORED, BlockMirror.NONE)
                    .with(Properties.WATERLOGGED, fluidState.getFluid() == Fluids.WATER);
        }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            builder.add(FACING);
            builder.add(MIRRORED);
            builder.add(AXIS);
            builder.add(Properties.WATERLOGGED);
        }
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        int i;
        double d2;
        double e2;
        double f2;
        if (world.getBlockEntity(pos) instanceof PotionPillarBlockEntity blockEntity && !blockEntity.isPowered()) {
            var box = blockEntity.getBox(pos);
            double boxVolume = box.getLengthX() * box.getLengthY() * box.getLengthZ();
            int count = (int) Math.min(64, Math.ceil(boxVolume * 0.015));
            for (i = 0; i < count; ++i) {
                d2 = box.minX + random.nextDouble() * box.getLengthX();
                e2 = box.minY + random.nextDouble() * box.getLengthY();
                f2 = box.minZ + random.nextDouble() * box.getLengthZ();
                world.addParticle(
                        EntityEffectParticleEffect.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | blockEntity.getColor()),
                        d2, e2, f2,
                        random.nextDouble() - 0.5, 0.0, random.nextDouble() - 0.5
                );
            }
        }
        super.randomDisplayTick(state, world, pos, random);
    }

}
