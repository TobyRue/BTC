package io.github.tobyrue.btc.block;

import io.github.tobyrue.btc.block.entities.*;
import io.github.tobyrue.btc.entity.custom.TrialCubeEntity;
import io.github.tobyrue.btc.misc.CornerStorage;
import io.github.tobyrue.btc.regestries.ModComponents;
import io.github.tobyrue.btc.wires.IDungeonWire;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

public class MobDetectorBlock extends Block implements IDungeonWire, ModBlockEntityProvider<MobDetectorBlockEntity>, ModTickBlockEntityProvider<MobDetectorBlockEntity>, CornerStorage {

    public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    /*
    * Mirrored is only switched with the last state if for example it is mirrored along North to South while the block has a facing property of north, otherwise it will not change.
    * This is used to detect if the BlockBox needs to be mirrored, this is done by returning a new distance array with the opposite axis it was mirrored on with the same numbers but negative.
     */
    public static final EnumProperty<BlockMirror> MIRRORED = EnumProperty.of("mirrored", BlockMirror.class);
    public static final EnumProperty<DetectorType> TYPE = EnumProperty.of("detector_type", DetectorType.class);

    @Override
    public boolean isEmittingDungeonWirePower(BlockState state, World world, BlockPos pos, Direction face) {
        return state.getBlock() instanceof MobDetectorBlock && state.get(Properties.POWERED);
    }

    public record MobDetectorState(MobDetectorBlockEntity blockEntity) {}

    public enum DetectorType implements StringIdentifiable {
        TRIAL_CUBE("trial_cube") {
            @Override
            public boolean canSee(final Entity entity, final MobDetectorState state) {
                return entity instanceof TrialCubeEntity;
            }
        },
        HOSTILE("hostile") {
            @Override
            public boolean canSee(final Entity entity, final MobDetectorState state) {
                return entity instanceof Monster;
            }
        },
        PASSIVE("passive") {
            @Override
            public boolean canSee(final Entity entity, final MobDetectorState state) {
                return entity instanceof PassiveEntity;
            }
        },
        PLAYER("player") {
            @Override
            public boolean canSee(final Entity entity, final MobDetectorState state) {
                return entity instanceof PlayerEntity;
            }
        },
        TAG("tag") {
            @Override
            public boolean canSee(final Entity entity, final MobDetectorState state) {
                return state.blockEntity().getTag() != null && entity.getType().isIn(TagKey.of(RegistryKeys.ENTITY_TYPE, state.blockEntity().getTag()));
            }
        };
        private final String name;

        DetectorType(String name) {
            this.name = name;
        }

        @Override
        public String asString() {
            return name;
        }

        public abstract boolean canSee(final Entity entity, final MobDetectorState state);
    }

    public MobDetectorBlock(Settings settings) {
        super(settings);
        this.setDefaultState(
                this.stateManager.getDefaultState().with(Properties.POWERED, false).with(FACING, Direction.NORTH).with(MIRRORED, BlockMirror.NONE).with(TYPE, DetectorType.HOSTILE));
    }


    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(Properties.POWERED);
        builder.add(FACING);
        builder.add(MIRRORED);
        builder.add(TYPE);
    }

    @Override
    public BlockEntityType<MobDetectorBlockEntity> getBlockEntityType() {
        return ModBlockEntities.MOB_DETECTOR_BLOCK_ENTITY;
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        boolean isWrenchSelector = stack.getItem() instanceof io.github.tobyrue.btc.item.WrenchItem
                && stack.get(ModComponents.WRENCH_TYPE) == io.github.tobyrue.btc.enums.WrenchType.SELECTOR;

        if (!isWrenchSelector || player.isSneaking()) {
            return ItemActionResult.FAIL;
        }

        var corner1 = stack.get(ModComponents.CORNER_1_POSITION_COMPONENT);
        var corner2 = stack.get(ModComponents.CORNER_2_POSITION_COMPONENT);

        if (corner1 == null || corner2 == null) {
            return ItemActionResult.FAIL;
        }

        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof MobDetectorBlockEntity detector) {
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
    public boolean hasComparatorOutput(BlockState state) {
        return true;
    }

    @Override
    public int getComparatorOutput(BlockState state, World world, BlockPos pos) {
        return state.get(Properties.POWERED) ? 15 : 0;
    }

    @Override
    public BlockBox getBox(ItemStack stack, BlockPos blockPos, BlockState state, World world) {
        BlockEntity be = world.getBlockEntity(blockPos);
        if (be instanceof MobDetectorBlockEntity detector) {
            return detector.getBox(stack, blockPos, state, world);
        }
        return null;
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.with(MIRRORED, mirror);
    }
}
