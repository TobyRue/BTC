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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

public class EldritchLuminaryBrain {

    private static final Logger LOGGER = LoggerFactory.getLogger("EldritchLuminaryBrainDebug");

    public static boolean DEBUG_FOCUS = false;
    private int debugCooldownTicks = 0;

    private int lastObservedGlobalDelay = -1;
    private int unchangedDelayTicks = 0;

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
            double urgencyScore,
            String reason
    ) {
    }

    private final EldritchLuminaryEntity mob;
    private final List<WeightedTargetRule> targetRules = new ArrayList<>();

    private LivingEntity retaliationTarget;
    private int retaliationTicks;

    @Nullable
    private LivingEntity lastAttacker;
    private int underAttackTicks;

    @Nullable
    private LivingEntity protectingThreat;
    @Nullable
    private UUID protectedAllyUuid;
    private int allyProtectionTicks;
    private int allyProtectionCooldown;
    private int targetSwitchCooldown;
    private String lastTargetDecision = "init";
    private String lastSpellDecision = "none";

    private static final int ALLY_PROTECTION_DURATION = 100;
    private static final int ALLY_PROTECTION_COOLDOWN = 15;
    private static final int MAX_ACTIVE_PROTECTORS = 4;

    private static final int MAX_WEAKEN_HITS = 16;
    private static final float MAX_CAST_DELAY_BONUS = 0.05F;
    private static final double MAX_HIGH_IMPACT_PENALTY = 0.08D;
    private static final double MAX_SELF_HEAL_PENALTY = 0.35D;
    private static final int BASE_SELF_HEAL_PENALTY_TICKS = 110;
    private static final int MAX_EXTRA_SELF_HEAL_COOLDOWN = 280;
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
    private static final int MAX_STUN_TICKS = 8;
    private static final int STUN_IMMUNITY_DURATION = 150;

    private int preferredTargetLockTicks;

    private int castingWatchdogTicks;
    private static final int MAX_CAST_TICKS = 100;

    private Vec3d previousVelocity = Vec3d.ZERO;
    private Vec3d previousPreviousVelocity = Vec3d.ZERO;
    private int stableMovementTicks;

    private int playerCastingObservationTicks;
    private UUID playerCastingTarget;

    public EldritchLuminaryBrain(EldritchLuminaryEntity mob) {
        this.mob = mob;
        this.nextCombatBreakTick = 480 + mob.getRandom().nextInt(240);
        initTargetRules();
    }

    protected void initTargetRules() {
        addPreferredTargetRule(
                HuggerEntity.class,
                80.0D,
                32.0D,
                (brain, mob, hugger) -> hugger.isAlive() && brain.isProvokedOrThreateningLuminary(hugger),
                null
        );

        addTargetRule(
                LivingEntity.class,
                20.0D,
                24.0D,
                (brain, mob, candidate) -> !(candidate instanceof PlayerEntity)
                        && brain.damagedRecentlyTicks > 0
                        && brain.isProvokedOrThreateningLuminary(candidate),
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
        int currentDelay = mob.getGlobalCastDelay();
        if (currentDelay > 0 && currentDelay == lastObservedGlobalDelay) {
            unchangedDelayTicks++;
        } else {
            lastObservedGlobalDelay = currentDelay;
            unchangedDelayTicks = 0;
        }

        if (retaliationTicks > 0) {
            retaliationTicks--;
        } else {
            retaliationTarget = null;
        }

        if (underAttackTicks > 0) {
            underAttackTicks--;
            if (underAttackTicks == 0) {
                lastAttacker = null;
            }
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

        if (debugCooldownTicks > 0) {
            debugCooldownTicks--;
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

        if (damagePressure > 0) {
            damagePressure = Math.max(0, damagePressure - 3);
        }

        ticksSinceSpell++;

        maintainTarget();
        updateCastingSafetyWatchdog();
        updatePlayerPrediction();
        updateCastingObservation();
        maybeStartCombatBreak();

        if (DEBUG_FOCUS && !mob.getWorld().isClient() && debugCooldownTicks <= 0) {
            dumpFocusDiagnostics("periodic");
            debugCooldownTicks = 40;
        }

        if (decisionCooldown <= 0) {
            decisionCooldown = 5;
        }
    }

    public boolean isGlobalDelayStalled() {
        return mob.getGlobalCastDelay() > 0 && unchangedDelayTicks >= 20;
    }

    public void dumpFocusDiagnostics(String trigger) {
        LivingEntity currentTarget = mob.getTarget();
        String targetDesc = currentTarget == null
                ? "NONE"
                : currentTarget.getName().getString() + "(dist=" + String.format("%.1f", mob.distanceTo(currentTarget)) + ")";

        List<String> allySummary = new ArrayList<>();
        for (EldritchLuminaryEntity ally : getNearbyAllies(38.0D, 16.0D)) {
            LivingEntity at = ally.getTarget();
            String atName = at == null ? "NONE" : at.getName().getString();
            EldritchLuminaryBrain ab = ally.getLuminaryBrain();
            String lastAtk = (ab != null && ab.lastAttacker != null && ab.underAttackTicks > 0)
                    ? ab.lastAttacker.getName().getString() + "(" + ab.underAttackTicks + "t)"
                    : "none";
            allySummary.add(ally.getArchetype().getName() + "#" + ally.getId()
                    + "[hp=" + (int) ally.getHealth() + "/" + (int) ally.getMaxHealth()
                    + ",tgt=" + atName
                    + ",atkBy=" + lastAtk + "]");
        }

        LOGGER.info(
                "[{}] Luminary#{}({}) hp={}/{} coord={} spells={} globalDelay={} stall={} stun={} break={} protCooldown={} switchCooldown={} target={} targetReason={} spellReason={} allies={}",
                trigger,
                mob.getId(),
                mob.getArchetype().getName(),
                (int) mob.getHealth(),
                (int) mob.getMaxHealth(),
                mob.isCoordinated(),
                mob.getAllSpellInstances().size(),
                mob.getGlobalCastDelay(),
                unchangedDelayTicks,
                stunTicks,
                combatBreakTicks,
                allyProtectionCooldown,
                targetSwitchCooldown,
                targetDesc,
                lastTargetDecision,
                lastSpellDecision,
                allySummary
        );
    }

    public boolean isActivelyAttackedBy(@Nullable LivingEntity entity) {
        return underAttackTicks > 0
                && lastAttacker != null
                && lastAttacker.isAlive()
                && Objects.equals(lastAttacker, entity);
    }

    public boolean isAnyAllyUnderAttack() {
        for (EldritchLuminaryEntity ally : getNearbyAllies(38.0D, 16.0D)) {
            EldritchLuminaryBrain allyBrain = ally.getLuminaryBrain();
            if (allyBrain != null && allyBrain.underAttackTicks > 0 && allyBrain.lastAttacker != null && allyBrain.lastAttacker.isAlive()) {
                return true;
            }
        }
        return false;
    }

    public boolean isProvokedOrThreateningLuminary(LivingEntity entity) {
        if (entity == null || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof PlayerEntity player) {
            return !player.isSpectator() && !player.isCreative();
        }
        if (isActivelyAttackedBy(entity) || (retaliationTarget == entity && retaliationTicks > 0)) {
            return true;
        }
        if (entity instanceof MobEntity mobThreat) {
            LivingEntity mobTarget = mobThreat.getTarget();
            if (mobTarget == mob || mobTarget instanceof EldritchLuminaryEntity) {
                return true;
            }
        }
        for (EldritchLuminaryEntity ally : getNearbyAllies(38.0D, 16.0D)) {
            EldritchLuminaryBrain allyBrain = ally.getLuminaryBrain();
            if (allyBrain != null && allyBrain.isActivelyAttackedBy(entity)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasSupportNearby() {
        return findNearestSupport() != null;
    }

    public float getWeaknessRatio() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return 0.0F;
        }
        float hitRatio = Math.min(1.0F, hitsTakenAfterSupport / (float) MAX_WEAKEN_HITS);
        float hpLossRatio = Math.max(0.0F, 1.0F - (mob.getHealth() / Math.max(1.0F, mob.getMaxHealth())));
        if (hasSupportNearby()) {
            return Math.min(1.0F, (hitRatio * 0.35F) + (hpLossRatio * 0.25F));
        }
        return Math.min(1.0F, Math.max(hitRatio * 0.65F, hpLossRatio * 0.65F));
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
        int hitPenalty = Math.round(getWeaknessRatio() * 80.0F);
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

    public boolean isProtectingSupport() {
        if (!isProtectingAlly() || protectedAllyUuid == null) {
            return false;
        }
        EldritchLuminaryEntity support = findNearestSupport();
        return support != null && support.getUuid().equals(protectedAllyUuid);
    }

    public void onDamaged(DamageSource source) {
        Entity attacker = source.getAttacker();

        damagePressure = Math.min(100, damagePressure + 8);
        damagedRecentlyTicks = 100;

        if (mob.getArchetype() != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            hitsTakenAfterSupport = Math.min(MAX_WEAKEN_HITS, hitsTakenAfterSupport + 1);
        }

        if (stunTicks <= 0 && stunImmunityTicks <= 0 && damagePressure >= 95) {
            stunTicks = Math.min(MAX_STUN_TICKS, 4 + mob.getRandom().nextInt(4));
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

        this.lastAttacker = living;
        this.underAttackTicks = 200;
        this.retaliationTarget = living;
        this.retaliationTicks = living instanceof PlayerEntity ? 240 : (living instanceof HuggerEntity ? 160 : 140);

        if (living instanceof PlayerEntity player) {
            preferredPlayer = player.getUuid();
            setTargetSmooth(player, 5, true, "damaged_by_player");
            return;
        }

        LivingEntity current = mob.getTarget();
        if (current instanceof PlayerEntity && isValidEnemy(current)) {
            return;
        }

        setTargetSmooth(living, 5, true, "damaged_by_non_player");
    }

    private void setTargetSmooth(LivingEntity newTarget, int switchCooldownTicks, boolean urgentAssist, String reason) {
        LivingEntity current = mob.getTarget();
        if (current == newTarget) {
            lastTargetDecision = reason + "(same)";
            return;
        }
        if (!urgentAssist && current != null && current.isAlive() && targetSwitchCooldown > 0 && isValidEnemy(current)) {
            double currentDanger = computeThreatDangerScore(current);
            double newDanger = computeThreatDangerScore(newTarget);
            if (newDanger < currentDanger * 1.15D) {
                lastTargetDecision = "blocked_by_switch_cooldown(" + targetSwitchCooldown + "t," + reason + ")";
                return;
            }
        }
        mob.setTarget(newTarget);
        mob.setAttacking(true);
        this.targetSwitchCooldown = switchCooldownTicks;
        lastTargetDecision = reason;
    }

    public double computeThreatDangerScore(LivingEntity candidate) {
        if (!isValidEnemy(candidate)) {
            return 0.0D;
        }

        double danger = 15.0D;
        double distance = Math.sqrt(mob.squaredDistanceTo(candidate));
        danger += Math.max(0.0D, 24.0D - distance);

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
            danger += 28.0D;
            if (isPlayerCasting(player)) {
                danger += 30.0D;
            }
            if (hasImportantBeneficialEffects(player)) {
                danger += 14.0D;
            }
            if (Objects.equals(player.getUuid(), preferredPlayer)) {
                danger += 12.0D;
            }
            if (distance < 8.0D) {
                danger += 12.0D;
            }
        } else {
            double maxHp = Math.max(1.0D, candidate.getMaxHealth());
            danger += Math.min(16.0D, maxHp * 0.3D);
        }

        if (retaliationTarget == candidate && retaliationTicks > 0) {
            danger += 20.0D;
        }

        AllyThreatAlert allyAlert = findMostUrgentAllyThreat();
        if (allyAlert != null && allyAlert.threat() == candidate) {
            danger += allyAlert.urgencyScore();
        }

        return danger;
    }

    private int countLuminariesAlreadyTargeting(LivingEntity threat) {
        Box box = threat.getBoundingBox().expand(44.0D, 16.0D, 44.0D);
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
        Box allyBox = mob.getBoundingBox().expand(42.0D, 18.0D, 42.0D);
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
            EldritchLuminaryBrain allyBrain = ally.getLuminaryBrain();
            double hpRatio = ally.getHealth() / ally.getMaxHealth();
            boolean allyLowHealth = hpRatio < 0.75D;
            boolean allyIsSupport = ally.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT;

            double scanRadius = allyIsSupport ? 34.0D : 24.0D;
            Box threatBox = ally.getBoundingBox().expand(scanRadius, 14.0D, scanRadius);
            List<LivingEntity> threatsNearAlly = mob.getWorld().getEntitiesByClass(
                    LivingEntity.class,
                    threatBox,
                    enemy -> isValidEnemy(enemy)
                            && mob.squaredDistanceTo(enemy) <= 56.0D * 56.0D
            );

            for (LivingEntity threat : threatsNearAlly) {
                int existingProtectors = countLuminariesAlreadyTargeting(threat);
                int maxProtectors = allyIsSupport ? 4 : MAX_ACTIVE_PROTECTORS;
                if (existingProtectors >= maxProtectors) {
                    continue;
                }

                boolean activelyAttackingAlly = allyBrain != null && allyBrain.isActivelyAttackedBy(threat);
                boolean targetingAlly = threat instanceof MobEntity mobThreat && mobThreat.getTarget() == ally;
                boolean playerNearAlly = threat instanceof PlayerEntity
                        && ally.squaredDistanceTo(threat) <= (allyIsSupport ? 28.0D * 28.0D : 16.0D * 16.0D);
                double distToAlly = Math.sqrt(ally.squaredDistanceTo(threat));
                boolean closeToAlly = distToAlly <= (allyIsSupport ? 14.0D : 8.0D);

                if (!(threat instanceof PlayerEntity) && !activelyAttackingAlly && !targetingAlly) {
                    continue;
                }

                if (!activelyAttackingAlly && !targetingAlly && !closeToAlly && !playerNearAlly && !(allyLowHealth && distToAlly <= 16.0D)) {
                    continue;
                }

                double urgency = 24.0D;
                if (activelyAttackingAlly) urgency += 45.0D;
                if (targetingAlly) urgency += 24.0D;
                if (closeToAlly) urgency += 14.0D;
                if (playerNearAlly) urgency += 16.0D;
                if (allyLowHealth) urgency += (1.0D - hpRatio) * 35.0D;
                if (allyIsSupport) {
                    urgency += 45.0D;
                    if (activelyAttackingAlly || hpRatio < 0.95D) {
                        urgency += 30.0D;
                    }
                }
                if (threat instanceof HuggerEntity) {
                    urgency += 14.0D;
                }

                String reason = "ally#" + ally.getId()
                        + "(atk=" + activelyAttackingAlly
                        + ",near=" + String.format("%.1f", distToAlly)
                        + ",prot=" + existingProtectors + "/" + maxProtectors + ")";

                if (bestAlert == null || urgency > bestAlert.urgencyScore()) {
                    bestAlert = new AllyThreatAlert(ally, threat, urgency, reason);
                }
            }
        }

        return bestAlert;
    }

    private void maintainTarget() {
        LivingEntity current = mob.getTarget();

        AllyThreatAlert allyAlert = findMostUrgentAllyThreat();
        if (allyAlert != null && isValidEnemy(allyAlert.threat())) {
            protectingThreat = allyAlert.threat();
            protectedAllyUuid = allyAlert.ally().getUuid();
            allyProtectionTicks = ALLY_PROTECTION_DURATION;
            if (allyAlert.threat() instanceof PlayerEntity player) {
                preferredPlayer = player.getUuid();
            }
            setTargetSmooth(allyAlert.threat(), 5, true, "ally_alert:" + allyAlert.reason());
            return;
        }

        if (isProtectingAlly() && protectingThreat != null) {
            if (current != protectingThreat) {
                setTargetSmooth(protectingThreat, 5, true, "protecting_ally");
            } else {
                lastTargetDecision = "protecting_ally(" + allyProtectionTicks + "t)";
            }
            return;
        }

        if (preferredTargetLockTicks > 0 && current != null && matchesAnyRule(current, true)) {
            lastTargetDecision = "preferred_lock(" + preferredTargetLockTicks + "t)";
            return;
        }

        LivingEntity preferredRuleTarget = findWeightedTarget(true);
        if (preferredRuleTarget != null) {
            if (current != preferredRuleTarget) {
                setTargetSmooth(preferredRuleTarget, 8, true, "preferred_rule");
                preferredTargetLockTicks = 40;
            } else {
                lastTargetDecision = "preferred_rule(same)";
            }
            return;
        }

        if (retaliationTarget != null
                && retaliationTicks > 0
                && isValidEnemy(retaliationTarget)) {
            if (current != retaliationTarget) {
                setTargetSmooth(retaliationTarget, 5, true, retaliationTarget instanceof PlayerEntity ? "retaliate_player" : "retaliate_other");
            } else {
                lastTargetDecision = (retaliationTarget instanceof PlayerEntity ? "retaliate_player(" : "retaliate_other(") + retaliationTicks + "t)";
            }
            if (retaliationTarget instanceof PlayerEntity player) {
                preferredPlayer = player.getUuid();
            }
            return;
        }

        if (current != null
                && isValidEnemy(current)
                && mob.squaredDistanceTo(current) <= 56.0D * 56.0D) {
            if (current instanceof PlayerEntity player) {
                preferredPlayer = player.getUuid();
            }
            mob.setAttacking(true);
            lastTargetDecision = "keep_current_target";
            return;
        }

        PlayerEntity preferred = findPreferredPlayer();
        if (preferred != null) {
            setTargetSmooth(preferred, 5, true, "preferred_player");
            return;
        }

        PlayerEntity nearestPlayer = findNearestPlayer();
        if (nearestPlayer != null) {
            preferredPlayer = nearestPlayer.getUuid();
            setTargetSmooth(nearestPlayer, 5, true, "nearest_player");
            return;
        }

        LivingEntity generalRuleTarget = findWeightedTarget(false);
        if (generalRuleTarget != null) {
            if (current != generalRuleTarget) {
                setTargetSmooth(generalRuleTarget, 5, true, "general_rule");
            } else {
                lastTargetDecision = "general_rule(same)";
            }
            return;
        }

        mob.setTarget(null);
        mob.setAttacking(false);
        lastTargetDecision = "no_valid_enemy_in_56m";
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

        Box box = mob.getBoundingBox().expand(56.0D, 20.0D, 56.0D);
        for (PlayerEntity player : mob.getWorld().getEntitiesByClass(
                PlayerEntity.class,
                box,
                player -> player.getUuid().equals(preferredPlayer) && isValidEnemy(player)
        )) {
            return player;
        }

        preferredPlayer = null;
        return null;
    }

    private PlayerEntity findNearestPlayer() {
        Box box = mob.getBoundingBox().expand(56.0D, 20.0D, 56.0D);
        return mob.getWorld()
                .getEntitiesByClass(PlayerEntity.class, box, this::isValidEnemy)
                .stream()
                .min(Comparator.comparingDouble(mob::squaredDistanceTo))
                .orElse(null);
    }

    public boolean isValidEnemy(LivingEntity entity) {
        if (entity == null || entity == mob || !entity.isAlive()) {
            return false;
        }

        if (entity instanceof EldritchLuminaryEntity) {
            return false;
        }

        AbstractTeam myTeam = mob.getScoreboardTeam();
        AbstractTeam targetTeam = entity.getScoreboardTeam();
        if (myTeam != null && targetTeam != null && myTeam.isEqual(targetTeam)) {
            return false;
        }

        if (entity instanceof PlayerEntity player) {
            return !player.isSpectator() && !player.isCreative();
        }

        return isProvokedOrThreateningLuminary(entity);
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

    public boolean hasAllyInLineOfFire(LivingEntity target) {
        if (target == null) {
            return false;
        }

        Vec3d start = mob.getPos().add(0.0D, mob.getStandingEyeHeight(), 0.0D);
        Vec3d end = target.getPos().add(0.0D, target.getStandingEyeHeight() * 0.55D, 0.0D);
        Vec3d segment = end.subtract(start);
        double lengthSq = segment.lengthSquared();
        if (lengthSq < 1.0D) {
            return false;
        }

        Box searchBox = mob.getBoundingBox().union(target.getBoundingBox()).expand(2.2D);
        List<EldritchLuminaryEntity> allies = mob.getWorld().getEntitiesByClass(
                EldritchLuminaryEntity.class,
                searchBox,
                ally -> ally != mob && ally.isAlive()
        );

        for (EldritchLuminaryEntity ally : allies) {
            Vec3d allyCenter = ally.getPos().add(0.0D, ally.getHeight() * 0.5D, 0.0D);
            double t = allyCenter.subtract(start).dotProduct(segment) / lengthSq;
            if (t <= 0.08D || t >= 0.92D) {
                continue;
            }
            Vec3d closest = start.add(segment.multiply(t));
            if (closest.squaredDistanceTo(allyCenter) <= 1.85D * 1.85D) {
                return true;
            }
        }

        return false;
    }

    public List<EldritchLuminaryEntity> getNearbyAllies(double radiusXZ, double radiusY) {
        Box box = mob.getBoundingBox().expand(radiusXZ, radiusY, radiusXZ);
        return mob.getWorld().getEntitiesByClass(
                EldritchLuminaryEntity.class,
                box,
                ally -> ally != mob && ally.isAlive()
        );
    }

    @Nullable
    public EldritchLuminaryEntity findNearestAlly(double maxRadius) {
        return getNearbyAllies(maxRadius, 12.0D).stream()
                .min(Comparator.comparingDouble(mob::squaredDistanceTo))
                .orElse(null);
    }

    private void maybeStartCombatBreak() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return;
        }

        if (combatBreakTicks > 0 || combatBreakCooldown > 0 || mob.isCastingSpell()) {
            return;
        }

        if (mob.getTarget() == null || isProtectingAlly() || isAnyAllyUnderAttack()) {
            return;
        }

        boolean damageForcedBreak = damagePressure >= 96 && damagedRecentlyTicks > 0;
        boolean scheduledBreak = mob.age >= nextCombatBreakTick;

        if (!damageForcedBreak && !scheduledBreak) {
            return;
        }

        combatBreakTicks = 8 + mob.getRandom().nextInt(6);
        combatBreakCooldown = 320;
        damagePressure = 0;
        nextCombatBreakTick = mob.age + 480 + mob.getRandom().nextInt(240);
    }

    public boolean isCombatBreaking() {
        return combatBreakTicks > 0
                && !isProtectingAlly()
                && !isAnyAllyUnderAttack()
                && mob.getArchetype() != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT;
    }

    public int getCombatBreakTicks() {
        return combatBreakTicks;
    }

    public boolean shouldActWithoutPlayer() {
        return mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && findAllyNeedingSupport() != null;
    }

    public boolean shouldSeekSupport() {
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return false;
        }

        double healthRatio = mob.getHealth() / mob.getMaxHealth();
        if (healthRatio > 0.25D) {
            return false;
        }

        EldritchLuminaryEntity support = findNearestSupport();
        if (support == null) {
            return false;
        }

        double supportHealth = support.getHealth() / support.getMaxHealth();
        return supportHealth > 0.30D && mob.squaredDistanceTo(support) <= 28.0D * 28.0D;
    }

    @Nullable
    public EldritchLuminaryEntity findNearestSupport() {
        Box box = mob.getBoundingBox().expand(28.0D, 12.0D, 28.0D);
        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity -> entity != mob
                                && entity.isAlive()
                                && entity.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                )
                .stream()
                .min(Comparator.comparingDouble(mob::squaredDistanceTo))
                .orElse(null);
    }

    @Nullable
    public EldritchLuminaryEntity findAllyNeedingSupport() {
        Box box = mob.getBoundingBox().expand(24.0D, 12.0D, 24.0D);
        List<EldritchLuminaryEntity> allies = mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity -> entity != mob
                                && entity.isAlive()
                                && entity.getHealth() < entity.getMaxHealth() * 0.95F
                );

        return allies.stream()
                .max(Comparator.comparingDouble(this::supportNeedScore))
                .orElse(null);
    }

    private double supportNeedScore(EldritchLuminaryEntity ally) {
        double ownRatio = mob.getHealth() / mob.getMaxHealth();
        double allyRatio = ally.getHealth() / ally.getMaxHealth();

        double score = (1.0D - allyRatio) * 100.0D;

        if (allyRatio < ownRatio) {
            score += 25.0D;
        }

        if (allyRatio < 0.50D) {
            score += 25.0D;
        }

        if (ally.getTarget() instanceof PlayerEntity) {
            score += 12.0D;
        }

        long otherSupports = mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        ally.getBoundingBox().expand(18.0D),
                        other -> other != mob
                                && other != ally
                                && other.isAlive()
                                && other.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                )
                .size();

        if (allyRatio > ownRatio - 0.10D) {
            score -= otherSupports * 20.0D;
        }

        score -= Math.sqrt(mob.squaredDistanceTo(ally)) * 0.25D;
        return score;
    }

    public boolean hasNearbyLuminaryCasting() {
        Box box = mob.getBoundingBox().expand(18.0D);
        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity -> entity != mob && entity.isAlive() && entity.isCastingSpell()
                )
                .stream()
                .findAny()
                .isPresent();
    }

    public int countNearbyLuminaries() {
        Box box = mob.getBoundingBox().expand(20.0D);
        return mob.getWorld()
                .getEntitiesByClass(
                        EldritchLuminaryEntity.class,
                        box,
                        entity -> entity != mob && entity.isAlive()
                )
                .size();
    }

    private void updatePlayerPrediction() {
        LivingEntity target = mob.getTarget();
        if (!(target instanceof PlayerEntity player) || !player.isAlive()) {
            stableMovementTicks = 0;
            previousVelocity = Vec3d.ZERO;
            previousPreviousVelocity = Vec3d.ZERO;
            return;
        }

        Vec3d current = horizontal(player.getVelocity());
        Vec3d previous = horizontal(previousVelocity);
        Vec3d previousPrevious = horizontal(previousPreviousVelocity);

        boolean moving = current.lengthSquared() >= 0.0324D;
        boolean firstStable = moving && directionSimilarity(current, previous) >= 0.995D;
        boolean secondStable = previous.lengthSquared() >= 0.0324D
                && directionSimilarity(previous, previousPrevious) >= 0.995D;
        double speedDelta = Math.abs(current.length() - previous.length());
        boolean speedStable = speedDelta <= 0.035D;
        boolean predictableGroundMovement = player.isOnGround();

        if (moving && firstStable && secondStable && speedStable && predictableGroundMovement) {
            stableMovementTicks++;
        } else {
            stableMovementTicks = 0;
        }

        previousPreviousVelocity = previousVelocity;
        previousVelocity = player.getVelocity();
    }

    private double directionSimilarity(Vec3d a, Vec3d b) {
        if (a.lengthSquared() < 0.0001D || b.lengthSquared() < 0.0001D) {
            return 0.0D;
        }
        return a.normalize().dotProduct(b.normalize());
    }

    private Vec3d horizontal(Vec3d value) {
        return new Vec3d(value.x, 0.0D, value.z);
    }

    public boolean hasHighConfidencePrediction() {
        return stableMovementTicks >= 7;
    }

    public Vec3d getAimPoint(Spell.InstancedSpell spell, LivingEntity target) {
        Vec3d current = target.getPos().add(0.0D, target.getStandingEyeHeight() * 0.55D, 0.0D);

        if (spell == null
                || spell.spell() != ModSpells.FIREBALL
                || !hasHighConfidencePrediction()) {
            return current;
        }

        Vec3d velocity = horizontal(target.getVelocity());
        if (velocity.lengthSquared() < 0.0001D) {
            return current;
        }

        Vec3d predicted = current.add(velocity.multiply(4.0D));
        Vec3d offset = predicted.subtract(current);

        if (offset.lengthSquared() > 2.25D * 2.25D) {
            predicted = current.add(offset.normalize().multiply(2.25D));
        }

        return predicted;
    }

    private void updateCastingObservation() {
        LivingEntity target = mob.getTarget();
        if (!(target instanceof PlayerEntity player)) {
            playerCastingObservationTicks = 0;
            playerCastingTarget = null;
            return;
        }

        if (isPlayerCasting(player)) {
            if (!Objects.equals(playerCastingTarget, player.getUuid())) {
                playerCastingTarget = player.getUuid();
                playerCastingObservationTicks = 0;
            }
            playerCastingObservationTicks = Math.min(20, playerCastingObservationTicks + 1);
        } else {
            playerCastingObservationTicks = Math.max(0, playerCastingObservationTicks - 2);
            if (playerCastingObservationTicks == 0) {
                playerCastingTarget = null;
            }
        }
    }

    public boolean isPlayerCastingWithWarning() {
        return playerCastingObservationTicks >= 10
                && mob.getTarget() instanceof PlayerEntity player
                && Objects.equals(playerCastingTarget, player.getUuid());
    }

    @SuppressWarnings("unchecked")
    private boolean isPlayerCasting(PlayerEntity player) {
        if (player instanceof SpellHost<?> host) {
            SpellDataStore data = ((SpellHost<LivingEntity>) host).getSpellDataStore(player);
            if (data != null && data.getSpell() instanceof ChanneledSpell) {
                return true;
            }
        }

        return isSpellItemCasting(player.getMainHandStack())
                || isSpellItemCasting(player.getOffHandStack());
    }

    private boolean isSpellItemCasting(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SpellItem spellItem)) {
            return false;
        }

        SpellDataStore data = spellItem.getSpellDataStore(stack);
        return data != null && data.getSpell() instanceof ChanneledSpell;
    }

    public boolean isTargetRestricted() {
        LivingEntity target = mob.getTarget();
        return target != null && isTargetRestricted(target);
    }

    public boolean isTargetRestricted(LivingEntity target) {
        BlockPos center = BlockPos.ofFloored(target.getX(), target.getY(), target.getZ());
        int blocked = 0;
        int iceBlocks = 0;

        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos side = center.offset(direction);
            BlockState state = mob.getWorld().getBlockState(side);

            if (!state.getCollisionShape(mob.getWorld(), side).isEmpty()) {
                blocked++;
            }

            if (state.isOf(Blocks.ICE)
                    || state.isOf(Blocks.PACKED_ICE)
                    || state.isOf(Blocks.BLUE_ICE)) {
                iceBlocks++;
            }
        }

        return blocked >= 3 || iceBlocks >= 2;
    }

    public boolean canUseShadowStep() {
        LivingEntity target = mob.getTarget();
        if (target == null || isTargetRestricted(target)) {
            return false;
        }

        Vec3d backwards = horizontal(target.getRotationVector());
        if (backwards.lengthSquared() < 0.0001D) {
            return false;
        }

        backwards = backwards.normalize();
        Vec3d destination = target.getPos().subtract(backwards.multiply(2.5D));
        BlockPos foot = BlockPos.ofFloored(destination);
        World world = mob.getWorld();

        return world.getBlockState(foot).getCollisionShape(world, foot).isEmpty()
                && world.getBlockState(foot.up()).getCollisionShape(world, foot.up()).isEmpty()
                && world.getBlockState(foot.down()).isSolidBlock(world, foot.down());
    }

    public Spell.InstancedSpell chooseSpell() {
        if (isStunned()) {
            lastSpellDecision = "stunned(" + stunTicks + "t)";
            return emptySpell();
        }

        List<Spell.InstancedSpell> spells = mob.getAllSpellInstances();
        if (spells.isEmpty()) {
            lastSpellDecision = "empty_spell_loadout(coord=" + mob.isCoordinated() + ",arch=" + mob.getArchetype() + ")";
            return emptySpell();
        }

        LivingEntity target = mob.getTarget();
        EldritchLuminaryEntity.LuminaryArchetype archetype = mob.getArchetype();
        EldritchLuminaryEntity supportAlly = findAllyNeedingSupport();

        boolean canActWithoutPlayer = archetype == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && supportAlly != null;

        if (target == null && !canActWithoutPlayer) {
            lastSpellDecision = "target_is_null";
            return emptySpell();
        }

        List<ScoredSpell> candidates = new ArrayList<>();
        int usableCount = 0;
        int positiveScoreCount = 0;

        for (Spell.InstancedSpell spell : spells) {
            if (spell == null || spell.spell() == null || spell.spell() == ModSpells.EMPTY) {
                continue;
            }

            if (!canUseSelfHealSpell(spell)) {
                continue;
            }

            if (!mob.canUseSpell(spell)) {
                if (!(spell.spell() == ModSpells.LUMINARY_EMPOWER && canActWithoutPlayer)) {
                    continue;
                }
            }

            usableCount++;
            double score = scoreSpell(spell, target, supportAlly, archetype);
            if (score > 0.0D) {
                positiveScoreCount++;
                candidates.add(new ScoredSpell(spell, score));
            }
        }

        if (candidates.isEmpty()) {
            lastSpellDecision = "no_candidate(total=" + spells.size() + ",usable=" + usableCount + ",pos=" + positiveScoreCount + ")";
            return emptySpell();
        }

        candidates.sort(Comparator.comparingDouble(ScoredSpell::score).reversed());

        int candidateCount = Math.min(4, candidates.size());
        double totalWeight = 0.0D;
        for (int i = 0; i < candidateCount; i++) {
            totalWeight += candidates.get(i).score();
        }

        Spell.InstancedSpell picked = candidates.getFirst().spell();
        double point = mob.getRandom().nextDouble() * totalWeight;
        for (int i = 0; i < candidateCount; i++) {
            point -= candidates.get(i).score();
            if (point <= 0.0D) {
                picked = candidates.get(i).spell();
                break;
            }
        }

        lastSpellDecision = "picked=" + mob.getSpellId(picked) + "(topScore=" + String.format("%.1f", candidates.getFirst().score()) + ")";
        return picked;
    }

    public boolean shouldRetreat() {
        if (isStunned()) {
            return false;
        }
        if (mob.getArchetype() == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            return mob.getHealth() / mob.getMaxHealth() <= 0.25F;
        }

        return shouldSeekSupport() || mob.getHealth() / mob.getMaxHealth() <= 0.15F;
    }

    public double getDesiredMinDistance() {
        return switch (mob.getArchetype()) {
            case PYROMANCER -> 10.0D;
            case STORM_WARDEN -> 10.0D;
            case SHADOW_SUMMONER -> 10.0D;
            case SUPPORT -> 14.0D;
            default -> 10.0D;
        };
    }

    public double getDesiredMaxDistance() {
        return switch (mob.getArchetype()) {
            case PYROMANCER -> 20.0D;
            case STORM_WARDEN -> 22.0D;
            case SHADOW_SUMMONER -> 19.0D;
            case SUPPORT -> 24.0D;
            default -> 20.0D;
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
            @Nullable EldritchLuminaryEntity supportAlly,
            EldritchLuminaryEntity.LuminaryArchetype archetype
    ) {
        double score = Math.max(1.0D, mob.getSpellWeight(spell));
        double selfHealth = mob.getHealth() / mob.getMaxHealth();
        double distance = target == null ? 0.0D : mob.distanceTo(target);
        boolean restricted = target != null && isTargetRestricted(target);
        boolean overwhelmed = isOverwhelmedByTargets();
        boolean protecting = isProtectingAlly() || isAnyAllyUnderAttack();
        boolean protectingSupport = isProtectingSupport();
        boolean playerCasting = target instanceof PlayerEntity && isPlayerCastingWithWarning();
        boolean playerBuffed = target instanceof PlayerEntity
                && hasImportantBeneficialEffects((PlayerEntity) target);

        Identifier id = mob.getSpellId(spell);
        if (Objects.equals(id, lastSpell)) {
            score *= 0.45D;
        }
        if (Objects.equals(id, previousSpell)) {
            score *= 0.70D;
        }

        if (target != null && isLineOrAoEProjectileSpell(spell) && hasAllyInLineOfFire(target)) {
            score *= 0.85D;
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
            score += 45.0D;
        }

        if (protecting && isDamageSpell(spell)) {
            score += protectingSupport ? 35.0D : 24.0D;
            if (isDirectOffensiveSpell(spell)) {
                score += protectingSupport ? 24.0D : 16.0D;
            }
        }

        if (target != null && isDamageSpell(spell)) {
            score += 14.0D;
            if (isDirectOffensiveSpell(spell)) {
                score += 12.0D;
            }
        }

        if (spell.spell() == ModSpells.ELDRITCH_ILLUSION && distance > 4.5D && !overwhelmed) {
            score *= 0.20D;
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

        if (spell.spell() == ModSpells.LUMINARY_EMPOWER) {
            if (supportAlly == null) {
                return 0.0D;
            }
            score += 42.0D;
            double allyHealth = supportAlly.getHealth() / supportAlly.getMaxHealth();
            if (allyHealth < 0.65D) {
                score += 25.0D;
            }
            if (allyHealth < 0.40D) {
                score += 20.0D;
            }
            if (supportAlly.getTarget() instanceof PlayerEntity) {
                score += 12.0D;
            }
        }

        if (archetype == EldritchLuminaryEntity.LuminaryArchetype.SUPPORT) {
            if (supportAlly != null && isDamageSpell(spell)) {
                score *= 0.75D;
            }
            if (spell.spell() == ModSpells.LUMINARY_EMPOWER) {
                score += 36.0D;
            }
            if (spell.spell() == ModSpells.TRIGGERED_POTION && selfHealth < 0.80D) {
                score += 28.0D;
            }
            if (spell.spell() == ModSpells.ICE_BLOCK && selfHealth < 0.72D) {
                score += 24.0D;
            }
            if (spell.spell() == ModSpells.SHADOW_STEP && selfHealth < 0.70D && canUseShadowStep()) {
                score += 18.0D;
            }
            if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH && distance < 8.0D) {
                score += 22.0D;
            }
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
            if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH) {
                score += 18.0D;
            }
        }

        if (shouldSeekSupport()) {
            if (spell.spell() == ModSpells.SHADOW_STEP && canUseShadowStep()) {
                score += 8.0D;
            }
            if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH
                    || spell.spell() == ModSpells.WIND_TORNADO) {
                score += 12.0D;
            }
            if (isDamageSpell(spell)) {
                score *= 0.90D;
            }
        }

        if (restricted) {
            if (trappedPressureCooldown > 0 && isDamageSpell(spell)) {
                score *= 0.75D;
            }
            if (isHardControlSpell(spell) && !overwhelmed) {
                if (trappedPressureCooldown > 0) {
                    return 0.0D;
                }
                score *= 0.60D;
            }
            if (spell.spell() == ModSpells.SHADOW_STEP) {
                return 0.0D;
            }
            if (spell.spell() == ModSpells.FIREBALL
                    || spell.spell() == ModSpells.LIGHTNING_STRIKE
                    || spell.spell() == ModSpells.ABYSSAL_SHARDS) {
                score += 12.0D;
            }
        }

        if (distance <= 4.5D) {
            if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH
                    || spell.spell() == ModSpells.WIND_TORNADO) {
                score += 20.0D;
            }
            if (spell.spell() == ModSpells.FLAME_BURST
                    || spell.spell() == ModSpells.DRAGONS_BREATH) {
                score += 18.0D;
            }
            if (spell.spell() == ModSpells.SHADOW_STEP && canUseShadowStep()) {
                score += 14.0D;
            }
        } else if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH) {
            score *= 0.30D;
        }

        if (distance >= 18.0D) {
            if (spell.spell() == ModSpells.FIREBALL) score += 14.0D;
            if (spell.spell() == ModSpells.DRAGON_FIREBALL) score += 18.0D;
            if (spell.spell() == ModSpells.LIGHTNING_STRIKE) score += 14.0D;
            if (spell.spell() == ModSpells.SHULKER_BULLET) score += 12.0D;
        }

        if (target != null && spell.spell() == ModSpells.FIREBALL && hasHighConfidencePrediction()) {
            score += 10.0D;
        }

        if (target != null && retaliationTarget == target && retaliationTicks > 0) {
            score += target instanceof PlayerEntity ? 14.0D : 8.0D;
            if (distance <= 5.0D
                    && (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                    || spell.spell() == ModSpells.STORM_PUSH)) {
                score += 10.0D;
            }
        }

        switch (archetype) {
            case PYROMANCER -> {
                if (spell.spell() == ModSpells.FIREBALL) score += 16.0D;
                if (spell.spell() == ModSpells.FIRE_STORM) score += 15.0D;
                if (spell.spell() == ModSpells.BLAZE_STORM) score += 14.0D;
                if (spell.spell() == ModSpells.DRAGONS_BREATH) score += 12.0D;
                if (spell.spell() == ModSpells.FLAME_BURST) score += 11.0D;
                if (spell.spell() == ModSpells.GEYSER_STEP) score *= 0.45D;
            }
            case STORM_WARDEN -> {
                if (spell.spell() == ModSpells.EARTH_SPIKE_LINE) score += 14.0D;
                if (spell.spell() == ModSpells.WIND_TORNADO) score += 14.0D;
                if (spell.spell() == ModSpells.LIGHTNING_STRIKE) score += 16.0D;
                if (spell.spell() == ModSpells.WATER_BLAST) score += 12.0D;
                if (spell.spell() == ModSpells.LOCALIZED_STORM_PUSH && distance <= 5.5D) score += 8.0D;
                if (spell.spell() == ModSpells.FROST_REFLEX) score += 8.0D;
                if (spell.spell() == ModSpells.TEMPESTS_CALL) score += 12.0D;
            }
            case SHADOW_SUMMONER -> {
                if (spell.spell() == ModSpells.ELDRITCH_TETHER) score += 18.0D;
                if (spell.spell() == ModSpells.ABYSSAL_SHARDS) score += 20.0D;
                if (spell.spell() == ModSpells.SHULKER_BULLET) score += 16.0D;
                if (spell.spell() == ModSpells.SHADOW_STEP && canUseShadowStep()) score += 8.0D;
                if (spell.spell() == ModSpells.RAISE_UNDEAD_INSTANT && countNearbySummons() < 2) score += 10.0D;
                if (spell.spell() == ModSpells.PURGE_BOLT && playerBuffed) score += 16.0D;
            }
            default -> {
            }
        }

        if (comboTicks > 0 && lastSpell != null) {
            Spell last = ModRegistries.SPELL.get(lastSpell);
            score += getComboBonus(last, spell.spell(), 1.0D);
        }

        for (EldritchLuminaryEntity ally : getNearbyAllies(20.0D, 10.0D)) {
            EldritchLuminaryBrain allyBrain = ally.getLuminaryBrain();
            if (allyBrain != null && allyBrain.comboTicks > 20 && allyBrain.lastSpell != null) {
                Spell allyLast = ModRegistries.SPELL.get(allyBrain.lastSpell);
                score += getComboBonus(allyLast, spell.spell(), 0.75D);
            }
        }

        if (hardControlCooldown > 0
                && isHardControlSpell(spell)
                && !overwhelmed
                && !protecting) {
            score = 0.0D;
        }

        return score;
    }

    private boolean isDirectOffensiveSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.FIREBALL
                || spell.spell() == ModSpells.DRAGON_FIREBALL
                || spell.spell() == ModSpells.FIRE_STORM
                || spell.spell() == ModSpells.BLAZE_STORM
                || spell.spell() == ModSpells.FLAME_BURST
                || spell.spell() == ModSpells.DRAGONS_BREATH
                || spell.spell() == ModSpells.LIGHTNING_STRIKE
                || spell.spell() == ModSpells.EARTH_SPIKE_LINE
                || spell.spell() == ModSpells.WIND_TORNADO
                || spell.spell() == ModSpells.WATER_BLAST
                || spell.spell() == ModSpells.TEMPESTS_CALL
                || spell.spell() == ModSpells.ELDRITCH_TETHER
                || spell.spell() == ModSpells.ABYSSAL_SHARDS
                || spell.spell() == ModSpells.SHULKER_BULLET;
    }

    private double getComboBonus(@Nullable Spell last, Spell next, double scale) {
        if (last == null || next == null) {
            return 0.0D;
        }

        if (last == ModSpells.LOCALIZED_STORM_PUSH || last == ModSpells.STORM_PUSH) {
            if (next == ModSpells.FIREBALL
                    || next == ModSpells.LIGHTNING_STRIKE
                    || next == ModSpells.ABYSSAL_SHARDS) {
                return 18.0D * scale;
            }
            if (next == ModSpells.DRAGONS_BREATH) {
                return 10.0D * scale;
            }
        }

        if (last == ModSpells.WIND_TORNADO) {
            if (next == ModSpells.FIRE_STORM
                    || next == ModSpells.LIGHTNING_STRIKE
                    || next == ModSpells.FIREBALL) {
                return 16.0D * scale;
            }
        }

        if (last == ModSpells.FIREBALL) {
            if (next == ModSpells.FLAME_BURST
                    || next == ModSpells.BLAZE_STORM
                    || next == ModSpells.FIRE_STORM) {
                return 16.0D * scale;
            }
        }

        if (last == ModSpells.ICE_BLOCK || last == ModSpells.EARTH_SPIKE_LINE) {
            if (next == ModSpells.LIGHTNING_STRIKE || next == ModSpells.FIREBALL) {
                return 16.0D * scale;
            }
        }

        if (last == ModSpells.ELDRITCH_TETHER) {
            if (next == ModSpells.ABYSSAL_SHARDS || next == ModSpells.SHULKER_BULLET) {
                return 20.0D * scale;
            }
        }

        if (last == ModSpells.ELDRITCH_ILLUSION && next == ModSpells.SHADOW_STEP && canUseShadowStep()) {
            return 20.0D * scale;
        }

        if ((last == ModSpells.RAISE_UNDEAD || last == ModSpells.RAISE_UNDEAD_INSTANT)
                && next == ModSpells.LUMINARY_EMPOWER) {
            return 16.0D * scale;
        }

        return 0.0D;
    }

    private boolean isLineOrAoEProjectileSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.FIREBALL
                || spell.spell() == ModSpells.FIRE_STORM
                || spell.spell() == ModSpells.BLAZE_STORM
                || spell.spell() == ModSpells.FLAME_BURST
                || spell.spell() == ModSpells.DRAGONS_BREATH
                || spell.spell() == ModSpells.WIND_TORNADO
                || spell.spell() == ModSpells.EARTH_SPIKE_LINE
                || spell.spell() == ModSpells.LIGHTNING_STRIKE
                || spell.spell() == ModSpells.WATER_BLAST;
    }

    private boolean isCrowdControlSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.STORM_PUSH
                || spell.spell() == ModSpells.WIND_TORNADO
                || spell.spell() == ModSpells.FLAME_BURST
                || spell.spell() == ModSpells.DRAGONS_BREATH
                || spell.spell() == ModSpells.FIRE_STORM
                || spell.spell() == ModSpells.BLAZE_STORM;
    }

    private boolean hasImportantBeneficialEffects(PlayerEntity player) {
        return player.hasStatusEffect(StatusEffects.REGENERATION)
                || player.hasStatusEffect(StatusEffects.RESISTANCE)
                || player.hasStatusEffect(StatusEffects.ABSORPTION)
                || player.hasStatusEffect(StatusEffects.STRENGTH)
                || player.hasStatusEffect(StatusEffects.SPEED)
                || player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)
                || player.hasStatusEffect(StatusEffects.HASTE)
                || player.hasStatusEffect(StatusEffects.JUMP_BOOST)
                || player.hasStatusEffect(StatusEffects.WATER_BREATHING)
                || player.hasStatusEffect(StatusEffects.NIGHT_VISION)
                || player.hasStatusEffect(StatusEffects.INVISIBILITY)
                || player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || player.hasStatusEffect(StatusEffects.CONDUIT_POWER)
                || player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE)
                || player.hasStatusEffect(StatusEffects.LUCK);
    }

    private boolean isDamageSpell(Spell.InstancedSpell spell) {
        return spell.spell() != ModSpells.LUMINARY_EMPOWER
                && spell.spell() != ModSpells.TRIGGERED_POTION
                && spell.spell() != ModSpells.POTION
                && spell.spell() != ModSpells.ICE_BLOCK
                && spell.spell() != ModSpells.MIST_VEIL;
    }

    private boolean isHardControlSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.STORM_PUSH
                || spell.spell() == ModSpells.LOCALIZED_STORM_PUSH
                || spell.spell() == ModSpells.WIND_TORNADO
                || spell.spell() == ModSpells.EARTH_SPIKE_LINE
                || spell.spell() == ModSpells.ICE_BLOCK;
    }

    private boolean isHighImpactSpell(Spell.InstancedSpell spell) {
        return spell.spell() == ModSpells.FIRE_STORM
                || spell.spell() == ModSpells.BLAZE_STORM
                || spell.spell() == ModSpells.DRAGON_FIREBALL
                || spell.spell() == ModSpells.TEMPESTS_CALL
                || spell.spell() == ModSpells.CREEPER_WALL_EXPLOSIVE_TRAP
                || spell.spell() == ModSpells.RAISE_UNDEAD;
    }

    private int countNearbySummons() {
        Box box = mob.getBoundingBox().expand(16.0D);
        return mob.getWorld()
                .getOtherEntities(
                        mob,
                        box,
                        entity -> entity instanceof LivingEntity living
                                && !(living instanceof PlayerEntity)
                                && !(living instanceof EldritchLuminaryEntity)
                )
                .size();
    }

    public void onSpellCast(Spell.InstancedSpell spell) {
        if (spell == null || spell.spell() == null || spell.spell() == ModSpells.EMPTY) {
            return;
        }

        if (mob.getArchetype() != EldritchLuminaryEntity.LuminaryArchetype.SUPPORT
                && isSelfHealSpell(spell)) {
            selfHealUses++;
            selfHealCooldownTicks = getExtraSelfHealCooldownTicks();
        }

        previousSpell = lastSpell;
        lastSpell = mob.getSpellId(spell);

        comboTicks = 80;
        ticksSinceSpell = 0;
        castingWatchdogTicks = 0;

        if (isHardControlSpell(spell)) {
            hardControlCooldown = 44;
        }

        if (isTargetRestricted() && isDamageSpell(spell)) {
            trappedPressureCooldown = 40;
        }
    }

    private Spell.InstancedSpell emptySpell() {
        return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
    }

    public Identifier getLastSpell() {
        return lastSpell;
    }

    public Identifier getPreviousSpell() {
        return previousSpell;
    }
}