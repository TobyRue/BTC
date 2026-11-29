package io.github.tobyrue.btc.entity.ai;

import net.minecraft.block.Blocks;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.ai.NoPenaltyTargeting;

import java.util.EnumSet;

public class PanicInFireGoal extends Goal {
    private final PathAwareEntity mob;
    private final double speed;
    private double targetX;
    private double targetY;
    private double targetZ;

    public PanicInFireGoal(PathAwareEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (this.mob.isOnFire() || this.isNearOrInFire()) {
            Vec3d vec3d = NoPenaltyTargeting.find(this.mob, 5, 4);
            if (vec3d == null) {
                return false;
            } else {
                this.targetX = vec3d.x;
                this.targetY = vec3d.y;
                this.targetZ = vec3d.z;
                return true;
            }
        }
        return false;
    }

    private boolean isNearOrInFire() {
        BlockPos pos = this.mob.getBlockPos();
        for (BlockPos testPos : BlockPos.iterate(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            if (this.mob.getWorld().getBlockState(testPos).isOf(Blocks.FIRE) ||
                    this.mob.getWorld().getBlockState(testPos).isOf(Blocks.SOUL_FIRE) ||
                    this.mob.getWorld().getBlockState(testPos).isOf(Blocks.CAMPFIRE)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        this.mob.getNavigation().startMovingTo(this.targetX, this.targetY, this.targetZ, this.speed);
    }

    @Override
    public boolean shouldContinue() {
        return !this.mob.getNavigation().isIdle();
    }
}