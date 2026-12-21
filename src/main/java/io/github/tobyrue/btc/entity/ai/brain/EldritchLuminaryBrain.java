package io.github.tobyrue.btc.entity.ai.brain;

import io.github.tobyrue.btc.entity.custom.EldritchLuminaryEntity;
import io.github.tobyrue.btc.entity.custom.HuggerEntity;
import io.github.tobyrue.btc.regestries.ModRegistries;
import io.github.tobyrue.btc.regestries.ModSpells;
import io.github.tobyrue.btc.spell.ChanneledSpell;
import io.github.tobyrue.btc.spell.GrabBag;
import io.github.tobyrue.btc.spell.Spell;
import io.github.tobyrue.btc.spell.SpellDataStore;
import io.github.tobyrue.btc.spell.SpellHost;
import io.github.tobyrue.btc.spell.SpellItem;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

public class EldritchLuminaryBrain {

    @FunctionalInterface
    public interface TargetActivationCondition {
        boolean canActivate(EldritchLuminaryBrain brain, EldritchLuminaryEntity mob, LivingEntity candidate);
    }

    public record WeightedTargetRule(
            Class<? extends LivingEntity> targetClass,
            double weight,
            double maxRange,
            boolean preferred,
            TargetActivationCondition activationCondition,
            @Nullable Predicate<LivingEntity> extraFilter
    ) {
        public boolean matches(EldritchLuminaryBrain brain, EldritchLuminaryEntity mob, LivingEntity candidate) {
            if (candidate == null || !targetClass.isInstance(candidate)) {
                return false;
            }
            if (!brain.isValidEnemy(candidate)) {
                return false;
            }
            if (maxRange > 0.0D && mob.squaredDistanceTo(candidate) > maxRange * maxRange) {
                return false;
            }
            if (extraFilter != null && !extraFilter.test(candidate)) {
                return false;
            }
            return activationCondition == null || activationCondition.canActivate(brain, mob, candidate);
        }
    }

    private record AllyThreatAlert(
            EldritchLuminaryEntity ally,
            LivingEntity threat,
            double urgencyScore
    ) {
    }

    private final EldritchLuminaryEntity mob;
    private final List<WeightedTargetRule> targetRules = new ArrayList<>();

    private LivingEntity retaliationTarget;
    private int retaliationTicks;

    @Nullable
    private LivingEntity protectingThreat;
    @Nullable
    private UUID protectedAllyUuid;
    private int allyProtectionTicks;
    private int allyProtectionCooldown;
    private int targetSwitchCooldown;

    private static final int ALLY_PROTECTION_DURATION = 35;
    private static final int ALLY_PROTECTION_COOLDOWN = 160;
    private static final int MAX_ACTIVE_PROTECTORS = 2;

    // Capped post-Support hit weakening (non-SUPPORT only)
    private static final int MAX_WEAKEN_HITS = 15;
    private static final float MAX_CAST_DELAY_BONUS = 0.16F;
    private static final double MAX_HIGH_IMPACT_PENALTY = 0.18D;
    private static final double MAX_SELF_HEAL_PENALTY = 0.45D;
    private static final int BASE_SELF_HEAL_PENALTY_TICKS = 100;
    private static final int MAX_EXTRA_SELF_HEAL_COOLDOWN = 380;
    private int hitsTakenAfterSupport;
    private int selfHealUses;
    private int selfHealCooldownTicks;

    private UUID preferredPlayer;

    private Identifier lastSpell;
    private Identifier previousSpell;

    private int comboTicks;
    private int ticksSinceSpell;

    private int damagedRecentlyTicks;
    private int decisionCooldown;
    private int hardControlCooldown;
    private int trappedPressureCooldown;

    private int combatBreakTicks;
    private int combatBreakCooldown;
    private int nextCombatBreakTick;

    private int damagePressure;
    private int stunTicks;
    private int stunImmunityTicks;
    private static final int MAX_STUN_TICKS = 18;
    private static final int STUN_IMMUNITY_DURATION = 110;

    private int preferredTargetLockTicks;

    private int castingWatchdogTicks;
    private static final int MAX_CAST_TICKS = 120;

    private Vec3d previousVelocity = Vec3d.ZERO;
    private Vec3d previousPreviousVelocity = Vec3d.ZERO;
    private int stableMovementTicks;

    private int playerCastingObservationTicks;
    private UUID playerCastingTarget;

    public EldritchLuminaryBrain(EldritchLuminaryEntity mob) {
        this.mob = mob;

        this.nextCombatBreakTick =
                240 + mob.getRandom().nextInt(141);

        initTargetRules();
    }

    protected void initTargetRules() {
        addPreferredTargetRule(
                HuggerEntity.class,
                80.0D,
                32.0D,
                (brain, mob, hugger) -> hugger.isAlive(),
                null
        );

        addTargetRule(
                LivingEntity.class,
                20.0D,
                20.0D,
                (brain, mob, candidate) -> !(candidate instanceof PlayerEntity) && brain.damagedRecentlyTicks > 0,
                null
        );
    }

    public void addTargetRule(
            Class<? extends LivingEntity> targetClass,
            double weight,
            double maxRange,
            @Nullable TargetActivationCondition activationCondition,
            @Nullable Predicate<LivingEntity> extraFilter
    ) {
        this.targetRules.add(new WeightedTargetRule(
                targetClass,
                weight,
                maxRange,
                false,
                activationCondition,
                extraFilter
        ));
    }

    public void addPreferredTargetRule(
            Class<? extends LivingEntity> targetClass,
            double weight,
            double maxRange,
            @Nullable TargetActivationCondition activationCondition,
            @Nullable Predicate<LivingEntity> extraFilter
    ) {
        this.targetRules.add(new WeightedTargetRule(
                targetClass,
                weight,
                maxRange,
                true,
                activationCondition,
                extraFilter
        ));
    }

