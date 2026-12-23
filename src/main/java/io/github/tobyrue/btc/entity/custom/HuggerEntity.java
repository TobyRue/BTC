package io.github.tobyrue.btc.entity.custom;

import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.entity.ai.*;
import io.github.tobyrue.btc.item.ModItems;
import io.github.tobyrue.xml.util.Nullable;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.entity.passive.OcelotEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.recipe.Ingredient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;
import java.util.Map;

public class HuggerEntity extends HostileEntity {
    private static final TrackedData<Boolean> WINDING_UP = DataTracker.registerData(HuggerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Float> SURFACE_NORMAL_X =
            DataTracker.registerData(HuggerEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SURFACE_NORMAL_Y =
            DataTracker.registerData(HuggerEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SURFACE_NORMAL_Z =
            DataTracker.registerData(HuggerEntity.class, TrackedDataHandlerRegistry.FLOAT);

    private static final List<Class<? extends LivingEntity>> CONTROLLABLE_CLASSES =
            List.of(ZombieEntity.class, AbstractSkeletonEntity.class);

    private LurkerNavigation lurkerNavigation;

    public HuggerEntity(EntityType<? extends HostileEntity> entityType, World world) {
        super(entityType, world);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new PanicInFireGoal(this, 1.25D));
        this.goalSelector.add(1, new AvoidSpecificBlocksGoal(this, 1.1D, 4.0D, List.of(
                ModBlocks.SALT_BUD,
                ModBlocks.SALT_CLUSTER,
                ModBlocks.SALT_CRYSTAL,
                ModBlocks.SALTY_CALCITE,
                ModBlocks.SALT_BLOCK
        )));
        this.targetSelector.add(1, new WeightedActiveTargetGoal(this, Map.of(
                PlayerEntity.class, 50,
                ZombieEntity.class, 50,
                AbstractSkeletonEntity.class, 50,
                LivingEntity.class, 10
        ), List.of(KeyGolemEntity.class), entity -> false, this::isValidTargetCandidate));
        this.goalSelector.add(2, new ControlMountGoal(this, CONTROLLABLE_CLASSES));
        this.goalSelector.add(3, new PounceAndRideGoal(this, 0.6F, CONTROLLABLE_CLASSES));

        this.goalSelector.add(3, new FleeEntityGoal<>(this, OcelotEntity.class, 6.0F, (double)1.0F, 1.2));
        this.goalSelector.add(3, new FleeEntityGoal<>(this, CatEntity.class, 6.0F, (double)1.0F, 1.2));

        this.goalSelector.add(4, new TemptGoal(this, 1.3D, Ingredient.ofItems(ModItems.TRIAL_JERKY), false));

        this.goalSelector.add(6, new LurkAboveGoal(this, this.lurkerNavigation, 1.0D, 10, 6, 40));
    }


    public boolean isControllableTarget(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        for (Class<? extends LivingEntity> clazz : CONTROLLABLE_CLASSES) {
            if (clazz.isInstance(entity)) {
                return true;
            }
        }
        return false;
    }

    public boolean isValidTargetCandidate(LivingEntity entity) {
        if (entity == null
                || entity instanceof HuggerEntity
                || entity == this.getVehicle()
                || !entity.getPassengerList().isEmpty()
                || !entity.isAlive()) {
            return false;
        }

        if (entity instanceof TameableEntity || entity instanceof OcelotEntity) {
            return false;
        }

        if (isControllableTarget(entity) && entity.hasVehicle()) {
            return false;
        }

        if (entity instanceof PlayerEntity player) {
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
        }

        return true;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(WINDING_UP, false);
        builder.add(SURFACE_NORMAL_X, 0.0F);
        builder.add(SURFACE_NORMAL_Y, 1.0F);
        builder.add(SURFACE_NORMAL_Z, 0.0F);
    }

    public boolean isWindingUp() {
        return this.dataTracker.get(WINDING_UP);
    }

    public void setWindingUp(boolean windingUp) {
        this.dataTracker.set(WINDING_UP, windingUp);
    }

    public Vec3d getSurfaceNormal() {
        Vec3d v = new Vec3d(
                this.dataTracker.get(SURFACE_NORMAL_X),
                this.dataTracker.get(SURFACE_NORMAL_Y),
                this.dataTracker.get(SURFACE_NORMAL_Z)
        );
        return v.lengthSquared() > 1.0e-5 ? v.normalize() : new Vec3d(0.0, 1.0, 0.0);
    }

    public void setSurfaceNormal(Vec3d normal) {
        Vec3d n = normal.lengthSquared() > 1.0e-5 ? normal.normalize() : new Vec3d(0.0, 1.0, 0.0);
        this.dataTracker.set(SURFACE_NORMAL_X, (float) n.x);
        this.dataTracker.set(SURFACE_NORMAL_Y, (float) n.y);
        this.dataTracker.set(SURFACE_NORMAL_Z, (float) n.z);
    }

    private Vec3d computeSurfaceNormal() {
        Box box = this.getBoundingBox();
        double yMid = (box.minY + box.maxY) * 0.5;
        double probe = 0.08;

        double nx = 0.0;
        double nz = 0.0;

        if (this.horizontalCollision) {
            if (isSolid(BlockPos.ofFloored(box.minX - probe, yMid, this.getZ()))) nx += 1.0;
            if (isSolid(BlockPos.ofFloored(box.maxX + probe, yMid, this.getZ()))) nx -= 1.0;
            if (isSolid(BlockPos.ofFloored(this.getX(), yMid, box.minZ - probe))) nz += 1.0;
            if (isSolid(BlockPos.ofFloored(this.getX(), yMid, box.maxZ + probe))) nz -= 1.0;
        }

        Vec3d wallNormal = new Vec3d(nx, 0.0, nz);
        if (wallNormal.lengthSquared() > 1.0e-5) {
            return wallNormal.normalize();
        }

        if (!this.isOnGround() && isSolid(BlockPos.ofFloored(this.getX(), box.maxY + probe, this.getZ()))) {
            return new Vec3d(0.0, -1.0, 0.0);
        }

        return new Vec3d(0.0, 1.0, 0.0);
    }

    private boolean isSolid(BlockPos pos) {
        return this.getWorld().getBlockState(pos).isSolidBlock(this.getWorld(), pos);
    }

    public static DefaultAttributeContainer.Builder createHuggerEntityAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 8f)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3f)
                .add(EntityAttributes.GENERIC_ARMOR, 2f)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4f)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1f)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1)
                .add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY, 1)
                .add(EntityAttributes.GENERIC_ATTACK_SPEED, 0.75f);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.isOf(DamageTypes.FALL)) {
            return super.damage(source, amount*0.25f);
        }
        return super.damage(source, amount);
    }

    @Override
    public boolean hurtByWater() {
        return false;
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        this.lurkerNavigation = new LurkerNavigation(this, world);
        return this.lurkerNavigation;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient) {
            LivingEntity currentTarget = this.getTarget();
            if (currentTarget != null) {
                boolean gainedPassenger = !currentTarget.getPassengerList().isEmpty();
                boolean invalidControllable = isControllableTarget(currentTarget)
                        && (gainedPassenger || currentTarget.hasVehicle());
                if (invalidControllable || !isValidTargetCandidate(currentTarget)) {
                    this.setTarget(null);
                }
            }

            if (this.lurkerNavigation != null) {
                this.lurkerNavigation.setLurkingMode(this.getTarget() == null);
            }
            this.setSurfaceNormal(this.computeSurfaceNormal());
        }
    }

    @Override
    public boolean isClimbing() {
        return this.horizontalCollision;
    }
}