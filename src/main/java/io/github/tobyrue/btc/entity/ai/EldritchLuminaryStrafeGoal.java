package io.github.tobyrue.btc.entity.ai;

import io.github.tobyrue.btc.entity.ai.brain.EldritchLuminaryBrain;
import io.github.tobyrue.btc.entity.custom.EldritchLuminaryEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;
import java.util.List;

public class EldritchLuminaryStrafeGoal extends Goal {

    private final EldritchLuminaryEntity mob;
    private final double speed;

    private int direction;
    private int directionTicks;
    private int repathCooldown;

    private static final double MIN_ALLY_SPACING = 11.5D;
    private static final double IDEAL_ALLY_SPACING = 15.0D;
    private static final double MAX_SQUAD_DRIFT = 24.0D;

    public EldritchLuminaryStrafeGoal(
            EldritchLuminaryEntity mob,
            double speed,
            float ignoredMaximumRange
    ) {
        this.mob = mob;
        this.speed = speed;

        this.setControls(
                EnumSet.of(Control.MOVE)
        );
    }

    private EldritchLuminaryBrain getBrain() {
        return mob.getLuminaryBrain();
    }

    @Override
    public boolean canStart() {
        return hasMovementTarget();
    }

    @Override
    public boolean shouldContinue() {
        return hasMovementTarget();
    }

    @Override
    public void start() {
        direction = mob.getRandom().nextBoolean() ? 1 : -1;
        directionTicks = 45 + mob.getRandom().nextInt(45);
        repathCooldown = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        EldritchLuminaryBrain brain = getBrain();

        if (brain.shouldSeekSupport()) {
            EldritchLuminaryEntity support = brain.findNearestSupport();
            if (support != null) {
                moveTowardSupport(support);
                return;
            }
        }

        LivingEntity target = mob.getTarget();

        if (brain.shouldRetreat() && target != null) {
            retreatFrom(target);
            return;
        }

        if (target == null) {
            if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
                EldritchLuminaryEntity woundedAlly = brain.findAllyNeedingSupport();
                if (woundedAlly != null) {
                    if (repathCooldown > 0) {
                        repathCooldown--;
                        return;
                    }
                    double dist = mob.distanceTo(woundedAlly);
                    if (dist > 13.0D) {
                        Vec3d away = horizontal(mob.getPos().subtract(woundedAlly.getPos()));
                        Vec3d offset = away.lengthSquared() > 0.0001D
                                ? away.normalize().multiply(9.5D)
                                : new Vec3d(9.5D * direction, 0.0D, 0.0D);
                        Vec3d goalPos = woundedAlly.getPos().add(offset);
                        if (!tryNavigate(goalPos)) {
                            mob.getNavigation().startMovingTo(woundedAlly, speed * 1.05D);
                        }
                    } else if (dist < 8.5D) {
                        Vec3d away = horizontal(mob.getPos().subtract(woundedAlly.getPos()));
                        Vec3d pushOut = away.lengthSquared() > 0.0001D
                                ? away.normalize()
                                : new Vec3d(direction, 0.0D, 0.0D);
                        tryNavigate(mob.getPos().add(pushOut.multiply(6.0D)));
                    } else {
                        mob.getNavigation().stop();
                    }
                    repathCooldown = 8;
                    return;
                }
            }
            mob.getNavigation().stop();
            return;
        }

        updateDirection();

        if (repathCooldown > 0) {
            repathCooldown--;
            return;
        }

        double minDistance = brain.getDesiredMinDistance();
        double maxDistance = brain.getDesiredMaxDistance();
        double distance = mob.distanceTo(target);
        double desiredRadius = (minDistance + maxDistance) * 0.5D;

        if (distance < minDistance) {
            moveAwayWithOrbit(target, minDistance + 3.5D);
        } else if (distance > maxDistance) {
            moveTowardWithOrbit(target, desiredRadius);
        } else {
            orbitTarget(target, desiredRadius);
        }

