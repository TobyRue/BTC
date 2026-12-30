package io.github.tobyrue.btc.mixin;

import io.github.tobyrue.btc.ducks.OnLandedOnAdder;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityOnLandUponMixin {
    @Shadow
    public float fallDistance;

    @Shadow
    public abstract World getWorld();

    @Shadow
    public abstract BlockPos getLandingPos();

    @Shadow
    protected abstract Vec3d adjustMovementForCollisions(Vec3d movement);

    @Unique
    private double bTC$intendedMoveY;

    @Inject(method = "move", at = @At("HEAD"))
    private void bTC$beforeMove(MovementType movementType, Vec3d movement, CallbackInfo ci) {
        this.bTC$intendedMoveY = movement.y;
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void bTC$afterMove(MovementType movementType, Vec3d movement, CallbackInfo ci) {
        World world = this.getWorld();
        if (world.isClient()) {
            return;
        }

        Entity entity = (Entity) (Object) this;
        BlockPos landingPos = this.getLandingPos();
        BlockPos upPos = landingPos.up();

        Vec3d resolved = this.adjustMovementForCollisions(new Vec3d(0.0, this.bTC$intendedMoveY, 0.0));
        boolean hitVertically = this.bTC$intendedMoveY != resolved.y;

        if (hitVertically) {
            BlockState upState = world.getBlockState(upPos);
            if (upState.getBlock() instanceof OnLandedOnAdder adder) {
                adder.onEntityLandAt(world, upState, upPos, entity);
                return;
            }

            BlockState downState = world.getBlockState(landingPos);
            if (downState.getBlock() instanceof OnLandedOnAdder adder) {
                adder.onEntityLandAt(world, downState, landingPos, entity);
            }
        }
    }

    @Inject(method = "fall", at = @At("HEAD"))
    protected void fall(double heightDifference, boolean onGround, BlockState state, BlockPos landedPosition, CallbackInfo ci) {
        if (onGround && this.fallDistance > 0.0F) {
            BlockState upState = getWorld().getBlockState(landedPosition.up());
            if (upState.getBlock() instanceof OnLandedOnAdder landedOnAdder) {
                landedOnAdder.onLandedOn(getWorld(), upState, landedPosition.up(), ((Entity) (Object) this), this.fallDistance);
            } else if (getWorld().getBlockState(landedPosition).getBlock() instanceof OnLandedOnAdder landedOnAdder) {
                landedOnAdder.onLandedOn(getWorld(), state, landedPosition, ((Entity) (Object) this), this.fallDistance);
            }
        }
    }
}