    public void tick() {

        if (retaliationTicks > 0) {
            retaliationTicks--;
        } else {
            retaliationTarget = null;
        }

        if (allyProtectionCooldown > 0) {
            allyProtectionCooldown--;
        }

        if (allyProtectionTicks > 0) {
            allyProtectionTicks--;
            if (allyProtectionTicks == 0) {
                protectingThreat = null;
                protectedAllyUuid = null;
                allyProtectionCooldown = ALLY_PROTECTION_COOLDOWN;
            }
        }

        if (targetSwitchCooldown > 0) {
            targetSwitchCooldown--;
        }

        if (damagedRecentlyTicks > 0) {
            damagedRecentlyTicks--;
        }

        if (hardControlCooldown > 0) {
            hardControlCooldown--;
        }

        if (trappedPressureCooldown > 0) {
            trappedPressureCooldown--;
        }

        if (comboTicks > 0) {
            comboTicks--;
        }

        if (combatBreakTicks > 0) {
            combatBreakTicks--;
        }

        if (combatBreakCooldown > 0) {
            combatBreakCooldown--;
        }

        if (preferredTargetLockTicks > 0) {
            preferredTargetLockTicks--;
        }

        if (decisionCooldown > 0) {
            decisionCooldown--;
        }

        if (stunImmunityTicks > 0) {
            stunImmunityTicks--;
        }

        if (selfHealCooldownTicks > 0) {
            selfHealCooldownTicks--;
        }

        if (stunTicks > 0) {
            stunTicks--;
            if (mob.isCastingSpell()) {
                forceResetCasting();
            }
            if (stunTicks == 0) {
                stunImmunityTicks = STUN_IMMUNITY_DURATION;
                damagePressure = 0;
            }
        }

        if (damagePressure > 0
                && mob.getArchetype()
                != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {

            damagePressure--;
        }

        ticksSinceSpell++;

        maintainTarget();
        updateCastingSafetyWatchdog();
        updatePlayerPrediction();
        updateCastingObservation();
        maybeStartCombatBreak();

        if (decisionCooldown <= 0) {
            decisionCooldown = 5;
        }
    }

    public boolean hasSupportNearby() {
        return findNearestSupport() != null;
    }

    public float getWeaknessRatio() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return 0.0F;
        }
        if (hasSupportNearby()) {
            return 0.0F;
        }
        return Math.min(1.0F, hitsTakenAfterSupport / (float) MAX_WEAKEN_HITS);
    }

    public float getCastDelayScale() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return 1.0F;
        }
        return 1.0F + (MAX_CAST_DELAY_BONUS * getWeaknessRatio());
    }

    public int getExtraSelfHealCooldownTicks() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return 0;
        }
        int cappedHealStacks = Math.min(3, selfHealUses);
        int healPenalty = cappedHealStacks * BASE_SELF_HEAL_PENALTY_TICKS;
        int hitPenalty = Math.round(getWeaknessRatio() * 120.0F);
        return Math.min(MAX_EXTRA_SELF_HEAL_COOLDOWN, healPenalty + hitPenalty);
    }

    public boolean canUseSelfHealSpell(Spell.InstancedSpell spell) {
        if (spell == null || !isSelfHealSpell(spell)) {
            return true;
        }
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return true;
        }
        return selfHealCooldownTicks <= 0;
    }

    private boolean isSelfHealSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.TRIGGERED_POTION
                || spell.spell() == ModSpells.POTION
                || spell.spell() == ModSpells.LIFE_STEAL;
    }

    private void updateCastingSafetyWatchdog() {
        if (!mob.isCastingSpell()) {
            castingWatchdogTicks = 0;
            return;
        }

        castingWatchdogTicks++;

        boolean hasValidPurpose = mob.getTarget() != null && isValidEnemy(mob.getTarget());
        if (!hasValidPurpose && shouldActWithoutPlayer()) {
            hasValidPurpose = true;
        }

        if (!hasValidPurpose || castingWatchdogTicks >= MAX_CAST_TICKS) {
            forceResetCasting();
        }
    }

    public void forceResetCasting() {
        castingWatchdogTicks = 0;
        mob.clearActiveItem();
        mob.setAttacking(false);
        mob.getNavigation().stop();
    }

    public boolean isStunned() {
        return stunTicks > 0;
    }

    public boolean isProtectingAlly() {
        return allyProtectionTicks > 0
                && protectingThreat != null
                && isValidEnemy(protectingThreat);
    }

    public void onDamaged(DamageSource source) {

        Entity attacker = source.getAttacker();

        damagePressure =
                Math.min(100, damagePressure + 14);

        damagedRecentlyTicks = 90;

        if (mob.getArchetype() != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && !hasSupportNearby()) {
            hitsTakenAfterSupport = Math.min(MAX_WEAKEN_HITS, hitsTakenAfterSupport + 1);
        }

        if (stunTicks <= 0 && stunImmunityTicks <= 0 && damagePressure >= 72) {
            stunTicks = Math.min(MAX_STUN_TICKS, 10 + mob.getRandom().nextInt(9));
            damagePressure = 0;
            if (mob.isCastingSpell()) {
                forceResetCasting();
            }
        }

        if (!(attacker instanceof LivingEntity living)) {
            return;
        }

        if (!isValidEnemy(living)) {
            return;
        }

        if (living instanceof PlayerEntity player) {

            preferredPlayer = player.getUuid();

            retaliationTarget = player;
            retaliationTicks = 150;

            setTargetSmooth(player, 25);
            return;
        }

        LivingEntity current = mob.getTarget();

        if (current instanceof PlayerEntity
                && isValidEnemy(current)) {

            return;
        }

        retaliationTarget = living;
        retaliationTicks = living instanceof HuggerEntity ? 120 : 70;

        setTargetSmooth(living, 20);
    }

    private void setTargetSmooth(LivingEntity newTarget, int switchCooldownTicks) {
        LivingEntity current = mob.getTarget();
        if (current == newTarget) {
            return;
        }
        if (current != null && current.isAlive() && targetSwitchCooldown > 0 && isValidEnemy(current)) {
            double currentDanger = computeThreatDangerScore(current);
            double newDanger = computeThreatDangerScore(newTarget);
            if (newDanger < currentDanger * 1.35D) {
                return;
            }
        }
        mob.setTarget(newTarget);
        this.targetSwitchCooldown = switchCooldownTicks;
    }

    public double computeThreatDangerScore(LivingEntity candidate) {
        if (!isValidEnemy(candidate)) {
            return 0.0D;
        }

        double danger = 8.0D;
        double distance = Math.sqrt(mob.squaredDistanceTo(candidate));
        danger += Math.max(0.0D, 20.0D - distance);

        if (candidate instanceof HuggerEntity hugger) {
            danger += 38.0D;
            if (!hugger.hasVehicle()) {
                danger += 12.0D;
            }
            if (distance < 7.0D) {
                danger += 12.0D;
            }
        }

        if (candidate instanceof PlayerEntity player) {
            danger += 20.0D;
            if (isPlayerCasting(player)) {
                danger += 30.0D;
            }
            if (hasImportantBeneficialEffects(player)) {
                danger += 14.0D;
            }

            if (Objects.equals(player.getUuid(), preferredPlayer)) {
                danger += 8.0D;
            }
            if (distance < 6.0D) {
                danger += 12.0D;
            }
        } else {
            double maxHp = Math.max(1.0D, candidate.getMaxHealth());
            danger += Math.min(16.0D, maxHp * 0.3D);
        }

        if (retaliationTarget == candidate && retaliationTicks > 0) {
            danger += 16.0D;
        }

        AllyThreatAlert allyAlert = findMostUrgentAllyThreat();
        if (allyAlert != null && allyAlert.threat() == candidate) {
            danger += allyAlert.urgencyScore() * 0.75D;
        }

        return danger;
    }

    private int countLuminariesAlreadyTargeting(LivingEntity threat) {
        Box box = threat.getBoundingBox().expand(28.0D, 12.0D, 28.0D);
        int count = 0;
        for (EldritchLuminaryEntity other : mob.getWorld().getEntitiesByClass(
                EldritchLuminaryEntity.class,
                box,
                other -> other != mob && other.isAlive()
        )) {
            if (other.getTarget() == threat) {
                count++;
            }
        }
        return count;
    }

    @Nullable
    private AllyThreatAlert findMostUrgentAllyThreat() {
        Box allyBox = mob.getBoundingBox().expand(18.0D, 10.0D, 18.0D);
        List<EldritchLuminaryEntity> allies = mob.getWorld().getEntitiesByClass(
                EldritchLuminaryEntity.class,
                allyBox,
                ally -> ally != mob && ally.isAlive()
        );

        if (allies.isEmpty()) {
            return null;
        }

        AllyThreatAlert bestAlert = null;

        for (EldritchLuminaryEntity ally : allies) {
            double hpRatio = ally.getHealth() / ally.getMaxHealth();
            boolean allyLowHealth = hpRatio < 0.45D;
            boolean allyIsSupport = ally.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT;

            Box threatBox = ally.getBoundingBox().expand(7.5D, 5.0D, 7.5D);
            List<LivingEntity> threatsNearAlly = mob.getWorld().getEntitiesByClass(
                    LivingEntity.class,
                    threatBox,
                    enemy -> isValidEnemy(enemy)
                            && mob.squaredDistanceTo(enemy) <= 36.0D * 36.0D
                            && countLuminariesAlreadyTargeting(enemy) < MAX_ACTIVE_PROTECTORS
            );

            for (LivingEntity threat : threatsNearAlly) {
                boolean targetingAlly = threat instanceof MobEntity mobThreat && mobThreat.getTarget() == ally;
                double distToAlly = Math.sqrt(ally.squaredDistanceTo(threat));
                boolean closeToAlly = distToAlly <= 5.0D;

                if (!targetingAlly && !closeToAlly && !(allyLowHealth && distToAlly <= 7.0D)) {
                    continue;
                }

                double urgency = 14.0D;
                if (targetingAlly) {
                    urgency += 20.0D;
                }
                if (closeToAlly) {
                    urgency += 10.0D;
                }
                if (allyLowHealth) {
                    urgency += (1.0D - hpRatio) * 30.0D;
                }
                if (allyIsSupport) {
                    urgency += 14.0D;
                }
                if (threat instanceof HuggerEntity) {
                    urgency += 14.0D;
                }

                if (bestAlert == null || urgency > bestAlert.urgencyScore()) {
                    bestAlert = new AllyThreatAlert(ally, threat, urgency);
                }
            }
        }

        return bestAlert;
    }

    private void maintainTarget() {

        LivingEntity current = mob.getTarget();

        if (preferredTargetLockTicks > 0 && current != null && matchesAnyRule(current, true)) {
            return;
        }

        LivingEntity preferredRuleTarget = findWeightedTarget(true);
        if (preferredRuleTarget != null) {
            if (current != preferredRuleTarget) {
                setTargetSmooth(preferredRuleTarget, 25);
                preferredTargetLockTicks = 40;
            }
            return;
        }

        if (allyProtectionCooldown <= 0 && !isProtectingAlly()) {
            AllyThreatAlert allyAlert = findMostUrgentAllyThreat();
            if (allyAlert != null && isValidEnemy(allyAlert.threat())) {
                double alertDanger = computeThreatDangerScore(allyAlert.threat()) + allyAlert.urgencyScore();
                double currentDanger = (current != null && isValidEnemy(current))
                        ? computeThreatDangerScore(current)
                        : 0.0D;

                boolean shouldPeel = current == null
                        || !isValidEnemy(current)
                        || allyAlert.ally().getHealth() / allyAlert.ally().getMaxHealth() < 0.35D
                        || alertDanger > currentDanger * 1.25D;

                if (shouldPeel) {
                    protectingThreat = allyAlert.threat();
                    protectedAllyUuid = allyAlert.ally().getUuid();
                    allyProtectionTicks = ALLY_PROTECTION_DURATION;
                    setTargetSmooth(allyAlert.threat(), 20);
                    return;
                }
            }
        }

        if (isProtectingAlly() && protectingThreat != null) {
            if (current != protectingThreat) {
                setTargetSmooth(protectingThreat, 15);
            }
            return;
        }

        if (retaliationTarget instanceof PlayerEntity player
                && retaliationTicks > 0
                && isValidEnemy(player)) {

            if (current != player) {
                setTargetSmooth(player, 20);
            }

            preferredPlayer = player.getUuid();
            return;
        }

        if (current instanceof PlayerEntity player
                && isValidEnemy(player)
                && mob.squaredDistanceTo(player)
                <= 56.0D * 56.0D) {

            preferredPlayer = player.getUuid();
            return;
        }

        PlayerEntity preferred = findPreferredPlayer();

        if (preferred != null) {
            setTargetSmooth(preferred, 20);
            return;
        }

        PlayerEntity nearest = findNearestPlayer();

        if (nearest != null) {
            preferredPlayer = nearest.getUuid();
            setTargetSmooth(nearest, 20);
            return;
        }

        LivingEntity generalRuleTarget = findWeightedTarget(false);
        if (generalRuleTarget != null) {
            if (current != generalRuleTarget) {
                setTargetSmooth(generalRuleTarget, 20);
            }
            return;
        }

        if (retaliationTarget != null
                && retaliationTicks > 0
                && isValidEnemy(retaliationTarget)) {

            setTargetSmooth(retaliationTarget, 15);
            return;
        }

        if (current != null
                && isValidEnemy(current)) {

            return;
        }

        mob.setTarget(null);
        if (mob.isCastingSpell() && !shouldActWithoutPlayer()) {
            forceResetCasting();
        }
    }

    private boolean matchesAnyRule(LivingEntity candidate, boolean onlyPreferred) {
        for (WeightedTargetRule rule : targetRules) {
            if (rule.preferred() == onlyPreferred && rule.matches(this, mob, candidate)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private LivingEntity findWeightedTarget(boolean onlyPreferred) {
        if (targetRules.isEmpty()) {
            return null;
        }

        Box box = mob.getBoundingBox().expand(56.0D, 20.0D, 56.0D);
        List<LivingEntity> candidates = mob.getWorld().getEntitiesByClass(
                LivingEntity.class,
                box,
                this::isValidEnemy
        );

        if (candidates.isEmpty()) {
            return null;
        }

        List<LivingEntity> pickedEntities = new ArrayList<>();
        List<Double> pickedWeights = new ArrayList<>();
        double totalWeight = 0.0D;

        for (LivingEntity candidate : candidates) {
            double bestScoreForCandidate = 0.0D;

            for (WeightedTargetRule rule : targetRules) {
                if (rule.preferred() != onlyPreferred) {
                    continue;
                }
                if (!rule.matches(this, mob, candidate)) {
                    continue;
                }

                double distance = Math.sqrt(mob.squaredDistanceTo(candidate));
                double proximityBonus = Math.max(0.0D, 18.0D - distance);
                double dangerBonus = computeThreatDangerScore(candidate) * 0.25D;
                double score = Math.max(0.05D, rule.weight() + proximityBonus + dangerBonus);

                if (score > bestScoreForCandidate) {
                    bestScoreForCandidate = score;
                }
            }

            if (bestScoreForCandidate > 0.0D) {
                pickedEntities.add(candidate);
                pickedWeights.add(bestScoreForCandidate);
                totalWeight += bestScoreForCandidate;
            }
        }

        if (pickedEntities.isEmpty() || totalWeight <= 0.0D) {
            return null;
        }

        double roll = mob.getRandom().nextDouble() * totalWeight;
        double running = 0.0D;

        for (int i = 0; i < pickedEntities.size(); i++) {
            running += pickedWeights.get(i);
            if (roll <= running) {
                return pickedEntities.get(i);
            }
        }

        return pickedEntities.getLast();
    }

    private PlayerEntity findPreferredPlayer() {

        if (preferredPlayer == null) {
            return null;
        }

        Box box =
                mob.getBoundingBox()
                        .expand(56.0D, 20.0D, 56.0D);

        for (PlayerEntity player :
                mob.getWorld().getEntitiesByClass(
                        PlayerEntity.class,
                        box,
                        player ->
                                player.getUuid().equals(preferredPlayer)
                                        && isValidEnemy(player)
                )) {

            return player;
        }

        preferredPlayer = null;
        return null;
    }

    private PlayerEntity findNearestPlayer() {

        Box box =
                mob.getBoundingBox()
                        .expand(56.0D, 20.0D, 56.0D);

        return mob.getWorld()
                .getEntitiesByClass(
                        PlayerEntity.class,
                        box,
                        this::isValidEnemy
                )
                .stream()
                .min(
                        Comparator.comparingDouble(
                                mob::squaredDistanceTo
                        )
                )
                .orElse(null);
    }

    public boolean isValidEnemy(LivingEntity entity) {

        if (entity == null
                || entity == mob
                || !entity.isAlive()) {

            return false;
        }

        if (entity instanceof EldritchLuminaryEntity) {
            return false;
        }

        if (entity instanceof PlayerEntity player) {
            return !player.isSpectator()
                    && !player.isCreative();
        }

        AbstractTeam myTeam =
                mob.getScoreboardTeam();

        AbstractTeam targetTeam =
                entity.getScoreboardTeam();

        if (myTeam != null
                && targetTeam != null
                && myTeam.isEqual(targetTeam)) {

            return false;
        }

        return true;
    }

    public int countNearbyThreats(double range) {
        Box box = mob.getBoundingBox().expand(range, 8.0D, range);
        return mob.getWorld().getEntitiesByClass(
                LivingEntity.class,
                box,
                this::isValidEnemy
        ).size();
    }

    public boolean isOverwhelmedByTargets() {
        return countNearbyThreats(6.0D) >= 3 || countNearbyThreats(10.0D) >= 4;
    }

    private void maybeStartCombatBreak() {

        if (mob.getArchetype()
                == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {

            return;
        }

        if (combatBreakTicks > 0
                || combatBreakCooldown > 0
                || mob.isCastingSpell()) {

            return;
        }

        if (mob.getTarget() == null) {
            return;
        }

        boolean damageForcedBreak =
                damagePressure >= 65
                        && damagedRecentlyTicks > 0;

        boolean scheduledBreak =
                mob.age >= nextCombatBreakTick;

        if (!damageForcedBreak
                && !scheduledBreak) {

            return;
        }

        combatBreakTicks =
                45 + mob.getRandom().nextInt(26);

        combatBreakCooldown = 150;

        damagePressure = 0;

        nextCombatBreakTick =
                mob.age
                        + 240
                        + mob.getRandom().nextInt(141);
    }

    public boolean isCombatBreaking() {
        return combatBreakTicks > 0
                && mob.getArchetype()
                != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT;
    }

    public int getCombatBreakTicks() {
        return combatBreakTicks;
    }

    public boolean shouldActWithoutPlayer() {

        return mob.getArchetype()
                == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && findAllyNeedingSupport() != null;
    }

    public boolean shouldSeekSupport() {

        if (mob.getArchetype()
                == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {

            return false;
        }

        double healthRatio =
                mob.getHealth() / mob.getMaxHealth();

        if (healthRatio > 0.35D
                && !isCombatBreaking()) {

            return false;
        }

        EldritchLuminaryEntity support =
                findNearestSupport();

        if (support == null) {
            return false;
        }

        double supportHealth =
                support.getHealth()
                        / support.getMaxHealth();

        return supportHealth > 0.35D
                && mob.squaredDistanceTo(support)
                <= 28.0D * 28.0D;
    }

    public EldritchLuminaryEntity findNearestSupport() {

        Box box =
                mob.getBoundingBox()
                        .expand(28.0D, 12.0D, 28.0D);

        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity ->
                                entity != mob
                                        && entity.isAlive()
                                        && entity.getArchetype()
                                        == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                )
                .stream()
                .min(
                        Comparator.comparingDouble(
                                mob::squaredDistanceTo
                        )
                )
                .orElse(null);
    }

    public EldritchLuminaryEntity findAllyNeedingSupport() {

        Box box =
                mob.getBoundingBox()
                        .expand(22.0D, 12.0D, 22.0D);

        List<EldritchLuminaryEntity> allies =
                mob.getWorld()
                        .getEntitiesByClass(
                                EldritchLuminaryEntity.class,
                                box,
                                entity ->
                                        entity != mob
                                                && entity.isAlive()
                                                && entity.getHealth()
                                                < entity.getMaxHealth()
                                                * 0.90F
                        );

        return allies.stream()
                .max(
                        Comparator.comparingDouble(
                                this::supportNeedScore
                        )
                )
                .orElse(null);
    }

    private double supportNeedScore(
            EldritchLuminaryEntity ally
    ) {

        double ownRatio =
                mob.getHealth() / mob.getMaxHealth();

        double allyRatio =
                ally.getHealth()
                        / ally.getMaxHealth();

        double score =
                (1.0D - allyRatio) * 85.0D;

        if (allyRatio < ownRatio) {
            score += 25.0D;
        }

        if (allyRatio < 0.45D) {
            score += 20.0D;
        }

        if (ally.getTarget() instanceof PlayerEntity) {
            score += 10.0D;
        }

        long otherSupports =
                mob.getWorld()
                        .getEntitiesByClass(
                                EldritchLuminaryEntity.class,
                                ally.getBoundingBox().expand(18.0D),
                                other ->
                                        other != mob
                                                && other != ally
                                                && other.isAlive()
                                                && other.getArchetype()
                                                == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                        )
                        .size();

        if (allyRatio > ownRatio - 0.10D) {
            score -= otherSupports * 25.0D;
        }

        score -=
                Math.sqrt(
                        mob.squaredDistanceTo(ally)
                ) * 0.25D;

        return score;
    }

    public boolean hasNearbyLuminaryCasting() {

        Box box =
                mob.getBoundingBox()
                        .expand(18.0D);

        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity ->
                                entity != mob
                                        && entity.isAlive()
                                        && entity.isCastingSpell()
                )
                .stream()
                .findAny()
                .isPresent();
    }

    public int countNearbyLuminaries() {

        Box box =
                mob.getBoundingBox()
                        .expand(20.0D);

        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity ->
                                entity != mob
                                        && entity.isAlive()
                )
                .size();
    }

    private void updatePlayerPrediction() {

        LivingEntity target =
                mob.getTarget();

        if (!(target instanceof PlayerEntity player)
                || !player.isAlive()) {

            stableMovementTicks = 0;
            previousVelocity = Vec3d.ZERO;
            previousPreviousVelocity = Vec3d.ZERO;
            return;
        }

        Vec3d current =
                horizontal(
                        player.getVelocity()
                );

        Vec3d previous =
                horizontal(
                        previousVelocity
                );

        Vec3d previousPrevious =
                horizontal(
                        previousPreviousVelocity
                );

        boolean moving =
                current.lengthSquared() >= 0.0324D;

        boolean firstStable =
                moving
                        && directionSimilarity(
                        current,
                        previous
                ) >= 0.995D;

        boolean secondStable =
                previous.lengthSquared() >= 0.0324D
                        && directionSimilarity(
                        previous,
                        previousPrevious
                ) >= 0.995D;

        double speedDelta =
                Math.abs(
                        current.length()
                                - previous.length()
                );

        boolean speedStable =
                speedDelta <= 0.035D;

        boolean predictableGroundMovement =
                player.isOnGround();

        if (moving
                && firstStable
                && secondStable
                && speedStable
                && predictableGroundMovement) {

            stableMovementTicks++;

        } else {

            stableMovementTicks = 0;
        }

        previousPreviousVelocity =
                previousVelocity;

        previousVelocity =
                player.getVelocity();
    }

    private double directionSimilarity(
            Vec3d a,
            Vec3d b
    ) {

        if (a.lengthSquared() < 0.0001D
                || b.lengthSquared() < 0.0001D) {

            return 0.0D;
        }

        return a.normalize()
                .dotProduct(
                        b.normalize()
                );
    }

    private Vec3d horizontal(Vec3d value) {
        return new Vec3d(
                value.x,
                0.0D,
                value.z
        );
    }

    public boolean hasHighConfidencePrediction() {
        return stableMovementTicks >= 7;
    }

    public Vec3d getAimPoint(
            Spell.InstancedSpell spell,
            LivingEntity target
    ) {
        Vec3d current =
                target.getPos()
                        .add(
                                0.0D,
                                target.getStandingEyeHeight() * 0.55D,
                                0.0D
                        );

        if (spell == null
                || spell.spell() != ModSpells.FIREBALL
                || !hasHighConfidencePrediction()) {
            return current;
        }

        Vec3d velocity =
                horizontal(
                        target.getVelocity()
                );

        if (velocity.lengthSquared() < 0.0001D) {
            return current;
        }

        Vec3d predicted =
                current.add(
                        velocity.multiply(4.0D)
                );

        Vec3d offset =
                predicted.subtract(current);

        if (offset.lengthSquared() > 2.25D * 2.25D) {
            predicted =
                    current.add(
                            offset.normalize()
                                    .multiply(2.25D)
                    );
        }

        return predicted;
    }

    private void updateCastingObservation() {

        LivingEntity target =
                mob.getTarget();

        if (!(target instanceof PlayerEntity player)) {

            playerCastingObservationTicks = 0;
            playerCastingTarget = null;

            return;
        }

        if (isPlayerCasting(player)) {

            if (!Objects.equals(
                    playerCastingTarget,
                    player.getUuid()
            )) {

                playerCastingTarget =
                        player.getUuid();

                playerCastingObservationTicks = 0;
            }

            playerCastingObservationTicks =
                    Math.min(
                            20,
                            playerCastingObservationTicks + 1
                    );

        } else {

            playerCastingObservationTicks =
                    Math.max(
                            0,
                            playerCastingObservationTicks - 2
                    );

            if (playerCastingObservationTicks == 0) {
                playerCastingTarget = null;
            }
        }
    }

    public boolean isPlayerCastingWithWarning() {

        return playerCastingObservationTicks >= 10
                && mob.getTarget() instanceof PlayerEntity player
                && Objects.equals(
                playerCastingTarget,
                player.getUuid()
        );
    }

    @SuppressWarnings("unchecked")
    private boolean isPlayerCasting(
            PlayerEntity player
    ) {

        if (player instanceof SpellHost<?> host) {

            SpellDataStore data =
                    ((SpellHost<LivingEntity>) host)
                            .getSpellDataStore(player);

            if (data != null
                    && data.getSpell()
                    instanceof ChanneledSpell) {

                return true;
            }
        }

        return isSpellItemCasting(
                player.getMainHandStack()
        )
                || isSpellItemCasting(
                player.getOffHandStack()
        );
    }

    private boolean isSpellItemCasting(
            ItemStack stack
    ) {

        if (stack.isEmpty()
                || !(stack.getItem()
                instanceof SpellItem spellItem)) {

            return false;
        }

        SpellDataStore data =
                spellItem.getSpellDataStore(stack);

        return data != null
                && data.getSpell()
                instanceof ChanneledSpell;
    }

    public boolean isTargetRestricted() {

        LivingEntity target =
                mob.getTarget();

        return target != null
                && isTargetRestricted(target);
    }

    public boolean isTargetRestricted(
            LivingEntity target
    ) {

        BlockPos center =
                BlockPos.ofFloored(
                        target.getX(),
                        target.getY(),
                        target.getZ()
                );

        int blocked = 0;
        int iceBlocks = 0;

        for (Direction direction :
                Direction.Type.HORIZONTAL) {

            BlockPos side =
                    center.offset(direction);

            BlockState state =
                    mob.getWorld()
                            .getBlockState(side);

            if (!state.getCollisionShape(
                    mob.getWorld(),
                    side
            ).isEmpty()) {

                blocked++;
            }

            if (state.isOf(Blocks.ICE)
                    || state.isOf(Blocks.PACKED_ICE)
                    || state.isOf(Blocks.BLUE_ICE)) {

                iceBlocks++;
            }
        }

        return blocked >= 3
                || iceBlocks >= 2;
    }

    public boolean canUseShadowStep() {

        LivingEntity target =
                mob.getTarget();

        if (target == null
                || isTargetRestricted(target)) {

            return false;
        }

        Vec3d backwards =
                horizontal(
                        target.getRotationVector()
                );

        if (backwards.lengthSquared()
                < 0.0001D) {

            return false;
        }

        backwards =
                backwards.normalize();

        Vec3d destination =
                target.getPos()
                        .subtract(
                                backwards.multiply(2.5D)
                        );

        BlockPos foot =
                BlockPos.ofFloored(destination);

        World world =
                mob.getWorld();

        return world.getBlockState(foot)
                .getCollisionShape(
                        world,
                        foot
                )
                .isEmpty()

                && world.getBlockState(foot.up())
                .getCollisionShape(
                        world,
                        foot.up()
                )
                .isEmpty()

                && world.getBlockState(foot.down())
                .isSolidBlock(
                        world,
                        foot.down()
                );
    }

    public Spell.InstancedSpell chooseSpell() {

        if (isStunned() || isCombatBreaking()) {
            return emptySpell();
        }

        List<Spell.InstancedSpell> spells =
                mob.getAllSpellInstances();

        if (spells.isEmpty()) {
            return emptySpell();
        }

        LivingEntity target =
                mob.getTarget();

        EldritchLuminaryEntity.LuminaryArchetype archetype =
                mob.getArchetype();

        EldritchLuminaryEntity supportAlly =
                findAllyNeedingSupport();

        boolean canActWithoutPlayer =
                archetype
                        == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                        && supportAlly != null;

        if (target == null
                && !canActWithoutPlayer) {

            return emptySpell();
        }

        List<ScoredSpell> candidates =
                new ArrayList<>();

        for (Spell.InstancedSpell spell :
                spells) {

            if (spell == null
                    || spell.spell() == null
                    || spell.spell() == ModSpells.EMPTY) {

                continue;
            }

            if (!canUseSelfHealSpell(spell)) {
                continue;
            }

            if (!mob.canUseSpell(spell)) {

                if (!(spell.spell()
                        == ModSpells.LUMINARY_EMPOWER
                        && canActWithoutPlayer)) {

                    continue;
                }
            }

            double score =
                    scoreSpell(
                            spell,
                            target,
                            supportAlly,
                            archetype
                    );

            if (score > 0.0D) {
                candidates.add(
                        new ScoredSpell(
                                spell,
                                score
                        )
                );
            }
        }

        if (candidates.isEmpty()) {
            return emptySpell();
        }

        candidates.sort(
                Comparator.comparingDouble(
                        ScoredSpell::score
                ).reversed()
        );

        int candidateCount =
                Math.min(
                        4,
                        candidates.size()
                );

        double totalWeight = 0.0D;

        for (int i = 0; i < candidateCount; i++) {
            totalWeight +=
                    candidates.get(i).score();
        }

        double point =
                mob.getRandom().nextDouble()
                        * totalWeight;

        for (int i = 0; i < candidateCount; i++) {

            point -=
                    candidates.get(i).score();

            if (point <= 0.0D) {
                return candidates.get(i).spell();
            }
        }

        return candidates.getFirst().spell();
    }

    public boolean shouldRetreat() {
        if (isStunned()) {
            return false;
        }
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return mob.getHealth() / mob.getMaxHealth() <= 0.35F;
        }

        return isCombatBreaking()
                || shouldSeekSupport()
                || mob.getHealth() / mob.getMaxHealth() <= 0.28F;
    }

    public double getDesiredMinDistance() {
        return switch (mob.getArchetype()) {
            case PYROMANCER -> mob.getHealth() / mob.getMaxHealth() < 0.45D ? 11.0D : 9.0D;
            case STORM_WARDEN -> 10.0D;
            case SHADOW_SUMMONER -> 9.0D;
            case SUPPORT -> 18.0D;
            default -> 9.0D;
        };
    }

    public double getDesiredMaxDistance() {
        return switch (mob.getArchetype()) {
            case PYROMANCER -> mob.getHealth() / mob.getMaxHealth() < 0.45D ? 21.0D : 18.0D;
            case STORM_WARDEN -> 21.0D;
            case SHADOW_SUMMONER -> 17.0D;
            case SUPPORT -> 28.0D;
            default -> 18.0D;
        };
    }

    private record ScoredSpell(
            Spell.InstancedSpell spell,
            double score
    ) {
    }

    private double scoreSpell(
            Spell.InstancedSpell spell,
            LivingEntity target,
            EldritchLuminaryEntity supportAlly,
            EldritchLuminaryEntity.LuminaryArchetype archetype
    ) {

        double score =
                Math.max(
                        0.1D,
                        mob.getSpellWeight(spell)
                );

        double selfHealth =
                mob.getHealth()
                        / mob.getMaxHealth();

        double distance =
                target == null
                        ? 0.0D
                        : mob.distanceTo(target);

        boolean restricted =
                target != null
                        && isTargetRestricted(target);

        boolean overwhelmed =
                isOverwhelmedByTargets();

        boolean protecting =
                isProtectingAlly();

        boolean playerCasting =
                target instanceof PlayerEntity
                        && isPlayerCastingWithWarning();

        boolean playerBuffed =
                target instanceof PlayerEntity
                        && hasImportantBeneficialEffects(
                        (PlayerEntity) target
                );

        boolean nearbyCaster =
                hasNearbyLuminaryCasting();

        Identifier id =
                mob.getSpellId(spell);

        if (Objects.equals(
                id,
                lastSpell
        )) {

            score *= 0.20D;
        }

        if (Objects.equals(
                id,
                previousSpell
        )) {

            score *= 0.55D;
        }

        float weakness = getWeaknessRatio();
        if (weakness > 0.0F) {
            if (isHighImpactSpell(spell)) {
                score *= (1.0D - (MAX_HIGH_IMPACT_PENALTY * weakness));
            }
            if (isSelfHealSpell(spell)) {
                score *= (1.0D - (MAX_SELF_HEAL_PENALTY * weakness));
            }
        }

        if (overwhelmed && isCrowdControlSpell(spell)) {
            score += 55.0D;
        }

        if (protecting) {
            if (spell.spell() == ModSpells.LUMINARY_EMPOWER
                    || spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH
                    || spell.spell() == ModSpells.WIND_TORNADO
                    || spell.spell() == ModSpells.ICE_BLOCK) {
                score += 20.0D;
            }
        }

        if (spell.spell() == ModSpells.DISSPELL) {

            if (!playerCasting) {
                return 0.0D;
            }

            score += 60.0D;
        }

        if (spell.spell() == ModSpells.PURGE_BOLT) {

            if (!playerBuffed) {
                score *= 0.05D;
            } else {
                score += 45.0D;
            }
        }

        if (spell.spell() == ModSpells.SHADOW_STEP) {

            if (!canUseShadowStep()) {
                return 0.0D;
            }
        }

        if (spell.spell()
                == ModSpells.LUMINARY_EMPOWER) {

            if (supportAlly == null) {
                return 0.0D;
            }

            score += 28.0D;

            double allyHealth =
                    supportAlly.getHealth()
                            / supportAlly.getMaxHealth();

            if (allyHealth < 0.45D) {
                score += 20.0D;
            }

            if (supportAlly.getTarget()
                    instanceof PlayerEntity) {

                score += 10.0D;
            }
        }

        if (archetype
                == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && supportAlly != null
                && isDamageSpell(spell)) {

            score *= 0.50D;
        }

        if (selfHealth < 0.30D) {

            if (spell.spell() == ModSpells.LIFE_STEAL && canUseSelfHealSpell(spell)) {
                score += 22.0D;
            }

            if (spell.spell() == ModSpells.TRIGGERED_POTION && canUseSelfHealSpell(spell)) {
                score += 20.0D;
            }

            if (spell.spell() == ModSpells.ICE_BLOCK) {
                score += 24.0D;
            }

            if (spell.spell() == ModSpells.MIST_VEIL) {
                score += 20.0D;
            }

            if (spell.spell()
                    == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell()
                    == ModSpells.STORM_PUSH) {

                score += 18.0D;
            }
        }

        if (shouldSeekSupport()) {

            if (spell.spell()
                    == ModSpells.SHADOW_STEP
                    && canUseShadowStep()) {

                score += 8.0D;
            }

            if (spell.spell()
                    == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell()
                    == ModSpells.STORM_PUSH
                    || spell.spell()
                    == ModSpells.WIND_TORNADO) {

                score += 12.0D;
            }

            if (isDamageSpell(spell)) {
                score *= 0.65D;
            }
        }

        if (restricted) {

            if (trappedPressureCooldown > 0
                    && isDamageSpell(spell)) {

                score *= 0.28D;
            }

            if (isHardControlSpell(spell) && !overwhelmed) {

                if (trappedPressureCooldown > 0) {
                    return 0.0D;
                }

                score *= 0.60D;
            }

            if (spell.spell()
                    == ModSpells.SHADOW_STEP) {

                return 0.0D;
            }

            if (spell.spell()
                    == ModSpells.FIREBALL
                    || spell.spell()
                    == ModSpells.LIGHTNING_STRIKE
                    || spell.spell()
                    == ModSpells.ABYSSAL_SHARDS) {

                score += 8.0D;
            }
        }

        if (distance <= 4.5D) {

            if (spell.spell()
                    == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell()
                    == ModSpells.STORM_PUSH
                    || spell.spell()
                    == ModSpells.WIND_TORNADO) {

                score += 24.0D;
            }

            if (spell.spell()
                    == ModSpells.FLAME_BURST
                    || spell.spell()
                    == ModSpells.DRAGONS_BREATH) {

                score += 14.0D;
            }

            if (spell.spell()
                    == ModSpells.SHADOW_STEP
                    && canUseShadowStep()) {

                score += 14.0D;
            }
        }

        if (distance >= 18.0D) {

            if (spell.spell() == ModSpells.FIREBALL) {
                score += 12.0D;
            }

            if (spell.spell()
                    == ModSpells.DRAGON_FIREBALL) {

                score += 16.0D;
            }

            if (spell.spell()
                    == ModSpells.LIGHTNING_STRIKE) {

                score += 12.0D;
            }

            if (spell.spell()
                    == ModSpells.SHULKER_BULLET) {

                score += 8.0D;
            }
        }

        if (target != null) {
            if (spell.spell() == ModSpells.FIREBALL
                    && hasHighConfidencePrediction()) {

                score += 8.0D;
            }
        }

        if (target != null
                && retaliationTarget == target
                && retaliationTicks > 0) {

            score +=
                    target instanceof PlayerEntity
                            ? 12.0D
                            : 6.0D;

            if (distance <= 5.0D
                    && (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH)) {

                score += 10.0D;
            }
        }

        switch (archetype) {

            case PYROMANCER -> {

                if (spell.spell()
                        == ModSpells.FIREBALL) {

                    score += 7.0D;
                }

                if (spell.spell()
                        == ModSpells.FIRE_STORM) {

                    score += 8.0D;
                }

                if (spell.spell()
                        == ModSpells.BLAZE_STORM) {

                    score += 7.0D;
                }

                if (spell.spell()
                        == ModSpells.DRAGONS_BREATH) {

                    score += 5.0D;
                }

                if (spell.spell()
                        == ModSpells.GEYSER_STEP) {

                    score += 4.0D;
                }
            }

            case STORM_WARDEN -> {

                if (spell.spell()
                        == ModSpells.EARTH_SPIKE_LINE) {

                    score += 8.0D;
                }

                if (spell.spell()
                        == ModSpells.WIND_TORNADO) {

                    score += 8.0D;
                }

                if (spell.spell()
                        == ModSpells.LOCALIZED_STORM_PUSH) {

                    score += 8.0D;
                }

                if (spell.spell()
                        == ModSpells.FROST_REFLEX) {

                    score += 8.0D;
                }

                if (spell.spell()
                        == ModSpells.TEMPESTS_CALL) {

                    score += 6.0D;
                }
            }

            case SHADOW_SUMMONER -> {

                if (spell.spell()
                        == ModSpells.ELDRITCH_TETHER) {

                    score += 10.0D;
                }

                if (spell.spell()
                        == ModSpells.ABYSSAL_SHARDS) {

                    score += 7.0D;
                }

                if (spell.spell()
                        == ModSpells.SHADOW_STEP
                        && canUseShadowStep()) {

                    score += 10.0D;
                }

                if (spell.spell()
                        == ModSpells.RAISE_UNDEAD
                        && countNearbySummons() == 0) {

                    score += 12.0D;
                }

                if (spell.spell()
                        == ModSpells.PURGE_BOLT
                        && playerBuffed) {

                    score += 16.0D;
                }
            }

            case SUPPORT -> {

                if (spell.spell()
                        == ModSpells.LUMINARY_EMPOWER) {

                    score += 28.0D;
                }

                if (spell.spell()
                        == ModSpells.TRIGGERED_POTION
                        && selfHealth < 0.75D) {

                    score += 22.0D;
                }

                if (spell.spell()
                        == ModSpells.ICE_BLOCK
                        && selfHealth < 0.72D) {

                    score += 22.0D;
                }

                if (spell.spell()
                        == ModSpells.SHADOW_STEP
                        && selfHealth < 0.70D
                        && canUseShadowStep()) {

                    score += 18.0D;
                }

                if (spell.spell()
                        == ModSpells.LOCALIZED_STORM_PUSH
                        && distance < 8.0D) {

                    score += 18.0D;
                }
            }

            default -> {
            }
        }

        if (comboTicks > 0 && lastSpell != null) {

            Spell last =
                    ModRegistries.SPELL.get(lastSpell);

            if (last == ModSpells.LOCALIZED_STORM_PUSH
                    || last == ModSpells.STORM_PUSH) {

                if (spell.spell()
                        == ModSpells.FIREBALL
                        || spell.spell()
                        == ModSpells.LIGHTNING_STRIKE
                        || spell.spell()
                        == ModSpells.ABYSSAL_SHARDS) {

                    score += 18.0D;
                }
            }

            if (last == ModSpells.FIREBALL) {

                if (spell.spell()
                        == ModSpells.FLAME_BURST
                        || spell.spell()
                        == ModSpells.BLAZE_STORM
                        || spell.spell()
                        == ModSpells.FIRE_STORM) {

                    score += 16.0D;
                }
            }

            if (last == ModSpells.ICE_BLOCK
                    || last == ModSpells.EARTH_SPIKE_LINE) {

                if (spell.spell()
                        == ModSpells.LIGHTNING_STRIKE
                        || spell.spell()
                        == ModSpells.FIREBALL) {

                    score += 16.0D;
                }
            }

            if (last == ModSpells.ELDRITCH_TETHER) {

                if (spell.spell()
                        == ModSpells.ABYSSAL_SHARDS
                        || spell.spell()
                        == ModSpells.SHULKER_BULLET) {

                    score += 20.0D;
                }
            }

            if (last == ModSpells.ELDRITCH_ILLUSION
                    && spell.spell()
                    == ModSpells.SHADOW_STEP
                    && canUseShadowStep()) {

                score += 20.0D;
            }

            if (last == ModSpells.RAISE_UNDEAD
                    && spell.spell()
                    == ModSpells.LUMINARY_EMPOWER) {

                score += 16.0D;
            }

            if (last == ModSpells.LOCALIZED_STORM_PUSH
                    && spell.spell()
                    == ModSpells.DRAGONS_BREATH) {

                score += 10.0D;
            }
        }

        if (nearbyCaster
                && isHighImpactSpell(spell)) {

            score *= 0.45D;
        }

        if (countNearbyLuminaries() >= 3
                && isHighImpactSpell(spell)) {

            score *= 0.65D;
        }

        if (hardControlCooldown > 0
                && isHardControlSpell(spell)
                && !overwhelmed
                && !protecting) {

            score = 0.0D;
        }

        return score;
    }

    private boolean isCrowdControlSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.STORM_PUSH
                || spell.spell() == ModSpells.WIND_TORNADO
                || spell.spell() == ModSpells.FLAME_BURST
                || spell.spell() == ModSpells.DRAGONS_BREATH
                || spell.spell() == ModSpells.FIRE_STORM
                || spell.spell() == ModSpells.BLAZE_STORM;
    }

    private boolean hasImportantBeneficialEffects(
            PlayerEntity player
    ) {

        return player.hasStatusEffect(
                StatusEffects.REGENERATION
        )
                || player.hasStatusEffect(
                StatusEffects.RESISTANCE
        )
                || player.hasStatusEffect(
                StatusEffects.ABSORPTION
        )
                || player.hasStatusEffect(
                StatusEffects.STRENGTH
        )
                || player.hasStatusEffect(
                StatusEffects.SPEED
        )
                || player.hasStatusEffect(
                StatusEffects.FIRE_RESISTANCE
        )
                || player.hasStatusEffect(
                StatusEffects.HASTE
        )
                || player.hasStatusEffect(
                StatusEffects.JUMP_BOOST
        )
                || player.hasStatusEffect(
                StatusEffects.WATER_BREATHING
        )
                || player.hasStatusEffect(
                StatusEffects.NIGHT_VISION
        )
                || player.hasStatusEffect(
                StatusEffects.INVISIBILITY
        )
                || player.hasStatusEffect(
                StatusEffects.SLOW_FALLING
        )
                || player.hasStatusEffect(
                StatusEffects.CONDUIT_POWER
        )
                || player.hasStatusEffect(
                StatusEffects.DOLPHINS_GRACE
        )
                || player.hasStatusEffect(
                StatusEffects.LUCK
        );
    }

    private boolean isDamageSpell(
            Spell.InstancedSpell spell
    ) {

        return spell.spell()
                != ModSpells.LUMINARY_EMPOWER

                && spell.spell()
                != ModSpells.TRIGGERED_POTION

                && spell.spell()
                != ModSpells.POTION

                && spell.spell()
                != ModSpells.ICE_BLOCK

                && spell.spell()
                != ModSpells.MIST_VEIL;
    }

    private boolean isHardControlSpell(
            Spell.InstancedSpell spell
    ) {

        return spell.spell()
                == ModSpells.STORM_PUSH

                || spell.spell()
                == ModSpells.LOCALIZED_STORM_PUSH

                || spell.spell()
                == ModSpells.WIND_TORNADO

                || spell.spell()
                == ModSpells.EARTH_SPIKE_LINE

                || spell.spell()
                == ModSpells.ICE_BLOCK;
    }

    private boolean isHighImpactSpell(
            Spell.InstancedSpell spell
    ) {

        return spell.spell()
                == ModSpells.FIRE_STORM

                || spell.spell()
                == ModSpells.BLAZE_STORM

                || spell.spell()
                == ModSpells.DRAGON_FIREBALL

                || spell.spell()
                == ModSpells.TEMPESTS_CALL

                || spell.spell()
                == ModSpells.CREEPER_WALL_EXPLOSIVE_TRAP

                || spell.spell()
                == ModSpells.RAISE_UNDEAD;
    }

    private int countNearbySummons() {

        Box box =
                mob.getBoundingBox()
                        .expand(16.0D);

        return mob.getWorld()
                .getOtherEntities(
                        mob,
                        box,
                        entity ->
                                entity instanceof LivingEntity living
                                        && !(living instanceof PlayerEntity)
                                        && !(living instanceof EldritchLuminaryEntity)
                )
                .size();
    }

    public void onSpellCast(
            Spell.InstancedSpell spell
    ) {

        if (spell == null
                || spell.spell() == null
                || spell.spell() == ModSpells.EMPTY) {

            return;
        }

        if (mob.getArchetype() != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && isSelfHealSpell(spell)) {
            selfHealUses++;
            selfHealCooldownTicks = getExtraSelfHealCooldownTicks();
        }

        previousSpell =
                lastSpell;

        lastSpell =
                mob.getSpellId(spell);

        comboTicks = 80;
        ticksSinceSpell = 0;
        castingWatchdogTicks = 0;

        if (isHardControlSpell(spell)) {
            hardControlCooldown = 44;
        }

        if (isTargetRestricted()
                && isDamageSpell(spell)) {

            trappedPressureCooldown = 60;
        }
    }

    private Spell.InstancedSpell emptySpell() {

        return new Spell.InstancedSpell(
                ModSpells.EMPTY,
                GrabBag.empty()
        );
    }

    public Identifier getLastSpell() {
        return lastSpell;
    }

    public Identifier getPreviousSpell() {
        return previousSpell;
    }
}