package io.github.tobyrue.btc.entity.custom;

import io.github.tobyrue.btc.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class GooProjectile extends Entity {

    private static final TrackedData<BlockState> PLACED_BLOCK =
            DataTracker.registerData(GooProjectile.class, TrackedDataHandlerRegistry.BLOCK_STATE);

    private int maxLifetime = 60;
    private double maxRange = 12.0d;
    private double maxGroundHeight = 1.5d;
    private double parallelThreshold = 0.25d;
    private int circleRadius = 2;
    private int trailWidth = 3;
    private double fillChance = 0.5d;

    private double distanceTraveled = 0.0d;
    private boolean isNearlyParallel = false;
    private boolean horizontalBasisInitialized = false;
    private Vec3d rightVec = new Vec3d(1.0, 0.0, 0.0);
    private List<Block> overwritableBlocks = new ArrayList<>();

    public GooProjectile(EntityType<?> type, World world) {
        super(type, world);
        this.noClip = true;
    }

    public GooProjectile(
            EntityType<?> type,
            World world,
            Block placedBlock,
            List<Block> overwritableBlocks
    ) {
        this(type, world);
        setPlacedBlock(placedBlock);
        setOverwritableBlocks(overwritableBlocks);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(PLACED_BLOCK, ModBlocks.SLIME_LAYER.getDefaultState());
    }

    public void configure(
            int lifetime,
            double range,
            double maxGroundHeight,
            double parallelThreshold,
            int circleRadius,
            int trailWidth,
            double fillChance
    ) {
        this.maxLifetime = Math.max(1, lifetime);
        this.maxRange = Math.max(0.0d, range);
        this.maxGroundHeight = Math.max(0.0d, maxGroundHeight);
        this.parallelThreshold = Math.max(0.0d, parallelThreshold);
        this.circleRadius = Math.max(1, circleRadius);
        this.trailWidth = Math.max(1, trailWidth);
        this.fillChance = Math.clamp(fillChance, 0.0d, 1.0d);
    }

    public void setPlacedBlock(Block block) {
        this.dataTracker.set(PLACED_BLOCK, block.getDefaultState());
    }

    public BlockState getPlacedBlockState() {
        return this.dataTracker.get(PLACED_BLOCK);
    }

    public void setOverwritableBlocks(@Nullable List<Block> blocks) {
        this.overwritableBlocks = blocks != null ? new ArrayList<>(blocks) : new ArrayList<>();
    }

    public List<Block> getOverwritableBlocks() {
        return this.overwritableBlocks;
    }

    public void setVelocityFromDirection(Vec3d direction, double speed) {
        Vec3d normalized = direction.lengthSquared() > 1.0e-8 ? direction.normalize() : new Vec3d(0.0, 0.0, 1.0);
        this.setVelocity(normalized.multiply(speed));
        this.isNearlyParallel = Math.abs(normalized.y) <= this.parallelThreshold;

        Vec3d horizDir = new Vec3d(normalized.x, 0.0, normalized.z);
        this.rightVec = horizDir.lengthSquared() > 1.0e-6
                ? new Vec3d(-horizDir.z, 0.0, horizDir.x).normalize()
                : new Vec3d(1.0, 0.0, 0.0);
        this.horizontalBasisInitialized = true;
    }

    @Override
    public void tick() {
        super.tick();

        Vec3d vel = this.getVelocity();
        if (!this.horizontalBasisInitialized) {
            setVelocityFromDirection(vel, vel.length());
        }

        if (this.age > this.maxLifetime || this.distanceTraveled > this.maxRange) {
            this.discard();
            return;
        }

        Vec3d pos = this.getPos();
        BlockState stateToPlace = getPlacedBlockState();
        BlockStateParticleEffect particleEffect = new BlockStateParticleEffect(ParticleTypes.BLOCK, stateToPlace);

        if (!this.getWorld().isClient) {
            ((ServerWorld) this.getWorld()).spawnParticles(
                    particleEffect,
                    pos.x, pos.y, pos.z,
                    2,
                    0.05, 0.05, 0.05,
                    0.0
            );
        } else {
            this.getWorld().addParticle(particleEffect, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
        }

        if (!this.getWorld().isClient) {
            ServerWorld serverWorld = (ServerWorld) this.getWorld();
            BlockPos currentPos = BlockPos.ofFloored(pos);

            if (isSolidGround(serverWorld, currentPos) || hasSolidFloorBelow(serverWorld, pos, 0.25d)) {
                BlockPos impactTop = findTopSurfacePos(serverWorld, currentPos, 2, stateToPlace.getBlock());
                if (impactTop != null) {
                    placeGooCircle(serverWorld, impactTop, stateToPlace, this.circleRadius, this.fillChance);
                }
                this.discard();
                return;
            }

            if (this.isNearlyParallel) {
                placeGooTrailRow(serverWorld, pos, stateToPlace, this.rightVec, this.trailWidth, this.maxGroundHeight);
            }
        }

        this.distanceTraveled += vel.length();
        this.setPosition(pos.add(vel));
    }

    private void placeGooTrailRow(
            ServerWorld world,
            Vec3d centerPos,
            BlockState stateToPlace,
            Vec3d rightVec,
            int trailWidth,
            double maxGroundHeight
    ) {
        int halfWidth = trailWidth / 2;
        for (int offset = -halfWidth; offset <= halfWidth; offset++) {
            Vec3d lateralPos = centerPos.add(rightVec.multiply(offset));
            Double groundY = findGroundTopY(world, lateralPos, maxGroundHeight, stateToPlace.getBlock());
            if (groundY != null) {
                BlockPos pathPos = BlockPos.ofFloored(lateralPos.x, groundY, lateralPos.z);
                placeGooOnTopIfValid(world, pathPos, stateToPlace);
            }
        }
    }

    private boolean isSolidGround(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isAir()
                && !isOverwritableGoo(state)
                && state.isSolidBlock(world, pos);
    }

    private boolean hasSolidFloorBelow(World world, Vec3d pos, double maxDrop) {
        BlockPos below = BlockPos.ofFloored(pos.x, pos.y - maxDrop, pos.z);
        return isSolidGround(world, below);
    }

    private @Nullable Double findGroundTopY(World world, Vec3d pos, double maxHeight, Block placedBlock) {
        int startY = BlockPos.ofFloored(pos).getY();
        int maxSteps = Math.max(1, (int) Math.ceil(maxHeight) + 1);

        for (int dy = 0; dy <= maxSteps; dy++) {
            BlockPos checkPos = new BlockPos(BlockPos.ofFloored(pos).getX(), startY - dy, BlockPos.ofFloored(pos).getZ());
            if (pos.y - checkPos.getY() > maxHeight + 1.0) {
                break;
            }
            BlockState belowState = world.getBlockState(checkPos.down());
            if (!belowState.isAir()
                    && !belowState.isOf(placedBlock)
                    && belowState.isSideSolidFullSquare(world, checkPos.down(), Direction.UP)) {
                double topY = checkPos.down().getY() + 1.0;
                if (pos.y - topY <= maxHeight) {
                    return topY;
                }
            }
        }
        return null;
    }

    private @Nullable BlockPos findTopSurfacePos(World world, BlockPos hitPos, int searchUp, Block placedBlock) {
        for (int dy = 0; dy <= searchUp; dy++) {
            BlockPos candidate = hitPos.up(dy);
            BlockState below = world.getBlockState(candidate.down());
            if (!below.isAir()
                    && !below.isOf(placedBlock)
                    && below.isSideSolidFullSquare(world, candidate.down(), Direction.UP)
                    && canPlaceGooAt(world, candidate)) {
                return candidate;
            }
        }
        return canPlaceGooAt(world, hitPos) ? hitPos : null;
    }

    private void placeGooCircle(
            ServerWorld world,
            BlockPos center,
            BlockState stateToPlace,
            int radius,
            double fillChance
    ) {
        int rSq = radius * radius;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= rSq && random.nextDouble() < fillChance) {
                    BlockPos column = center.add(dx, 0, dz);
                    for (int dy = 1; dy >= -1; dy--) {
                        BlockPos target = column.add(0, dy, 0);
                        BlockState floor = world.getBlockState(target.down());
                        if (!floor.isAir()
                                && !floor.isOf(stateToPlace.getBlock())
                                && floor.isSideSolidFullSquare(world, target.down(), Direction.UP)
                                && canPlaceGooAt(world, target)) {
                            world.setBlockState(target, stateToPlace, Block.NOTIFY_ALL);
                            break;
                        }
                    }
                }
            }
        }
    }

    private void placeGooOnTopIfValid(ServerWorld world, BlockPos pos, BlockState stateToPlace) {
        BlockState floor = world.getBlockState(pos.down());
        if (!floor.isAir()
                && !floor.isOf(stateToPlace.getBlock())
                && floor.isSideSolidFullSquare(world, pos.down(), Direction.UP)
                && canPlaceGooAt(world, pos)) {
            world.setBlockState(pos, stateToPlace, Block.NOTIFY_ALL);
        }
    }

    private boolean canPlaceGooAt(World world, BlockPos pos) {
        BlockState current = world.getBlockState(pos);
        return current.isAir() || current.isReplaceable() || isOverwritableGoo(current);
    }

    private boolean isOverwritableGoo(BlockState state) {
        if (state.isOf(getPlacedBlockState().getBlock())) {
            return true;
        }
        for (Block overwritable : this.overwritableBlocks) {
            if (state.isOf(overwritable)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        if (nbt.contains("PlacedBlock", NbtElement.STRING_TYPE)) {
            Identifier id = Identifier.tryParse(nbt.getString("PlacedBlock"));
            if (id != null && Registries.BLOCK.containsId(id)) {
                setPlacedBlock(Registries.BLOCK.get(id));
            }
        }
        if (nbt.contains("OverwritableBlocks", NbtElement.LIST_TYPE)) {
            List<Block> loaded = new ArrayList<>();
            NbtList list = nbt.getList("OverwritableBlocks", NbtElement.STRING_TYPE);
            for (int i = 0; i < list.size(); i++) {
                Identifier id = Identifier.tryParse(list.getString(i));
                if (id != null && Registries.BLOCK.containsId(id)) {
                    loaded.add(Registries.BLOCK.get(id));
                }
            }
            this.overwritableBlocks = loaded;
        }
        if (nbt.contains("MaxLifetime", NbtElement.INT_TYPE)) {
            this.maxLifetime = nbt.getInt("MaxLifetime");
        }
        if (nbt.contains("MaxRange", NbtElement.DOUBLE_TYPE)) {
            this.maxRange = nbt.getDouble("MaxRange");
        }
        if (nbt.contains("MaxGroundHeight", NbtElement.DOUBLE_TYPE)) {
            this.maxGroundHeight = nbt.getDouble("MaxGroundHeight");
        }
        if (nbt.contains("ParallelThreshold", NbtElement.DOUBLE_TYPE)) {
            this.parallelThreshold = nbt.getDouble("ParallelThreshold");
        }
        if (nbt.contains("CircleRadius", NbtElement.INT_TYPE)) {
            this.circleRadius = nbt.getInt("CircleRadius");
        }
        if (nbt.contains("TrailWidth", NbtElement.INT_TYPE)) {
            this.trailWidth = nbt.getInt("TrailWidth");
        }
        if (nbt.contains("FillChance", NbtElement.DOUBLE_TYPE)) {
            this.fillChance = nbt.getDouble("FillChance");
        }
        if (nbt.contains("DistanceTraveled", NbtElement.DOUBLE_TYPE)) {
            this.distanceTraveled = nbt.getDouble("DistanceTraveled");
        }
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putString("PlacedBlock", Registries.BLOCK.getId(getPlacedBlockState().getBlock()).toString());
        NbtList list = new NbtList();
        for (Block block : this.overwritableBlocks) {
            list.add(NbtString.of(Registries.BLOCK.getId(block).toString()));
        }
        nbt.put("OverwritableBlocks", list);
        nbt.putInt("MaxLifetime", this.maxLifetime);
        nbt.putDouble("MaxRange", this.maxRange);
        nbt.putDouble("MaxGroundHeight", this.maxGroundHeight);
        nbt.putDouble("ParallelThreshold", this.parallelThreshold);
        nbt.putInt("CircleRadius", this.circleRadius);
        nbt.putInt("TrailWidth", this.trailWidth);
        nbt.putDouble("FillChance", this.fillChance);
        nbt.putDouble("DistanceTraveled", this.distanceTraveled);
    }

    @Override
    public boolean shouldRender(double distance) {
        return false;
    }
}