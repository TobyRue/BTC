package io.github.tobyrue.btc.block;

import io.github.tobyrue.btc.block.entities.BonfireBlockEntity;
import io.github.tobyrue.btc.block.entities.ModBlockEntities;
import io.github.tobyrue.btc.block.entities.ModBlockEntityProvider;
import io.github.tobyrue.btc.packets.BonfireSyncPayload;
import io.github.tobyrue.btc.util.BonfirePlayerData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public class BonfireBlock extends Block implements ModBlockEntityProvider<BonfireBlockEntity> {

    private static final VoxelShape COLLISION_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0, 0, 1, 0.1875, 1)
    );

    private static final VoxelShape OUTLINE_SHAPE = VoxelShapes.union(
            VoxelShapes.cuboid(0, 0, 0, 1, 0.1875, 1),
            VoxelShapes.cuboid(0.3125, 0.1875, 0.3125, 0.6875, 0.625, 0.6875)
    );

    public BonfireBlock(Settings settings) {
        super(settings);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return OUTLINE_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return COLLISION_SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient && player instanceof ServerPlayerEntity serverPlayer) {
            BonfirePlayerData data = (BonfirePlayerData) serverPlayer;

            NbtCompound newData = new NbtCompound();
            newData.putLong("pos", pos.asLong());
            newData.putString("dim", world.getRegistryKey().getValue().toString());
            data.btc$setBonfireData(newData);
            BonfireSyncPayload payload = new BonfireSyncPayload(newData);

            ServerPlayNetworking.send(serverPlayer, payload);

            player.sendMessage(Text.translatable("block.btc.bonfire.set_spawn"), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public BlockEntityType<BonfireBlockEntity> getBlockEntityType() {
        return ModBlockEntities.BONFIRE_BLOCK_ENTITY;
    }
}