        repathCooldown = 7 + mob.getRandom().nextInt(6);
    }

    private boolean hasMovementTarget() {
        EldritchLuminaryBrain brain = getBrain();
        return mob.getTarget() != null
                || brain.shouldActWithoutPlayer()
                || brain.shouldSeekSupport();
    }

    private void updateDirection() {
        if (directionTicks > 0) {
            directionTicks--;
            return;
        }

        direction *= -1;
        directionTicks = 40 + mob.getRandom().nextInt(61);
    }

    private void orbitTarget(LivingEntity target, double radius) {
        Vec3d radial = horizontal(mob.getPos().subtract(target.getPos()));
        if (radial.lengthSquared() < 0.0001D) {
            radial = new Vec3d(direction, 0.0D, 0.0D);
        } else {
            radial = radial.normalize();
        }

        Vec3d tangent = new Vec3d(-radial.z * direction, 0.0D, radial.x * direction).normalize();
        double sideAmount = 3.5D + Math.sin(mob.age * 0.11D) * 2.0D;
        Vec3d candidate = target.getPos().add(radial.multiply(radius)).add(tangent.multiply(sideAmount));

        moveToBestCandidate(target, candidate, radius, false);
    }

    private void moveAwayWithOrbit(LivingEntity target, double radius) {
        Vec3d radial = horizontal(mob.getPos().subtract(target.getPos()));
        if (radial.lengthSquared() < 0.0001D) {
            radial = new Vec3d(direction, 0.0D, 0.0D);
        } else {
            radial = radial.normalize();
        }

        Vec3d tangent = new Vec3d(-radial.z * direction, 0.0D, radial.x * direction).normalize();
        Vec3d candidate = target.getPos().add(radial.multiply(radius)).add(tangent.multiply(3.0D));

        moveToBestCandidate(target, candidate, radius, true);
    }

    private void moveTowardWithOrbit(LivingEntity target, double radius) {
        Vec3d radial = horizontal(mob.getPos().subtract(target.getPos()));
        if (radial.lengthSquared() < 0.0001D) {
            radial = new Vec3d(direction, 0.0D, 0.0D);
        } else {
            radial = radial.normalize();
        }

        Vec3d tangent = new Vec3d(-radial.z * direction, 0.0D, radial.x * direction).normalize();
        Vec3d candidate = target.getPos().add(radial.multiply(radius)).add(tangent.multiply(3.5D));

        moveToBestCandidate(target, candidate, radius, false);
    }

    private void retreatFrom(LivingEntity target) {
        EldritchLuminaryBrain brain = getBrain();
        Vec3d away = horizontal(mob.getPos().subtract(target.getPos()));
        if (away.lengthSquared() < 0.0001D) {
            away = new Vec3d(direction, 0.0D, 0.0D);
        } else {
            away = away.normalize();
        }

        double retreatDistance = brain.isCombatBreaking() ? 22.0D : 20.0D;
        EldritchLuminaryEntity support = brain.findNearestSupport();
        if (support != null && brain.shouldSeekSupport()) {
            moveTowardSupport(support);
            return;
        }

        Vec3d side = new Vec3d(-away.z, 0.0D, away.x).normalize();
        Vec3d primary = target.getPos().add(away.multiply(retreatDistance));
        Vec3d left = primary.add(side.multiply(direction * 7.0D));
        Vec3d right = primary.subtract(side.multiply(direction * 7.0D));

        List<EldritchLuminaryEntity> nearbyAllies = brain.getNearbyAllies(28.0D, 12.0D);
        Vec3d[] retreatOptions = new Vec3d[]{left, right, primary};
        Vec3d best = null;
        double bestScore = -Double.MAX_VALUE;

        for (Vec3d option : retreatOptions) {
            if (!isGoodCandidate(option)) {
                continue;
            }
            double s = squadSpacingScore(option, nearbyAllies) - wallPenalty(option);
            if (s > bestScore) {
                bestScore = s;
                best = option;
            }
        }

        if (best != null) {
            tryNavigate(best);
        }
    }

    private void moveTowardSupport(EldritchLuminaryEntity support) {
        double distance = mob.distanceTo(support);
        if (distance > 12.0D) {
            mob.getNavigation().startMovingTo(support, speed * 1.15D);
            return;
        }

        Vec3d away = horizontal(mob.getPos().subtract(support.getPos()));
        if (away.lengthSquared() < 0.0001D) {
            away = new Vec3d(1.0D, 0.0D, 0.0D);
        } else {
            away = away.normalize();
        }

        Vec3d desired = support.getPos().add(away.multiply(9.5D));
        tryNavigate(desired);
    }

    private void moveToBestCandidate(LivingEntity target, Vec3d preferred, double radius, boolean retreat) {
        Vec3d radial = horizontal(preferred.subtract(target.getPos()));
        if (radial.lengthSquared() < 0.0001D) {
            radial = new Vec3d(1.0D, 0.0D, 0.0D);
        } else {
            radial = radial.normalize();
        }

        Vec3d tangent = new Vec3d(-radial.z, 0.0D, radial.x).normalize();
        Vec3d[] candidates = new Vec3d[]{
                preferred,
                preferred.add(tangent.multiply(5.5D)),
                preferred.subtract(tangent.multiply(5.5D)),
                target.getPos().add(radial.multiply(radius + 4.0D)).add(tangent.multiply(direction * 7.5D)),
                target.getPos().add(radial.multiply(Math.max(8.0D, radius - 2.5D))).add(tangent.multiply(direction * 7.5D)),
                target.getPos().add(radial.multiply(radius)).subtract(tangent.multiply(direction * 8.0D))
        };

        List<EldritchLuminaryEntity> nearbyAllies = getBrain().getNearbyAllies(32.0D, 14.0D);
        Vec3d best = null;
        double bestScore = -Double.MAX_VALUE;

        for (Vec3d candidate : candidates) {
            if (!isGoodCandidate(candidate)) {
                continue;
            }

            double candidateDistance = Math.sqrt(candidate.squaredDistanceTo(target.getPos()));
            double score = -Math.abs(candidateDistance - radius) * 3.5D;

            if (mob.getVisibilityCache().canSee(target)) {
                score += 8.0D;
            }

            score -= wallPenalty(candidate);
            score += squadSpacingScore(candidate, nearbyAllies);

            if (retreat && candidateDistance > radius) {
                score += 8.0D;
            }

            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }

        if (best != null && tryNavigate(best)) {
            return;
        }

        mob.getNavigation().startMovingTo(target, speed);
    }

    private double squadSpacingScore(Vec3d candidate, List<EldritchLuminaryEntity> allies) {
        if (allies.isEmpty()) {
            return 0.0D;
        }

        double score = 0.0D;
        double nearestAllyDist = Double.MAX_VALUE;

        for (EldritchLuminaryEntity ally : allies) {
            double dist = Math.sqrt(candidate.squaredDistanceTo(ally.getPos()));
            if (dist < nearestAllyDist) {
                nearestAllyDist = dist;
            }
            if (dist < MIN_ALLY_SPACING) {
                score -= (MIN_ALLY_SPACING - dist) * 8.0D;
            } else if (dist < IDEAL_ALLY_SPACING) {
                score += (dist - MIN_ALLY_SPACING) * 1.2D;
            }
        }

        if (nearestAllyDist > MAX_SQUAD_DRIFT) {
            score -= (nearestAllyDist - MAX_SQUAD_DRIFT) * 2.0D;
        }

        return score;
    }

    private boolean tryNavigate(Vec3d position) {
        if (!isGoodCandidate(position)) {
            return false;
        }

        EldritchLuminaryBrain brain = getBrain();
        double movementSpeed = brain.isCombatBreaking() ? speed * 1.20D : speed;
        mob.getNavigation().startMovingTo(position.x, position.y, position.z, movementSpeed);
        return true;
    }

    private boolean isGoodCandidate(Vec3d candidate) {
        BlockPos foot = BlockPos.ofFloored(candidate);
        if (!mob.getWorld().getBlockState(foot).getCollisionShape(mob.getWorld(), foot).isEmpty()) {
            return false;
        }
        if (!mob.getWorld().getBlockState(foot.up()).getCollisionShape(mob.getWorld(), foot.up()).isEmpty()) {
            return false;
        }
        if (!mob.getWorld().getBlockState(foot.down()).isSolidBlock(mob.getWorld(), foot.down())) {
            return false;
        }
        return mob.getWorld().getWorldBorder().contains(candidate);
    }

    private double wallPenalty(Vec3d candidate) {
        BlockPos pos = BlockPos.ofFloored(candidate);
        double penalty = 0.0D;

        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos adjacent = pos.offset(direction);
            if (!mob.getWorld().getBlockState(adjacent).getCollisionShape(mob.getWorld(), adjacent).isEmpty()) {
                penalty += 3.0D;
            }
        }

        return penalty;
    }

    private Vec3d horizontal(Vec3d value) {
        return new Vec3d(value.x, 0.0D, value.z);
    }
}