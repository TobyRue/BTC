package io.github.tobyrue.btc.entity.ai;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.TrackTargetGoal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class WeightedActiveTargetGoal extends TrackTargetGoal {
    private final Map<Class<? extends LivingEntity>, Integer> classWeights;
    private final List<Class<? extends LivingEntity>> exceptions;
    private final Predicate<LivingEntity> overridePredicate;
    private final Predicate<LivingEntity> mustPredicate;
    private LivingEntity target;

    public WeightedActiveTargetGoal(MobEntity mob, Map<Class<? extends LivingEntity>, Integer> classWeights, List<Class<? extends LivingEntity>> exceptions, Predicate<LivingEntity> overridePredicate, Predicate<LivingEntity> mustPredicate) {
        super(mob, false, true);
        this.classWeights = classWeights;
        this.exceptions = exceptions;
        this.overridePredicate = overridePredicate;
        this.mustPredicate = mustPredicate;
    }

    @Override
    public boolean canStart() {
        if (this.mob.getTarget() != null && this.mob.getTarget().isAlive()) {
            return false;
        }

        double followRange = this.getFollowRange();
        Box searchBox = this.mob.getBoundingBox().expand(followRange, Math.max(12.0, followRange), followRange);

        List<LivingEntity> candidates = this.mob.getWorld().getEntitiesByClass(
                LivingEntity.class,
                searchBox,
                entity -> {
                    if (this.mustPredicate == null) {
                        return false;
                    }
                    boolean excluded = !this.exceptions.isEmpty()
                            && this.exceptions.stream().anyMatch(ex -> ex.isInstance(entity));
                    return !excluded && this.mustPredicate.test(entity);
                }
        );

        if (candidates.isEmpty()) {
            return false;
        }

        if (this.overridePredicate != null) {
            for (LivingEntity entity : candidates) {
                if (this.overridePredicate.test(entity)) {
                    this.target = entity;
                    return true;
                }
            }
        }

        List<LivingEntity> validCandidates = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int totalWeight = 0;

        for (LivingEntity entity : candidates) {
            for (Map.Entry<Class<? extends LivingEntity>, Integer> entry : this.classWeights.entrySet()) {
                if (entry.getKey().isInstance(entity)) {
                    int weight = entry.getValue();
                    if (weight > 0) {
                        validCandidates.add(entity);
                        weights.add(weight);
                        totalWeight += weight;
                    }
                    break;
                }
            }
        }

        if (validCandidates.isEmpty() || totalWeight <= 0) {
            return false;
        }

        int randomWeight = this.mob.getRandom().nextInt(totalWeight);
        int runningSum = 0;
        for (int i = 0; i < validCandidates.size(); i++) {
            runningSum += weights.get(i);
            if (randomWeight < runningSum) {
                this.target = validCandidates.get(i);
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean shouldContinue() {
        LivingEntity current = this.mob.getTarget();
        if (current == null || !current.isAlive()) {
            return false;
        }
        if (this.mustPredicate != null && !this.mustPredicate.test(current)) {
            return false;
        }
        return super.shouldContinue();
    }

    @Override
    public void stop() {
        super.stop();
        this.target = null;
        if (this.mob.getTarget() != null && this.mustPredicate != null && !this.mustPredicate.test(this.mob.getTarget())) {
            this.mob.setTarget(null);
        }
    }

    @Override
    public void start() {
        this.mob.setTarget(this.target);
        super.start();
    }
}