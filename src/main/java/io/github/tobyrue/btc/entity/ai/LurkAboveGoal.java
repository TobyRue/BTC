package io.github.tobyrue.btc.entity.ai;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class LurkAboveGoal extends Goal {
    private final PathAwareEntity mob;
    private final LurkerNavigation nav;
    private final double speed;
    private final int horizontalRadius;
    private final int verticalUp;
    private final int retargetIntervalTicks;

    @Nullable
    private BlockPos perchPos;
    private int cooldown;

    public LurkAboveGoal(PathAwareEntity mob, LurkerNavigation  nav, double speed, int horizontalRadius, int verticalUp, int retargetIntervalTicks) {
        this.mob = mob;
        this.nav = nav;
        this.speed = speed;
        this.horizontalRadius = horizontalRadius;
        this.verticalUp = verticalUp;
        this.retargetIntervalTicks = retargetIntervalTicks;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (this.mob.getTarget() != null || this.mob.hasPassengers() || this.mob.hasVehicle()) {
            return false;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        this.cooldown = this.retargetIntervalTicks;

        PlayerEntity nearestPlayer = this.mob.getWorld().getClosestPlayer(this.mob, 24.0D);
        Vec3d anchor = nearestPlayer != null ? nearestPlayer.getPos() : this.mob.getPos();

        this.perchPos = this.nav.findLurkSpot(this.horizontalRadius, this.verticalUp, anchor);
        return this.perchPos != null;
    }

    @Override
    public boolean shouldContinue() {
        return this.mob.getTarget() == null
                && !this.mob.hasPassengers()
                && this.perchPos != null
                && !this.perchPos.isWithinDistance(this.mob.getPos(), 1.5D);
    }

    @Override
    public void start() {
        this.nav.setLurkingMode(true);
        if (this.perchPos != null) {
            this.nav.startMovingTo(this.perchPos.getX() + 0.5D, this.perchPos.getY() + 0.5D, this.perchPos.getZ() + 0.5D, this.speed);
        }
    }

    @Override
    public void stop() {
        this.nav.setLurkingMode(false);
        this.perchPos = null;
    }
}