package io.github.tobyrue.btc.entity.ai;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.ai.NoPenaltyTargeting;

import java.util.EnumSet;
import java.util.List;

public class AvoidSpecificBlocksGoal extends Goal {
    private final PathAwareEntity mob;
    private final double speed;
    private final double avoidDistance;
    private final List<Block> avoidBlocks;

    private double escapeX;
    private double escapeY;
    private double escapeZ;


    public AvoidSpecificBlocksGoal(PathAwareEntity mob, double speed, double avoidDistance, List<Block> avoidBlocks) {
        this.mob = mob;
        this.speed = speed;
        this.avoidDistance = avoidDistance;
        this.avoidBlocks = avoidBlocks;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        BlockPos mobPos = this.mob.getBlockPos();

        for (BlockPos scanPos : BlockPos.iterate(
                mobPos.add(-(int)avoidDistance, -1, -(int)avoidDistance),
                mobPos.add((int)avoidDistance, 1, (int)avoidDistance))) {

            BlockState state = this.mob.getWorld().getBlockState(scanPos);

            if (avoidBlocks.contains(state.getBlock())) {
                if (this.mob.getPos().squaredDistanceTo(Vec3d.ofCenter(scanPos)) <= (avoidDistance * avoidDistance)) {
                    Vec3d awayVec = NoPenaltyTargeting.find(this.mob, 16, 7);
                    if (awayVec != null) {
                        this.escapeX = awayVec.x;
                        this.escapeY = awayVec.y;
                        this.escapeZ = awayVec.z;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void start() {
        this.mob.getNavigation().startMovingTo(this.escapeX, this.escapeY, this.escapeZ, this.speed);
    }

    @Override
    public boolean shouldContinue() {
        return !this.mob.getNavigation().isIdle();
    }
}