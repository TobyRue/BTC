package io.github.tobyrue.btc.block;

import io.github.tobyrue.btc.ducks.OnLandedOnAdder;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.SlimeBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;

public class SlimeLayerBlock extends SlimeBlock implements OnLandedOnAdder {

    private static final VoxelShape LAYER_SHAPE = Block.createCuboidShape(0.0, 0.0, 0.0, 16.0, 2.0, 16.0);

    public SlimeLayerBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return LAYER_SHAPE;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return LAYER_SHAPE;
    }

    public boolean canPlace(BlockState state, WorldView world, BlockPos pos) {
        BlockPos blockPos = pos.down();
        BlockState floorState = world.getBlockState(blockPos);
        return this.canRunOnTop(world, blockPos, floorState);
    }

    private boolean canRunOnTop(BlockView world, BlockPos pos, BlockState floor) {
        return floor.isSideSolidFullSquare(world, pos, Direction.UP) || floor.isOf(Blocks.HOPPER);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return canPlace(state, world, pos);
    }

//    @Override
//    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
//        Vec3d vel = entity.getVelocity();
//        double layerTopY = pos.getY() + (2.0 / 16.0);
//
//        System.out.println("[SlimeLayer] onEntityCollision"
//                + " side=" + (world.isClient() ? "CLIENT" : "SERVER")
//                + " entity=" + entity.getName().getString()
//                + " y=" + entity.getY()
//                + " topY=" + layerTopY
//                + " velY=" + vel.y
//                + " fallDist=" + entity.fallDistance
//                + " onGround=" + entity.isOnGround()
//                + " bypass=" + entity.bypassesLandingEffects());
//
//        if (!world.isClient() && !entity.bypassesLandingEffects()) {
//            boolean nearOrBelowTop = entity.getY() <= layerTopY + 0.06;
//            boolean fallingOrJustLanded = vel.y < -0.02 || (entity.isOnGround() && entity.fallDistance > 0.25f);
//
//            if (nearOrBelowTop && fallingOrJustLanded) {
//                double multiplier = (entity instanceof LivingEntity) ? 1.0 : 0.8;
//                double impactSpeed = Math.max(Math.abs(vel.y), entity.fallDistance * 0.08);
//                double bounceY = Math.max(impactSpeed * multiplier, 0.42);
//
//                entity.setVelocity(vel.x, -vel.y * multiplier, vel.z);
//                entity.velocityDirty = true;
//                entity.fallDistance = 0.0f;
//                entity.setOnGround(false);
//
//                System.out.println("[SlimeLayer] BOUNCED entity=" + entity.getName().getString()
//                        + " bounceY=" + bounceY
//                        + " newVel=" + entity.getVelocity());
//            }
//        }
//
//        if (entity.shouldSpawnSprintingParticles()) {
//            float width = entity.getDimensions(EntityPose.STANDING).width();
//            double x = entity.getX() + (world.getRandom().nextDouble() - 0.5D) * width;
//            double z = entity.getZ() + (world.getRandom().nextDouble() - 0.5D) * width;
//            world.addParticle(
//                    new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
//                    x,
//                    layerTopY + 0.02,
//                    z,
//                    0.0,
//                    0.15,
//                    0.0
//            );
//        }
//
//        super.onEntityCollision(state, world, pos, entity);
//    }
//
//    @Override
//    public void onLandedUpon(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
//        System.out.println("[SlimeLayer] onLandedUpon"
//                + " side=" + (world.isClient() ? "CLIENT" : "SERVER")
//                + " entity=" + entity.getName().getString()
//                + " fallDist=" + fallDistance
//                + " velY=" + entity.getVelocity().y
//                + " bypass=" + entity.bypassesLandingEffects());
//
//        if (entity.bypassesLandingEffects()) {
//            super.onLandedUpon(world, state, pos, entity, fallDistance);
//        } else {
//            entity.handleFallDamage(fallDistance, 0.0F, world.getDamageSources().fall());
//        }
//    }

    @Override
    public void onLandedOn(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        Vec3d vec3d = entity.getVelocity();
        if (vec3d.y < (double)0.0F) {
            double d = entity instanceof LivingEntity ? (double)1.0F : 0.8;
            entity.setVelocity(vec3d.x, -vec3d.y * d, vec3d.z);
        }
    }

    @Override
    public void onEntityLandAt(World world, BlockState state, BlockPos pos, Entity entity) {
        if (entity.bypassesLandingEffects()) {
            return;
        }

        Vec3d vel = entity.getVelocity();
        double downwardSpeed = vel.y < 0.0 ? -vel.y : Math.min(entity.fallDistance * 0.08, 1.5);

        if (downwardSpeed > 0) {
            System.out.println("Vel Y: " + vel.y);
            double multiplier = entity instanceof LivingEntity ? 1.0 : 0.8;
            entity.setVelocity(vel.x, downwardSpeed * multiplier, vel.z);
            System.out.println("New Vel Y: " + (downwardSpeed * multiplier));
            entity.velocityDirty = true;
        }
    }
}