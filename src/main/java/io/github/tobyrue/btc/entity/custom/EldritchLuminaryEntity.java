package io.github.tobyrue.btc.entity.custom;

import io.github.tobyrue.btc.entity.ai.EldritchLuminaryStrafeGoal;
import io.github.tobyrue.btc.entity.ai.brain.EldritchLuminaryBrain;
import io.github.tobyrue.btc.enums.SpellTypes;
import io.github.tobyrue.btc.item.ModItems;
import io.github.tobyrue.btc.regestries.ModRegistries;
import io.github.tobyrue.btc.regestries.ModSpells;
import io.github.tobyrue.btc.regestries.ModStatusEffects;
import io.github.tobyrue.btc.spell.GrabBag;
import io.github.tobyrue.btc.spell.Spell;
import io.github.tobyrue.btc.spell.SpellDataStore;
import io.github.tobyrue.btc.spell.SpellHost;
import io.github.tobyrue.btc.spells.LuminaryEmpowerSpell;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.particle.EntityEffectParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.Ingredient;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class EldritchLuminaryEntity extends HostileEntity implements Angerable, SpellHost<LivingEntity> {
    private static final TrackedData<NbtCompound> SPELL_COOLDOWN = DataTracker.registerData(
            EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND
    );
    private static final TrackedData<String> CURRENT_SPELL = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.STRING);
    private static final TrackedData<NbtCompound> SPELL_ARGS = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);
    private static final TrackedData<NbtCompound> SPELLS = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);
    private static final TrackedData<Integer> SPELL_CAST_TIME = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> ILLUSION_TIME = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> GLOBAL_CAST_DELAY =
            DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> ARCHETYPE_ID = DataTracker.registerData(EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> COORDINATED = DataTracker.registerData(
            EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.BOOLEAN
    );
    private static final TrackedData<Integer> DEPARTURE_TICKS = DataTracker.registerData(
            EldritchLuminaryEntity.class, TrackedDataHandlerRegistry.INTEGER
    );

    public static final int MAX_DEPARTURE_TICKS = 24;
    private static final int MAX_GLOBAL_CAST_DELAY = 90;
    private static final float HUGGER_DAMAGE_MULTIPLIER = 0.25F;
    private static final float OTHER_NON_PLAYER_DAMAGE_MULTIPLIER = 0.45F;

    private int coordinationWarmupTicks = 40;
    private static final int LUMINARIES_PER_SUPPORT = 3;
    private static final double COORDINATION_RADIUS_XZ = 16.0D;
    private static final double COORDINATION_RADIUS_Y = 8.0D;

    @Nullable
    private UUID lastPlayerAttackerUuid;
    private int recentPlayerHitTicks = 0;
    private boolean departedByPlayer = false;

    private final EldritchLuminaryBrain brain;

    public enum LuminaryArchetype implements StringIdentifiable {
        EMPTY(0, "empty"),
        ALL(1, "all"),
        PYROMANCER(2, "pyromancer"),
        STORM_WARDEN(3, "storm_warden"),
        SHADOW_SUMMONER(4, "shadow_summoner"),
        SUPPORT(5, "support");

        private final int id;
        private final String name;

        LuminaryArchetype(int id, String name) {
            this.id = id;
            this.name = name;
        }

        public int getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public static LuminaryArchetype fromId(int id) {
            for (LuminaryArchetype type : values()) {
                if (type.id == id) return type;
            }
            return EMPTY;
        }

        public static LuminaryArchetype fromName(String name) {
            for (LuminaryArchetype type : values()) {
                if (Objects.equals(type.name, name)) return type;
            }
            return EMPTY;
        }

        @Override
        public String asString() {
            return name;
        }
    }

    public EldritchLuminaryBrain getLuminaryBrain() {
        return brain;
    }

    public void setArchetype(LuminaryArchetype archetype) {
        this.dataTracker.set(ARCHETYPE_ID, archetype.getId());

        var maxHealthAttr = this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        var armorAttr = this.getAttributeInstance(EntityAttributes.GENERIC_ARMOR);
        if (maxHealthAttr != null && armorAttr != null) {
            if (archetype == LuminaryArchetype.SUPPORT) {
                maxHealthAttr.setBaseValue(80.0D);
                armorAttr.setBaseValue(30.0D);
                if (this.getHealth() < 80.0F) {
                    this.setHealth(80.0F);
                }
            } else {
                maxHealthAttr.setBaseValue(60.0D);
                armorAttr.setBaseValue(24.0D);
                if (this.getHealth() > 60.0F) {
                    this.setHealth(60.0F);
                }
            }
        }
    }

    public LuminaryArchetype getArchetype() {
        return LuminaryArchetype.fromId(this.dataTracker.get(ARCHETYPE_ID));
    }

    public boolean isDeparting() {
        return departedByPlayer || this.dataTracker.get(DEPARTURE_TICKS) > 0;
    }

    public int getDepartureTicksRemaining() {
        return this.dataTracker.get(DEPARTURE_TICKS);
    }

    private static final int GLOBAL_DELAY = 35;

    private Spell.InstancedSpell activeCastingSpell = null;

    @Nullable
    private LivingEntity target;

    public final AnimationState attackAnimationState = new AnimationState();
    public int attackAnimationTimeout = 0;

    public final AnimationState idleAnimationState = new AnimationState();
    private int idleAnimationTimeout = 0;
    private final int castTime = 15;
    private final int illusionTime = 600;
    private final Vec3d[][] mirrorCopyOffsets;
    private Vec3d[] illusionOffsets;

    public EldritchLuminaryEntity(
            EntityType<? extends HostileEntity> entityType,
            World world
    ) {
        super(entityType, world);

        this.experiencePoints = 20;

        this.mirrorCopyOffsets = new Vec3d[2][4];

        for (int i = 0; i < 4; ++i) {
            this.mirrorCopyOffsets[0][i] = Vec3d.ZERO;
            this.mirrorCopyOffsets[1][i] = Vec3d.ZERO;
        }

        this.brain = new EldritchLuminaryBrain(this);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new EldritchLuminaryStrafeGoal(this, 0.8D, 16.0F));
        this.targetSelector.add(0, new TrackTargetGoal(this, true, false) {
            @Override
            public boolean canStart() {
                return !isDeparting();
            }

            @Override
            public boolean shouldContinue() {
                return !isDeparting() && super.shouldContinue();
            }
        });
        this.goalSelector.add(5, new WanderAroundGoal(this, 1.0D));
        this.goalSelector.add(6, new TemptGoal(
                this,
                1.3D,
                Ingredient.ofItems(
                        ModItems.STAFF,
                        ModItems.DRAGON_STAFF,
                        ModItems.FIRE_STAFF,
                        ModItems.WIND_STAFF,
                        ModItems.RUBY_TRIAL_KEY
                ),
                false
        ));
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(SPELL_COOLDOWN, new NbtCompound());
        builder.add(CURRENT_SPELL, "empty");
        builder.add(SPELL_ARGS, new NbtCompound());
        builder.add(SPELLS, new NbtCompound());
        builder.add(SPELL_CAST_TIME, 0);
        builder.add(ILLUSION_TIME, 0);
        builder.add(GLOBAL_CAST_DELAY, 0);
        builder.add(ARCHETYPE_ID, 0);
        builder.add(COORDINATED, false);
        builder.add(DEPARTURE_TICKS, 0);
    }

    public static DefaultAttributeContainer.Builder createEldritchLuminaryAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 60f)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3f)
                .add(EntityAttributes.GENERIC_ARMOR, 24f)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8f)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 2f)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.5)
                .add(EntityAttributes.GENERIC_ATTACK_SPEED, 0.75f);
    }

    public boolean isCoordinated() {
        return this.dataTracker.get(COORDINATED);
    }

    public void setCoordinated(boolean coordinated) {
        this.dataTracker.set(COORDINATED, coordinated);
    }

    public boolean isCastingSpell() {
        return activeCastingSpell != null && !isDeparting();
    }

    public float getSpellWeight(Spell.InstancedSpell instance) {
        if (instance == null || instance.spell() == null) {
            return 0.0F;
        }

        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null) {
            return 0.0F;
        }

        Identifier id = ModRegistries.SPELL.getId(instance.spell());
        if (id == null || !nbt.contains(id.toString())) {
            return 0.0F;
        }

        NbtCompound spellData = nbt.getCompound(id.toString());
        return spellData.contains("weight")
                ? spellData.getFloat("weight")
                : 1.0F;
    }

    @Nullable
    public Identifier getSpellId(Spell.InstancedSpell instance) {
        if (instance == null || instance.spell() == null) {
            return null;
        }
        return ModRegistries.SPELL.getId(instance.spell());
    }

    @Nullable
    private PlayerEntity resolvePlayerFinisher(DamageSource source) {
        if (source.getAttacker() instanceof PlayerEntity player) {
            return player;
        }
        if (recentPlayerHitTicks > 0 && lastPlayerAttackerUuid != null && this.getWorld() instanceof ServerWorld serverWorld) {
            Entity found = serverWorld.getEntity(lastPlayerAttackerUuid);
            if (found instanceof PlayerEntity player && player.isAlive()) {
                return player;
            }
        }
        return null;
    }

    private float applySourceBalanceMultiplier(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        Entity trueSource = source.getSource();

        if (attacker instanceof HuggerEntity || trueSource instanceof HuggerEntity) {
            return amount * HUGGER_DAMAGE_MULTIPLIER;
        }

        if (attacker != null && !(attacker instanceof PlayerEntity)) {
            return amount * OTHER_NON_PLAYER_DAMAGE_MULTIPLIER;
        }

        return amount;
    }

    private boolean tryHandlePlayerPassedDeparture(DamageSource source, float amount) {
        if (this.getWorld().isClient()) {
            return false;
        }

        if (departedByPlayer) {
            return true;
        }

        Entity directAttacker = source.getAttacker();
        boolean nonPlayerEntityFinisher = directAttacker != null && !(directAttacker instanceof PlayerEntity);

        if (directAttacker instanceof PlayerEntity player) {
            this.lastPlayerAttackerUuid = player.getUuid();
            this.recentPlayerHitTicks = 100;
        }

        float effectiveDamage = this.computeEffectiveDamagePreview(source, amount);
        if (this.getHealth() - effectiveDamage > 0.0F) {
            return false;
        }

        PlayerEntity finisher = nonPlayerEntityFinisher ? null : resolvePlayerFinisher(source);
        if (finisher == null) {
            return false;
        }

        departedByPlayer = true;
        this.setHealth(1.0F);
        this.activeCastingSpell = null;
        this.setCastTime(0);
        this.setSpellEmpty();
        this.clearActiveItem();
        this.setAttacking(false);
        this.getNavigation().stop();
        this.setNoGravity(true);
        this.setVelocity(0.0D, 0.11D, 0.0D);
        this.dataTracker.set(DEPARTURE_TICKS, MAX_DEPARTURE_TICKS);

        this.playSound(SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2F, 1.15F);
        return true;
    }

    private void tickDepartureSequence() {
        int remaining = this.dataTracker.get(DEPARTURE_TICKS);
        if (remaining <= 0) {
            return;
        }

        this.setNoGravity(true);
        this.getNavigation().stop();
        this.setVelocity(0.0D, 0.10D + (remaining / (float) MAX_DEPARTURE_TICKS) * 0.04D, 0.0D);
        this.move(MovementType.SELF, this.getVelocity());

        if (!this.getWorld().isClient() && this.getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(
                    ParticleTypes.END_ROD,
                    this.getX(),
                    this.getY() + this.getHeight() * 0.5D,
                    this.getZ(),
                    4,
                    0.35D,
                    0.45D,
                    0.35D,
                    0.02D
            );
            serverWorld.spawnParticles(
                    ParticleTypes.PORTAL,
                    this.getX(),
                    this.getY() + 0.8D,
                    this.getZ(),
                    4,
                    0.3D,
                    0.3D,
                    0.3D,
                    0.05D
            );
        }

        int next = remaining - 1;
        this.dataTracker.set(DEPARTURE_TICKS, next);

        if (next <= 0) {
            if (!this.getWorld().isClient() && this.getWorld() instanceof ServerWorld serverWorld) {
                serverWorld.spawnParticles(
                        ParticleTypes.POOF,
                        this.getX(),
                        this.getY() + this.getHeight() * 0.5D,
                        this.getZ(),
                        26,
                        0.45D,
                        0.55D,
                        0.45D,
                        0.08D
                );
                serverWorld.spawnParticles(
                        ParticleTypes.END_ROD,
                        this.getX(),
                        this.getY() + this.getHeight() * 0.5D,
                        this.getZ(),
                        16,
                        0.4D,
                        0.5D,
                        0.4D,
                        0.06D
                );
            }
            this.playSound(SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.0F, 1.35F);
            this.discard();
        }
    }

    private float computeEffectiveDamagePreview(DamageSource source, float amount) {
        if (amount <= 0.0F) {
            return 0.0F;
        }
        if (this.isInvulnerableTo(source)) {
            return 0.0F;
        }
        float armorFactor = Math.max(0.2F, 1.0F - Math.min(0.8F, (float) this.getArmor() / 40.0F));
        return amount * armorFactor;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (isDeparting()) {
            return false;
        }

        brain.onDamaged(source);

        if (source.isOf(DamageTypes.INDIRECT_MAGIC)) {
            return false;
        }

        float finalAmount = applySourceBalanceMultiplier(source, amount);
        Entity attacker = source.getAttacker();

        if (attacker instanceof PlayerEntity player) {
            this.lastPlayerAttackerUuid = player.getUuid();
            this.recentPlayerHitTicks = 100;
        }

        if (attacker != null) {
            Vec3d bossLook = this.getRotationVec(1.0F).multiply(1, 0, 1);
            if (bossLook.lengthSquared() > 0.0001D) {
                bossLook = bossLook.normalize();
                Vec3d toAttacker = attacker.getPos().subtract(this.getPos()).multiply(1, 0, 1);
                if (toAttacker.lengthSquared() > 0.0001D) {
                    toAttacker = toAttacker.normalize();
                    double dot = bossLook.dotProduct(toAttacker);
                    if (dot < -0.5D) {
                        this.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.5F, 0.5F);
                        finalAmount = finalAmount * 2.0F;
                    }
                }
            }
        }

        if (activeCastingSpell != null) {
            var spell = activeCastingSpell.spell().getSpellType();
            if ((spell == SpellTypes.FIRE && source.isOf(DamageTypes.FREEZE))
                    || (spell == SpellTypes.WATER && source.isOf(DamageTypes.ON_FIRE))) {
                this.setGlobalCastDelay(60);
                this.activeCastingSpell = null;
                this.setCastTime(0);
                this.setSpellEmpty();
                finalAmount = finalAmount * 2.0F;
            }
        }

        if (tryHandlePlayerPassedDeparture(source, finalAmount)) {
            return true;
        }

        return super.damage(source, finalAmount);
    }

    private void setupAnimationStates() {
        if (this.idleAnimationTimeout <= 0) {
            this.idleAnimationTimeout = this.random.nextInt(40) + 80;
            this.idleAnimationState.startIfNotRunning(this.age);
        } else {
            --this.idleAnimationTimeout;
        }

        if (getCastTime() > 0 && getCastTime() <= castTime && getGlobalCastDelay() <= 0 && !isDeparting()) {
            this.attackAnimationTimeout = 20;
            this.attackAnimationState.startIfNotRunning(this.age);
        } else {
            if (this.attackAnimationTimeout > 0) {
                --this.attackAnimationTimeout;
            } else {
                this.attackAnimationState.stop();
            }
        }
    }

    @Override
    protected void updateLimbs(float posDelta) {
        float f = this.getPose() == EntityPose.STANDING ? Math.min(posDelta * 6.0f, 1.0f) : 0.0f;
        this.limbAnimator.updateLimbs(f, 0.2F);
    }

    public Vec3d[] getIllusionOffsets() {
        return illusionOffsets;
    }

    public void setIllusionOffsets(Vec3d[] illusionOffsets) {
        this.illusionOffsets = illusionOffsets;
    }

    public Vec3d[] getMirrorCopyOffsets(float tickDelta) {
        if (this.getIllusionTime() <= 0) {
            return this.mirrorCopyOffsets[1];
        }

        double d = ((float) this.getIllusionTime() - tickDelta) / 3.0f;
        d = Math.pow(d, 0.25);

        Vec3d[] vec3ds = new Vec3d[4];
        for (int i = 0; i < 4; ++i) {
            Vec3d interpolated = this.mirrorCopyOffsets[1][i]
                    .multiply(1.0 - d)
                    .add(this.mirrorCopyOffsets[0][i].multiply(d));
            vec3ds[i] = interpolated.multiply(d);
        }

        return vec3ds;
    }

    @Override
    protected Box getHitbox() {
        return super.getHitbox();
    }

    @Override
    public boolean isInvisibleTo(PlayerEntity player) {
        if (getIllusionTime() > 0 && getIllusionTime() <= illusionTime) {
            return true;
        }
        return super.isInvisibleTo(player);
    }

    public void chorusTeleport() {
        double x = this.getX() + (this.random.nextDouble() - 0.5) * 16.0;
        double y = this.getY() + (double) (this.random.nextInt(16) - 8);
        double z = this.getZ() + (this.random.nextDouble() - 0.5) * 16.0;

        if (this.teleport(x, y, z, true)) {
            this.getWorld().emitGameEvent(GameEvent.TELEPORT, this.getPos(), GameEvent.Emitter.of(this));
            if (!this.isSilent()) {
                this.getWorld().playSound(null, this.prevX, this.prevY, this.prevZ,
                        SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT, this.getSoundCategory(), 1.0F, 1.0F);
                this.playSound(SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT, 1.0F, 1.0F);
            }
        }
    }

    private void forceLookAtTarget() {
        LivingEntity lookEntity = this.target;
        if ((lookEntity == null || !lookEntity.isAlive()) && this.getArchetype() == LuminaryArchetype.SUPPORT) {
            lookEntity = brain.findAllyNeedingSupport();
        }
        if (lookEntity == null || !lookEntity.isAlive()) {
            return;
        }

        Vec3d origin = this.getPos().add(0.0D, this.getStandingEyeHeight(), 0.0D);
        Vec3d targetPos = lookEntity.getPos().add(0.0D, lookEntity.getStandingEyeHeight() * 0.55D, 0.0D);
        Vec3d delta = targetPos.subtract(origin);

        double horizontalDistance = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontalDistance < 0.0001D) {
            horizontalDistance = 0.0001D;
        }

        float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * (180.0D / Math.PI) - 90.0D);
        float pitch = (float) -(MathHelper.atan2(delta.y, horizontalDistance) * (180.0D / Math.PI));

        this.setYaw(yaw);
        this.setPitch(pitch);
        this.setHeadYaw(yaw);
        this.setBodyYaw(yaw);
    }

    private void decrementGlobalCastDelayTick() {
        int currentDelay = getGlobalCastDelay();
        if (currentDelay > 0) {
            this.dataTracker.set(GLOBAL_CAST_DELAY, currentDelay - 1);
        }
    }

    @Override
    public void tick() {
        if (isDeparting()) {
            this.baseTick();
            tickDepartureSequence();
            if (this.getWorld().isClient()) {
                setupAnimationStates();
            }
            return;
        }

        super.tick();

        if (!this.getWorld().isClient()) {
            if (getGlobalCastDelay() > 0) {
                decrementGlobalCastDelayTick();
            }

            if (recentPlayerHitTicks > 0) {
                recentPlayerHitTicks--;
                if (recentPlayerHitTicks == 0) {
                    lastPlayerAttackerUuid = null;
                }
            }

            if (!this.isCoordinated()) {
                if (this.coordinationWarmupTicks > 0) {
                    this.coordinationWarmupTicks--;
                } else {
                    coordinateArchetype();
                }
            }

            if (getAllSpellInstances().isEmpty() && this.getArchetype() != LuminaryArchetype.EMPTY && this.isCoordinated()) {
                rebuildSpellLoadout();
            }

            brain.tick();
            forceLookAtTarget();

            if (this.isInsideWall()) {
                this.chorusTeleport();
                ((ServerWorld) this.getWorld()).spawnParticles(
                        ParticleTypes.PORTAL,
                        this.getX(),
                        this.getY() + 1,
                        this.getZ(),
                        20,
                        0.5,
                        0.5,
                        0.5,
                        0.1
                );
            }
        }

        if (this.getWorld().isClient()) {
            if (getIllusionTime() > 0 && getIllusionTime() <= illusionTime) {
                setIllusionTime(getIllusionTime() + 1);
            } else if (getIllusionTime() >= illusionTime) {
                setIllusionTime(0);
            }

            if (this.getArchetype() == LuminaryArchetype.SUPPORT && !this.isInvisible() && this.age % 6 == 0) {
                this.getWorld().addParticle(
                        ParticleTypes.HAPPY_VILLAGER,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.8D,
                        this.getY() + 1.3D + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.8D,
                        0.0D,
                        0.04D,
                        0.0D
                );
            }
        }

        Spell.InstancedSpell current = this.getCurrentSpellInstance();

        boolean canPerformSpellAction = this.target != null || brain.shouldActWithoutPlayer();

        if (canPerformSpellAction) {
            if (getGlobalCastDelay() <= 0) {
                if (activeCastingSpell == null && getCastTime() <= 0) {
                    activeCastingSpell = brain.chooseSpell();

                    if (activeCastingSpell != null && activeCastingSpell.spell() != ModSpells.EMPTY) {
                        setCurrentSpellInstance(activeCastingSpell.spell(), activeCastingSpell.args());
                        setCastTime(1);
                        forceLookAtTarget();
                    } else {
                        activeCastingSpell = null;
                    }
                } else if (activeCastingSpell != null && getCastTime() < castTime) {
                    forceLookAtTarget();
                    setCastTime(getCastTime() + 1);
                } else if (activeCastingSpell != null && getCastTime() >= castTime) {
                    forceLookAtTarget();

                    if (target != null) {
                        castCurrentSpellAt(target);
                    } else {
                        castCurrentSpellAt();
                    }

                    brain.onSpellCast(activeCastingSpell);
                    activeCastingSpell = null;
                    setCastTime(0);
                    setSpellEmpty();
                    forceLookAtTarget();
                }
            }
        } else {
            if (activeCastingSpell != null && getCastTime() >= castTime && (this.getHealth() / this.getMaxHealth()) * 100 <= 70) {
                Spell.InstancedSpell regenSpell = new Spell.InstancedSpell(ModSpells.POTION, GrabBag.fromMap(new HashMap<>() {{
                    put("effect", "minecraft:regeneration");
                    put("duration", 150);
                    put("cooldown", 0);
                    put("amplifier", 4);
                }}));
                if (brain.canUseSelfHealSpell(regenSpell)) {
                    activeCastingSpell = regenSpell;
                    setCurrentSpellInstance(activeCastingSpell.spell(), activeCastingSpell.args());
                    castCurrentSpellAt();
                    brain.onSpellCast(activeCastingSpell);
                }
                activeCastingSpell = null;
                setCastTime(0);
                setSpellEmpty();
            }
        }

        if (this.getWorld().isClient()
                && current.spell() != ModSpells.EMPTY
                && current.spell() != null
                && !this.isInvisible()
                && getIllusionTime() <= 0
                && getCastTime() > 0
                && getCastTime() <= castTime
                && getGlobalCastDelay() <= 0) {
            int colorInt = current.spell().getColor(current.args());
            float r = ((colorInt >> 16) & 0xFF) / 255.0F;
            float g = ((colorInt >> 8) & 0xFF) / 255.0F;
            float b = (colorInt & 0xFF) / 255.0F;

            float i = this.bodyYaw * 0.017453292F + MathHelper.cos((float) this.age * 0.6662F) * 0.25F;
            float j = MathHelper.cos(i);
            float k = MathHelper.sin(i);
            double d = 0.6 * this.getScale();
            double e = 1.8 * this.getScale();

            this.getWorld().addParticle(EntityEffectParticleEffect.create(ParticleTypes.ENTITY_EFFECT, r, g, b),
                    this.getX() + j * d, this.getY() + e, this.getZ() + k * d, 0, 0, 0);
            this.getWorld().addParticle(EntityEffectParticleEffect.create(ParticleTypes.ENTITY_EFFECT, r, g, b),
                    this.getX() - j * d, this.getY() + e, this.getZ() - k * d, 0, 0, 0);
        }

        if (this.getWorld().isClient()) {
            setupAnimationStates();
        }
        if (!this.getWorld().isClient() && this.age % getCooldownMultiplier() == 0) {
            this.tickCooldowns(this);
        }
    }

    private void coordinateArchetype() {
        Box searchBox = this.getBoundingBox().expand(COORDINATION_RADIUS_XZ, COORDINATION_RADIUS_Y, COORDINATION_RADIUS_XZ);
        List<EldritchLuminaryEntity> nearbyLuminaries = this.getWorld().getEntitiesByClass(
                EldritchLuminaryEntity.class, searchBox, LivingEntity::isAlive
        );

        int groupSize = nearbyLuminaries.size();

        long pyroCount = nearbyLuminaries.stream().filter(l -> l.getArchetype() == LuminaryArchetype.PYROMANCER).count();
        long stormCount = nearbyLuminaries.stream().filter(l -> l.getArchetype() == LuminaryArchetype.STORM_WARDEN).count();
        long shadowCount = nearbyLuminaries.stream().filter(l -> l.getArchetype() == LuminaryArchetype.SHADOW_SUMMONER).count();
        long supportCount = nearbyLuminaries.stream().filter(l -> l.getArchetype() == LuminaryArchetype.SUPPORT).count();

        int requiredSupports = LUMINARIES_PER_SUPPORT > 0 ? (groupSize / LUMINARIES_PER_SUPPORT) : 0;

        LuminaryArchetype chosen;
        if (supportCount < requiredSupports) {
            chosen = LuminaryArchetype.SUPPORT;
        } else {
            long minCombat = Math.min(pyroCount, Math.min(stormCount, shadowCount));

            List<LuminaryArchetype> deficientRoles = new ArrayList<>();
            if (pyroCount == minCombat) deficientRoles.add(LuminaryArchetype.PYROMANCER);
            if (stormCount == minCombat) deficientRoles.add(LuminaryArchetype.STORM_WARDEN);
            if (shadowCount == minCombat) deficientRoles.add(LuminaryArchetype.SHADOW_SUMMONER);

            chosen = deficientRoles.get(this.random.nextInt(deficientRoles.size()));
        }

        this.setArchetype(chosen);
        this.setCoordinated(true);
    }

    private void rebuildSpellLoadout() {
        this.addUniversalSpells();
        switch (this.getArchetype()) {
            case PYROMANCER -> applyPyromancer();
            case STORM_WARDEN -> applyStormWarden();
            case SHADOW_SUMMONER -> applyShadowSummoner();
            case SUPPORT -> applySupport();
            default -> applyPyromancer();
        }
    }

    private void applySupport() {
        this.addSpell(new Spell.InstancedSpell(ModSpells.POTION, GrabBag.fromMap(new HashMap<>() {{
            put("effect", "minecraft:regeneration");
            put("duration", 80);
            put("cooldown", getSpellWaitAmount(120));
            put("globalCooldown", 60);
        }})), 0, 24, 65, -1, -1, -1, 4.5f);

        this.addSpell(
                new Spell.InstancedSpell(
                        ModSpells.LUMINARY_EMPOWER,
                        GrabBag.fromMap(
                                new HashMap<>() {{
                                    put("radius", 20.0D);
                                    put("duration", 160);
                                    put("amplifier", 0);
                                    put("maxTargets", 4);
                                    put("cooldown", getSpellWaitAmount(12));
                                    put("globalCooldown", 45);
                                }}
                        )
                ),
                0, 36, -1, -1, -1, -1, 4.5F
        );

        this.addSpell(
                new Spell.InstancedSpell(
                        ModSpells.TRIGGERED_POTION,
                        GrabBag.fromMap(
                                new HashMap<>() {{
                                    put("effect", "minecraft:regeneration");
                                    put("percentHealth", 0.70);
                                    put("duration", 180);
                                    put("amplifier", 1);
                                    put("cooldown", getSpellWaitAmount(18));
                                    put("globalCooldown", 40);
                                }}
                        )
                ),
                0, 36, 80, -1, -1, -1, 4.0F
        );

        this.addSpell(
                new Spell.InstancedSpell(
                        ModSpells.LOCALIZED_STORM_PUSH,
                        GrabBag.fromMap(
                                new HashMap<>() {{
                                    put("shootStrength", 2.0D);
                                    put("verticalMultiplier", 1.5D);
                                    put("cooldown", getSpellWaitAmount(4));
                                    put("globalCooldown", 35);
                                }}
                        )
                ),
                0, 10, -1, -1, -1, -1, 2.0F
        );

        this.addSpell(
                new Spell.InstancedSpell(
                        ModSpells.ICE_BLOCK,
                        GrabBag.fromMap(
                                new HashMap<>() {{
                                    put("cooldown", getSpellWaitAmount(12));
                                    put("globalCooldown", 60);
                                }}
                        )
                ),
                8, 24, -1, -1, -1, -1, 1.2F
        );

        this.addSpell(
                new Spell.InstancedSpell(
                        ModSpells.SHADOW_STEP,
                        GrabBag.fromMap(
                                new HashMap<>() {{
                                    put("cooldown", getSpellWaitAmount(8));
                                    put("globalCooldown", 40);
                                }}
                        )
                ),
                0, 14, -1, -1, -1, -1, 1.0F
        );
    }

    private void applyPyromancer() {
        this.addSpell(new Spell.InstancedSpell(ModSpells.FIREBALL, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(1));
            put("level", 2);
            put("globalCooldown", 30);
        }})), 0, 32, -1, -1, -1, -1, 1.8f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.FLAME_BURST, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(12));
            put("globalCooldown", 60);
        }})), 0, 12, -1, -1, -1, -1, 1.5f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.BLAZE_STORM, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(15));
            put("globalCooldown", 50);
        }})), 0, 16, -1, -1, -1, -1, 1.4f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.FIRE_STORM, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(25));
            put("globalCooldown", 60);
        }})), 0, 20, -1, -1, -1, -1, 1.6f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.DRAGONS_BREATH, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(12));
            put("globalCooldown", 60);
        }})), 0, 12, -1, -1, -1, -1, 2.0f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.LOCALIZED_STORM_PUSH, GrabBag.fromMap(new HashMap<>() {{
            put("shootStrength", 2.0d);
            put("verticalMultiplier", 1.5d);
            put("cooldown", getSpellWaitAmount(3));
            put("globalCooldown", 35);
        }})), 0, 10, -1, -1, -1, -1, 1.2f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.GEYSER_STEP, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(6));
            put("globalCooldown", 40);
        }})), 0, 12, -1, -1, -1, -1, 0.6f);
    }

    private void applyStormWarden() {
        this.addSpell(new Spell.InstancedSpell(ModSpells.ICE_BLOCK, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(6));
            put("globalCooldown", 55);
        }})), 8, 24, -1, -1, -1, -1, 1.1f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.EARTH_SPIKE_LINE, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(4));
            put("globalCooldown", 45);
        }})), 0, 18, -1, -1, -1, -1, 1.5f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.WIND_TORNADO, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(8));
            put("globalCooldown", 55);
        }})), 0, 16, -1, -1, -1, -1, 1.4f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.LOCALIZED_STORM_PUSH, GrabBag.fromMap(new HashMap<>() {{
            put("shootStrength", 2.0d);
            put("verticalMultiplier", 1.5d);
            put("cooldown", getSpellWaitAmount(3));
            put("globalCooldown", 35);
        }})), 0, 10, -1, -1, -1, -1, 1.3f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.LIGHTNING_STRIKE, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(10));
            put("globalCooldown", 45);
        }})), 0, 32, -1, -1, -1, -1, 1.6f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.WATER_BLAST, GrabBag.fromMap(new HashMap<>() {{
            put("noGravity", true);
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 40);
        }})), 0, 24, -1, -1, -1, -1, 1.4f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.TEMPESTS_CALL, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(30));
            put("globalCooldown", 65);
        }})), 0, 32, -1, -1, -1, -1, 1.6f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.FROST_REFLEX, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(32));
            put("activeTicks", getSpellWaitAmount(24));
            put("globalCooldown", 30);
        }})), 0, 32, -1, -1, 85, -1, 1.5f);
    }

    private void applyShadowSummoner() {
        this.addSpell(new Spell.InstancedSpell(ModSpells.ELDRITCH_TETHER, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(15));
            put("tetherRadius", 5.0d);
            put("globalCooldown", 30);
        }})), 0, 32, -1, -1, -1, -1, 1.8f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.ABYSSAL_SHARDS, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(10));
            put("damage", 1.0d);
            put("globalCooldown", 40);
        }})), 0, 32, -1, -1, -1, -1, 2.0f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.RAISE_UNDEAD_INSTANT, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(15));
            put("globalCooldown", 50);
        }})), 0, 32, -1, -1, -1, -1, 1.5f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.SHULKER_BULLET, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(3));
            put("globalCooldown", 25);
        }})), 0, 48, -1, -1, -1, -1, 1.6f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.LIFE_STEAL, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(8));
            put("globalCooldown", 35);
        }})), 0, 20, 80, -1, -1, -1, 1.6f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.SHADOW_STEP, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 30);
        }})), 0, 16, -1, -1, -1, -1, 1.2f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.PURGE_BOLT, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(4));
            put("globalCooldown", 30);
        }})), 0, 32, -1, -1, -1, -1, 1.2f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.CREEPER_WALL_EXPLOSIVE_TRAP, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(12));
            put("globalCooldown", 55);
        }})), 0, 18, -1, -1, -1, -1, 1.5f);
    }

    private void addUniversalSpells() {
        this.addSpell(new Spell.InstancedSpell(ModSpells.ELDRITCH_ILLUSION, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(20));
            put("globalCooldown", 50);
        }})), 0, 32, -1, -1, -1, -1, 0.8f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.PURGE_BOLT, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 20);
        }})), 0, 64, -1, -1, -1, -1, 0f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.DISSOLUTION, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 20);
        }})), 0, 64, -1, -1, -1, -1, 0.0f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.TRIGGERED_POTION, GrabBag.fromMap(new HashMap<>() {{
            put("effect", "minecraft:regeneration");
            put("percentHealth", 0.5);
            put("duration", 200);
            put("amplifier", 1);
            put("cooldown", getSpellWaitAmount(40));
            put("globalCooldown", 35);
        }})), 0, 48, 50, -1, -1, -1, 2.0f);

        this.addSpell(new Spell.InstancedSpell(ModSpells.POTION, GrabBag.fromMap(new HashMap<>() {{
            put("effect", "minecraft:invisibility");
            put("duration", 200);
            put("cooldown", getSpellWaitAmount(30));
            put("globalCooldown", 35);
        }})), 0, 15, 35, -1, -1, -1, 1.2f);
    }

    private int getSpellWaitAmount(int amount) {
        return (((amount) * (GLOBAL_DELAY + castTime)) + 1);
    }

    private int getCooldownMultiplier() {
        return switch (this.getWorld().getDifficulty()) {
            case PEACEFUL -> 20;
            case EASY -> 3;
            case NORMAL -> 2;
            case HARD -> 1;
        };
    }

    private void castCurrentSpellAt(LivingEntity target) {
        SpellDataStore data = getSpellDataStore(this);
        Spell spell = data.getSpell();
        GrabBag args = data.getArgs();

        if (spell == null || target == null) {
            return;
        }

        forceLookAtTarget();
        setGlobalCastDelay(Math.max(15, args.getInt("globalCooldown", 25)));

        Vec3d origin = this.getPos().add(0.0D, this.getStandingEyeHeight(), 0.0D);
        Vec3d direction;

        if (spell == ModSpells.FIREBALL) {
            Vec3d aimPoint = this.brain.getAimPoint(new Spell.InstancedSpell(spell, args), target);
            Vec3d difference = aimPoint.subtract(origin);
            direction = difference.lengthSquared() > 0.0001D
                    ? difference.normalize()
                    : this.getRotationVector();
        } else {
            Vec3d targetCenter = target.getPos().add(0.0D, target.getStandingEyeHeight() * 0.55D, 0.0D);
            Vec3d difference = targetCenter.subtract(origin);
            direction = difference.lengthSquared() > 0.0001D
                    ? difference.normalize()
                    : this.getRotationVector();
        }

        Spell.SpellContext ctx = new Spell.SpellContext(
                this.getWorld(),
                origin,
                direction,
                data,
                this,
                target
        );

        spell.tryUse(ctx, args);
    }

    private void castCurrentSpellAt() {
        SpellDataStore data = getSpellDataStore(this);
        Spell spell = data.getSpell();
        GrabBag args = data.getArgs();

        if (spell == null) {
            return;
        }

        setGlobalCastDelay(Math.max(15, args.getInt("globalCooldown", 25)));

        Vec3d origin = this.getPos().add(0.0D, this.getStandingEyeHeight(), 0.0D);
        Vec3d direction = this.getRotationVector();

        Spell.SpellContext ctx = new Spell.SpellContext(
                this.getWorld(),
                origin,
                direction,
                data,
                this,
                null
        );

        spell.tryUse(ctx, args);
    }

    public Spell.InstancedSpell getCurrentSpellInstance() {
        String spellIdString = this.dataTracker.get(CURRENT_SPELL);
        if (spellIdString == null || spellIdString.isEmpty()) {
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        Identifier id = Identifier.tryParse(spellIdString);
        Spell spell = ModRegistries.SPELL.get(id);

        NbtCompound argsNbt = this.dataTracker.get(SPELL_ARGS);
        GrabBag args = argsNbt != null ? GrabBag.fromNBT(argsNbt) : GrabBag.empty();

        return new Spell.InstancedSpell(spell, args);
    }

    public void setCurrentSpellInstance(Spell spell, @Nullable GrabBag args) {
        Identifier id = ModRegistries.SPELL.getId(spell);
        if (id == null) return;

        boolean exists = this.getAllSpellInstances().stream()
                .anyMatch(inst -> ModRegistries.SPELL.getId(inst.spell()).equals(id));
        this.getSpellDataStore(this).setSpell(spell, args);
        if (exists) {
            this.dataTracker.set(CURRENT_SPELL, id.toString());
            this.dataTracker.set(SPELL_ARGS, args != null ? GrabBag.toNBT(args) : new NbtCompound());
        }
    }

    public boolean canUseSpell(Spell.InstancedSpell spellInstance) {
        if (spellInstance == null || spellInstance.spell() == ModSpells.EMPTY) return false;
        if (brain != null && !brain.canUseSelfHealSpell(spellInstance)) return false;

        SpellDataStore data = getSpellDataStore(this);
        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null) return false;

        Identifier id = ModRegistries.SPELL.getId(spellInstance.spell());
        if (id == null || !nbt.contains(id.toString())) return false;

        double distance = this.target != null ? this.distanceTo(this.target) : 0.0;
        if (spellInstance.spell() == ModSpells.LUMINARY_EMPOWER) {
            distance = 0.0D;
        }
        double selfHealthPercent = (this.getHealth() / this.getMaxHealth()) * 100.0;
        double targetHealthPercent = (this.target != null && this.target.getMaxHealth() > 0)
                ? (this.target.getHealth() / this.target.getMaxHealth()) * 100.0
                : 100.0;

        boolean targetOnFire = (this.target != null && this.target.isOnFire());

        if (targetOnFire && (spellInstance.spell() == ModSpells.WATER_WAVE || spellInstance.spell() == ModSpells.WATER_BLAST))
            return false;
        if (this.target != null && this.target.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)
                && spellInstance.spell().getSpellType() == SpellTypes.FIRE)
            return false;

        NbtCompound spellData = nbt.getCompound(id.toString());

        double min = spellData.getDouble("minDistance");
        double max = spellData.getDouble("maxDistance");
        double belowLife = spellData.contains("belowLife") ? spellData.getDouble("belowLife") : -1;
        double aboveLife = spellData.contains("aboveLife") ? spellData.getDouble("aboveLife") : -1;
        double targetBelowLife = spellData.getDouble("targetBelowLife");
        double targetAboveLife = spellData.getDouble("targetAboveLife");

        if (belowLife == -1) belowLife = 100.0;
        if (aboveLife == -1) aboveLife = 0.0;
        if (targetBelowLife <= 0) targetBelowLife = 100.0;
        if (targetAboveLife <= 0) targetAboveLife = 0.0;

        boolean withinDistance = (max <= 0 || (distance >= min && distance <= max));
        boolean withinSelfHealth = (selfHealthPercent <= belowLife && selfHealthPercent >= aboveLife);
        boolean withinTargetHealth = (targetHealthPercent <= targetBelowLife && targetHealthPercent >= targetAboveLife);

        var cd = spellInstance.spell().getCooldown(spellInstance.args(), this);
        boolean cooldownReady = data.getCooldown(cd) <= 0;

        return withinDistance && withinSelfHealth && withinTargetHealth && cooldownReady;
    }

    public Spell.InstancedSpell chooseRandomCurrentSpell() {
        SpellDataStore data = getSpellDataStore(this);

        if (getGlobalCastDelay() > 0) {
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        List<Spell.InstancedSpell> spells = getAllSpellInstances();
        if (spells.isEmpty()) {
            setCurrentSpellInstance(ModSpells.EMPTY, GrabBag.empty());
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        double distance = this.target != null ? this.getPos().distanceTo(this.target.getPos()) : 0.0;
        double selfHealthPercent = (this.getHealth() / this.getMaxHealth()) * 100.0;
        double targetHealthPercent = (this.target != null && this.target.getMaxHealth() > 0)
                ? (this.target.getHealth() / this.target.getMaxHealth()) * 100.0
                : 100.0;

        NbtCompound nbt = this.dataTracker.get(SPELLS);
        List<Spell.InstancedSpell> validSpells = new ArrayList<>();
        List<Float> weights = new ArrayList<>();

        if (this.isOnFire() && !this.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            Spell.InstancedSpell fallback = new Spell.InstancedSpell(ModSpells.POTION, GrabBag.fromMap(new HashMap<>() {{
                put("effect", "minecraft:fire_resistance");
                put("duration", 240);
                put("cooldown", 100);
            }}));
            setCurrentSpellInstance(fallback.spell(), fallback.args());
            return fallback;
        }

        boolean targetOnFire = (this.target != null && this.target.isOnFire());
        var pb = new Spell.InstancedSpell(ModSpells.PURGE_BOLT, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 20);
        }}));
        var ds = new Spell.InstancedSpell(ModSpells.DISSOLUTION, GrabBag.fromMap(new HashMap<>() {{
            put("cooldown", getSpellWaitAmount(5));
            put("globalCooldown", 20);
        }}));

        if (this.target != null && (this.target.hasStatusEffect(StatusEffects.REGENERATION)
                || this.target.hasStatusEffect(StatusEffects.RESISTANCE)
                || this.target.hasStatusEffect(StatusEffects.ABSORPTION))) {
            if (canUseSpell(pb)) {
                setCurrentSpellInstance(pb.spell(), pb.args());
                return pb;
            }
        }
        if (this.hasStatusEffect(StatusEffects.WEAKNESS)
                || (this.target != null && (this.target.hasStatusEffect(ModStatusEffects.FRAGILITY)
                || this.target.hasStatusEffect(StatusEffects.SLOWNESS)))) {
            if (canUseSpell(ds)) {
                setCurrentSpellInstance(ds.spell(), ds.args());
                return ds;
            }
        }

        for (Spell.InstancedSpell spellInstance : spells) {
            Identifier id = ModRegistries.SPELL.getId(spellInstance.spell());
            if (id == null || nbt == null || !nbt.contains(id.toString())) continue;
            if (brain != null && !brain.canUseSelfHealSpell(spellInstance)) continue;

            if (targetOnFire && (spellInstance.spell() == ModSpells.WATER_WAVE && spellInstance.spell() == ModSpells.WATER_BLAST)) continue;
            if (this.target != null && this.target.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)
                    && spellInstance.spell().getSpellType() == SpellTypes.FIRE) {
                if (canUseSpell(pb)) {
                    setCurrentSpellInstance(pb.spell(), pb.args());
                    return pb;
                } else {
                    continue;
                }
            }

            NbtCompound spellData = nbt.getCompound(id.toString());
            double belowLife = spellData.contains("belowLife") ? spellData.getDouble("belowLife") : 100.0;
            double aboveLife = spellData.contains("aboveLife") ? spellData.getDouble("aboveLife") : 0.0;
            double targetBelowLife = spellData.contains("targetBelowLife") ? spellData.getDouble("targetBelowLife") : 100.0;
            double targetAboveLife = spellData.contains("targetAboveLife") ? spellData.getDouble("targetAboveLife") : 0.0;
            float weight = spellData.contains("weight") ? spellData.getFloat("weight") : 1.0f;
            double min = spellData.getDouble("minDistance");
            double max = spellData.getDouble("maxDistance");

            var cd = spellInstance.spell().getCooldown(spellInstance.args(), this);
            int currentCD = data.getCooldown(cd);

            boolean withinDistance = (max <= 0 || (distance >= min && distance <= max));
            boolean withinSelfHealth = (selfHealthPercent <= (belowLife <= 0 ? 100 : belowLife) && selfHealthPercent >= aboveLife);
            boolean withinTargetHealth = (targetHealthPercent <= (targetBelowLife <= 0 ? 100 : targetBelowLife) && targetHealthPercent >= targetAboveLife);
            boolean cdReady = currentCD <= 0;

            if (withinDistance && withinSelfHealth && withinTargetHealth && cdReady) {
                float finalWeight = weight;
                if (distance < 4.0f && max <= 8.0f) finalWeight *= 2.0f;

                validSpells.add(spellInstance);
                weights.add(finalWeight);
            }
        }

        if (validSpells.isEmpty()) {
            setCurrentSpellInstance(ModSpells.EMPTY, GrabBag.empty());
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        float totalWeight = 0.0f;
        for (float w : weights) totalWeight += w;

        float randomPoint = this.random.nextFloat() * totalWeight;
        for (int i = 0; i < validSpells.size(); i++) {
            randomPoint -= weights.get(i);
            if (randomPoint <= 0) {
                Spell.InstancedSpell chosen = validSpells.get(i);
                setCurrentSpellInstance(chosen.spell(), chosen.args());
                return chosen;
            }
        }

        return validSpells.getFirst();
    }

    public void setSpellEmpty() {
        Identifier id = ModRegistries.SPELL.getId(ModSpells.EMPTY);
        if (id != null) {
            this.dataTracker.set(CURRENT_SPELL, id.toString());
            this.dataTracker.set(SPELL_ARGS, new NbtCompound());
        }
    }

    public int getGlobalCastDelay() {
        return this.dataTracker.get(GLOBAL_CAST_DELAY);
    }

    public void setGlobalCastDelay(int ticks) {
        float healthPercent = this.getHealth() / this.getMaxHealth();
        int finalTicks = Math.max(0, ticks);

        if (healthPercent < 0.6f) {
            finalTicks = Math.round(finalTicks * 0.8f);
        }

        if (brain != null) {
            finalTicks = Math.round(finalTicks * brain.getCastDelayScale());
        }

        finalTicks = Math.min(MAX_GLOBAL_CAST_DELAY, finalTicks);
        this.dataTracker.set(GLOBAL_CAST_DELAY, finalTicks);
    }

    public int getCastTime() {
        return this.dataTracker.get(SPELL_CAST_TIME);
    }

    public void setCastTime(int time) {
        this.dataTracker.set(SPELL_CAST_TIME, time);
    }

    public int getIllusionTime() {
        return this.dataTracker.get(ILLUSION_TIME);
    }

    public void setIllusionTime(int time) {
        this.dataTracker.set(ILLUSION_TIME, time);
    }

    public Spell getCurrentSpell() {
        return getCurrentSpellInstance().spell();
    }

    public GrabBag getCurrentArgs() {
        return getCurrentSpellInstance().args();
    }

    public void setCurrentSpellNoArgs(Spell spell) {
        setCurrentSpellInstance(spell, GrabBag.empty());
    }

    public void addSpell(Spell.InstancedSpell instance, double minDistance, double maxDistance, double belowLife, double aboveLife, double targetBelowLife, double targetAboveLife, float weight) {
        if (instance == null || instance.spell() == null) return;

        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null) {
            nbt = new NbtCompound();
        } else {
            nbt = nbt.copy();
        }

        Identifier id = ModRegistries.SPELL.getId(instance.spell());
        if (id == null) return;

        NbtCompound spellData = new NbtCompound();
        spellData.put("args", GrabBag.toNBT(instance.args()));
        spellData.putDouble("minDistance", minDistance);
        spellData.putDouble("maxDistance", maxDistance);
        spellData.putDouble("belowLife", belowLife);
        spellData.putDouble("aboveLife", aboveLife);
        spellData.putDouble("targetBelowLife", targetBelowLife);
        spellData.putDouble("targetAboveLife", targetAboveLife);
        spellData.putFloat("weight", weight);

        nbt.put(id.toString(), spellData);
        this.dataTracker.set(SPELLS, nbt);
    }

    @Nullable
    public Spell.InstancedSpell getSpellInstance(int index) {
        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null || nbt.isEmpty()) {
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        String spellId = nbt.getKeys().stream().skip(index).findFirst().orElse(null);
        if (spellId == null) {
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        Spell spell = ModRegistries.SPELL.get(Identifier.tryParse(spellId));
        if (spell == null) {
            return new Spell.InstancedSpell(ModSpells.EMPTY, GrabBag.empty());
        }

        NbtCompound spellData = nbt.getCompound(spellId);
        GrabBag args = spellData.contains("args", NbtElement.COMPOUND_TYPE)
                ? GrabBag.fromNBT(spellData.getCompound("args"))
                : GrabBag.fromNBT(spellData);

        return new Spell.InstancedSpell(spell, args);
    }

    public List<Spell.InstancedSpell> getAllSpellInstances() {
        List<Spell.InstancedSpell> list = new ArrayList<>();
        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null || nbt.isEmpty()) return list;

        for (String key : nbt.getKeys()) {
            Spell spell = ModRegistries.SPELL.get(Identifier.tryParse(key));
            if (spell == null) continue;

            NbtCompound spellData = nbt.getCompound(key);
            GrabBag args = spellData.contains("args", NbtElement.COMPOUND_TYPE)
                    ? GrabBag.fromNBT(spellData.getCompound("args"))
                    : GrabBag.fromNBT(spellData);

            list.add(new Spell.InstancedSpell(spell, args));
        }

        return list;
    }

    public void removeSpell(Spell.InstancedSpell instance) {
        if (instance == null || instance.spell() == null) return;

        NbtCompound nbt = this.dataTracker.get(SPELLS);
        if (nbt == null) return;

        Identifier id = ModRegistries.SPELL.getId(instance.spell());
        if (id == null || !nbt.contains(id.toString())) return;

        nbt.remove(id.toString());
        this.dataTracker.set(SPELLS, nbt);
    }

    @Override
    public SpellDataStore getSpellDataStore(LivingEntity entity) {
        return new SpellDataStore() {
            @Override
            public Spell getSpell() {
                String spellName = dataTracker.get(CURRENT_SPELL);
                return ModRegistries.SPELL.get(Identifier.tryParse(spellName));
            }

            @Override
            public GrabBag getArgs() {
                NbtCompound argsNbt = dataTracker.get(SPELL_ARGS);
                if (argsNbt == null || argsNbt.isEmpty()) {
                    return GrabBag.empty();
                }
                if (argsNbt.contains("args", NbtElement.COMPOUND_TYPE)) {
                    argsNbt = argsNbt.getCompound("args");
                }
                return GrabBag.fromNBT(argsNbt);
            }

            @Override
            public void setSpell(Spell spell, GrabBag args) {
                dataTracker.set(CURRENT_SPELL, Objects.requireNonNull(ModRegistries.SPELL.getId(spell)).toString());
                dataTracker.set(SPELL_ARGS, args != null ? GrabBag.toNBT(args) : new NbtCompound());
            }

            @Override
            public int getCooldown(@Nullable Spell.SpellCooldown cooldown) {
                if (cooldown == null) return 0;
                NbtCompound cooldowns = dataTracker.get(SPELL_COOLDOWN);
                return cooldowns.contains(cooldown.key().toString())
                        ? cooldowns.getInt(cooldown.key().toString())
                        : 0;
            }

            @Override
            public float getCooldownPercent(@Nullable Spell.SpellCooldown cooldown) {
                int cd = getCooldown(cooldown);
                return cd / (float) (cooldown != null ? cooldown.ticks() : 1);
            }

            @Override
            public void setCooldown(@Nullable Spell.SpellCooldown cooldown) {
                if (cooldown == null) return;
                NbtCompound cooldowns = dataTracker.get(SPELL_COOLDOWN).copy();
                cooldowns.putInt(cooldown.key().toString(), cooldown.ticks());
                dataTracker.set(SPELL_COOLDOWN, cooldowns);
            }
        };
    }

    @Override
    public void tickCooldowns(LivingEntity entity) {
        NbtCompound cooldowns = dataTracker.get(SPELL_COOLDOWN).copy();
        boolean updated = false;

        for (String key : new HashSet<>(cooldowns.getKeys())) {
            int ticks = cooldowns.getInt(key);
            if (ticks > 0) {
                cooldowns.putInt(key, ticks - 1);
                updated = true;
            } else {
                cooldowns.remove(key);
                updated = true;
            }
        }

        if (updated) {
            dataTracker.set(SPELL_COOLDOWN, cooldowns);
        }
    }

    @Override
    public int getAngerTime() {
        return 0;
    }

    @Override
    public void setAngerTime(int angerTime) {
    }

    @Nullable
    @Override
    public UUID getAngryAt() {
        return null;
    }

    @Nullable
    @Override
    public LivingEntity getTarget() {
        return this.target;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        this.target = target;
    }

    @Override
    public void setAngryAt(@Nullable UUID angryAt) {
    }

    @Override
    public void chooseRandomAngerTime() {
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Archetype", this.getArchetype().getId());
        nbt.put("SpellCooldowns", this.dataTracker.get(SPELL_COOLDOWN));
        nbt.putString("CurrentSpell", this.dataTracker.get(CURRENT_SPELL));
        nbt.put("SpellArgs", this.dataTracker.get(SPELL_ARGS));
        nbt.put("Spells", this.dataTracker.get(SPELLS));
        nbt.putInt("SpellCastTime", this.dataTracker.get(SPELL_CAST_TIME));
        nbt.putInt("IllusionTime", this.dataTracker.get(ILLUSION_TIME));
        nbt.putInt("GlobalCastDelay", this.dataTracker.get(GLOBAL_CAST_DELAY));
        nbt.putBoolean("Coordinated", this.dataTracker.get(COORDINATED));
        nbt.putInt("RecentPlayerHitTicks", this.recentPlayerHitTicks);
        if (this.lastPlayerAttackerUuid != null) {
            nbt.putUuid("LastPlayerAttacker", this.lastPlayerAttackerUuid);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Archetype")) {
            this.setArchetype(LuminaryArchetype.fromId(nbt.getInt("Archetype")));
        }
        if (nbt.contains("SpellCooldowns")) {
            this.dataTracker.set(SPELL_COOLDOWN, nbt.getCompound("SpellCooldowns"));
        }
        if (nbt.contains("CurrentSpell")) {
            this.dataTracker.set(CURRENT_SPELL, nbt.getString("CurrentSpell"));
        }
        if (nbt.contains("SpellArgs")) {
            this.dataTracker.set(SPELL_ARGS, nbt.getCompound("SpellArgs"));
        }
        if (nbt.contains("Spells")) {
            this.dataTracker.set(SPELLS, nbt.getCompound("Spells"));
        }
        if (nbt.contains("SpellCastTime")) {
            this.dataTracker.set(SPELL_CAST_TIME, nbt.getInt("SpellCastTime"));
        }
        if (nbt.contains("IllusionTime")) {
            this.dataTracker.set(ILLUSION_TIME, nbt.getInt("IllusionTime"));
        }
        if (nbt.contains("GlobalCastDelay")) {
            this.dataTracker.set(GLOBAL_CAST_DELAY, nbt.getInt("GlobalCastDelay"));
        }
        if (nbt.contains("Coordinated")) {
            this.dataTracker.set(COORDINATED, nbt.getBoolean("Coordinated"));
        }
        if (nbt.contains("RecentPlayerHitTicks")) {
            this.recentPlayerHitTicks = nbt.getInt("RecentPlayerHitTicks");
        }
        if (nbt.containsUuid("LastPlayerAttacker")) {
            this.lastPlayerAttackerUuid = nbt.getUuid("LastPlayerAttacker");
        }
    }
}