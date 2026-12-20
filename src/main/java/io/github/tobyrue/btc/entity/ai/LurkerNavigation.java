package io.github.tobyrue.btc.entity.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.ai.pathing.SpiderNavigation;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class LurkerNavigation extends SpiderNavigation {
    @Nullable
    private BlockPos desiredPos;
    private boolean lurkingMode = false;

    public LurkerNavigation(PathAwareEntity mobEntity, World world) {
        super(mobEntity, world);
    }

    public void setLurkingMode(boolean lurking) {
        this.lurkingMode = lurking;
    }

    @Override
    public Path findPathTo(BlockPos target, int distance) {
        this.desiredPos = target;
        return super.findPathTo(target, distance);
    }

    @Override
    public Path findPathTo(Entity entity, int distance) {
        this.desiredPos = entity.getBlockPos();
        return super.findPathTo(entity, distance);
    }

    @Override
    public boolean startMovingTo(Entity entity, double speed) {
        this.lurkingMode = false;
        Path path = this.findPathTo(entity, 0);
        if (path != null) {
            return this.startMovingAlong(path, speed);
        }
        this.desiredPos = entity.getBlockPos();
        this.speed = speed;
        return true;
    }

    @Override
    public boolean startMovingTo(double x, double y, double z, double speed) {
        this.desiredPos = BlockPos.ofFloored(x, y, z);
        Path path = this.findPathTo(this.desiredPos, 0);
        if (path != null) {
            return this.startMovingAlong(path, speed);
        }
        this.speed = speed;
        return true;
    }

    @Override
    public void tick() {
        if (!this.lurkingMode) {
            super.tick();
            return;
        }

        if (!this.isIdle()) {
            super.tick();
        } else if (this.desiredPos != null) {
            Vec3d targetCenter = Vec3d.ofCenter(this.desiredPos);
            double reach = Math.max(1.25D, this.entity.getWidth() * 1.25D);

            if (this.entity.getPos().squaredDistanceTo(targetCenter) > reach * reach) {
                this.entity.getMoveControl().moveTo(
                        targetCenter.x,
                        targetCenter.y,
                        targetCenter.z,
                        this.speed
                );

                if (this.entity.horizontalCollision && this.entity.getY() < targetCenter.y) {
                    Vec3d vel = this.entity.getVelocity();
                    if (vel.y < 0.2D) {
                        this.entity.setVelocity(vel.x, 0.2D, vel.z);
                    }
                }
            } else {
                this.desiredPos = null;
            }
        }
    }


    @Nullable
    public BlockPos findLurkSpot(int horizontalRadius, int verticalUp, @Nullable Vec3d anchorPos) {
        World world = this.entity.getWorld();
        var random = this.entity.getRandom();
        BlockPos origin = anchorPos != null ? BlockPos.ofFloored(anchorPos) : this.entity.getBlockPos();

        BlockPos bestPos = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int attempt = 0; attempt < 24; attempt++) {
            int dx = random.nextBetween(-horizontalRadius, horizontalRadius);
            int dz = random.nextBetween(-horizontalRadius, horizontalRadius);
            int dy = random.nextBetween(1, verticalUp);

            BlockPos candidate = origin.add(dx, dy, dz);
            if (!world.isInBuildLimit(candidate) || !world.getBlockState(candidate).getCollisionShape(world, candidate).isEmpty()) {
                continue;
            }

            boolean touchesWallOrCeiling = false;
            for (Direction dir : Direction.values()) {
                if (dir == Direction.DOWN) continue;
                BlockPos neighbor = candidate.offset(dir);
                if (world.getBlockState(neighbor).isSolidBlock(world, neighbor)) {
                    touchesWallOrCeiling = true;
                    break;
                }
            }

            if (!touchesWallOrCeiling) continue;

            double dist = Math.sqrt(this.entity.getBlockPos().getSquaredDistance(candidate));
            double score = (candidate.getY() - origin.getY()) * 2.0 - dist * 0.25;
            if (score > bestScore) {
                bestScore = score;
                bestPos = candidate;
            }
        }

        return bestPos;
    }
}