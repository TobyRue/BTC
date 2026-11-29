package io.github.tobyrue.btc.entity.custom;

import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.entity.ai.*;
import io.github.tobyrue.btc.item.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.recipe.Ingredient;
import net.minecraft.world.World;

import java.util.List;
import java.util.Map;

public class HuggerEntity extends HostileEntity {
    private static final TrackedData<Boolean> WINDING_UP = DataTracker.registerData(HuggerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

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

        this.goalSelector.add(2, new ControlMountGoal(this, List.of(ZombieEntity.class, AbstractSkeletonEntity.class)));
        this.goalSelector.add(3, new PounceAndRideGoal(this, 0.6F, List.of(ZombieEntity.class, AbstractSkeletonEntity.class)));
        this.goalSelector.add(4, new TemptGoal(this, 1.3D, Ingredient.ofItems(ModItems.TRIAL_JERKY), false));

        this.targetSelector.add(1, new WeightedActiveTargetGoal(this, Map.of(
                PlayerEntity.class, 50,
                ZombieEntity.class, 50,
                AbstractSkeletonEntity.class, 50,
                LivingEntity.class, 10
        ), List.of(KeyGolemEntity.class), entity -> false, entity -> {
            if (entity == this || entity == this.getVehicle() || !entity.getPassengerList().isEmpty() || !entity.isAlive() || !this.getVisibilityCache().canSee(entity)) {
                return false;
            }
            if (entity instanceof PlayerEntity player) {
                if (player.isCreative() || player.isSpectator()) {
                    return false;
                }
            }
            return true;
        }));
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(WINDING_UP, false);
    }

    public boolean isWindingUp() {
        return this.dataTracker.get(WINDING_UP);
    }

    public void setWindingUp(boolean windingUp) {
        this.dataTracker.set(WINDING_UP, windingUp);
    }

    public static DefaultAttributeContainer.Builder createHuggerEntityAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 8f)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3f)
                .add(EntityAttributes.GENERIC_ARMOR, 2f)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3f)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1f)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1)
                .add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY, 1)
                .add(EntityAttributes.GENERIC_ATTACK_SPEED, 0.75f);
    }

    @Override
    public boolean hurtByWater() {
        return false;
    }
}