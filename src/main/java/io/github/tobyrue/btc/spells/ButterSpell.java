package io.github.tobyrue.btc.spells;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.Ticker;
import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.enums.SpellTypes;
import io.github.tobyrue.btc.spell.GrabBag;
import io.github.tobyrue.btc.spell.Spell;
import io.github.tobyrue.xml.util.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

public class ButterSpell extends Spell {

    private static final int BUTTER_ARGB = 0xFFF4DCB0;
    private static final DustParticleEffect BUTTER_PARTICLE = new DustParticleEffect(
            new Vector3f(
                    ((BUTTER_ARGB >> 16) & 0xFF) / 255.0f,
                    ((BUTTER_ARGB >> 8) & 0xFF) / 255.0f,
                    (BUTTER_ARGB & 0xFF) / 255.0f
            ),
            1.15f
    );

    public ButterSpell() {
        super(SpellTypes.GENERIC);
    }

    @Override
    public void use(final SpellContext ctx, final GrabBag args) {
        World world = ctx.world();
        LivingEntity user = ctx.user();
        if (user == null) return;

        double speed = args.getDouble("speed", 0.7d);
        int lifetime = args.getInt("lifetime", 60);
        double range = args.getDouble("range", 12.0d);
        double maxGroundHeight = args.getDouble("max_ground_height", 1.5d);
        double parallelThreshold = args.getDouble("parallel_threshold", 0.25d);
        int circleRadius = Math.max(1, args.getInt("radius", 2));
        int trailWidth = Math.max(1, args.getInt("trail_width", 3));
        double fillChance = Math.clamp(args.getDouble("fill_chance", 0.5d), 0.0d, 1.0d);

        Vec3d start = user.getCameraPosVec(1.0F);
        Vec3d dir = user.getRotationVec(1.0F).normalize();
        boolean isNearlyParallel = Math.abs(dir.y) <= parallelThreshold;

        Vec3d horizDir = new Vec3d(dir.x, 0.0, dir.z);
        Vec3d rightVec = horizDir.lengthSquared() > 1.0e-6
                ? new Vec3d(-horizDir.z, 0.0, horizDir.x).normalize()
                : new Vec3d(1.0, 0.0, 0.0);

        ((Ticker.TickerTarget) user).bTC$add(
                Ticker.forTicks(tick -> {
                    double distanceTraveled = speed * tick;
                    if (distanceTraveled > range) {
                        return true;
                    }

                    Vec3d pos = start.add(dir.multiply(distanceTraveled));
                    if (!world.isClient) {
                        ((ServerWorld) world).spawnParticles(
                                new BlockStateParticleEffect(ParticleTypes.BLOCK, ModBlocks.BUTTER.getDefaultState()),
                                pos.x, pos.y, pos.z,
                                2,
                                0.05, 0.05, 0.05,
                                0.0
                        );
                    } else {
                        world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ModBlocks.BUTTER.getDefaultState()), pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
                    }

                    if (!world.isClient) {
                        ServerWorld serverWorld = (ServerWorld) world;
                        BlockPos currentPos = BlockPos.ofFloored(pos);

                        if (isSolidGround(serverWorld, currentPos) || hasSolidFloorBelow(serverWorld, pos, 0.25d)) {
                            BlockPos impactTop = findTopSurfacePos(serverWorld, currentPos, 2);
                            if (impactTop != null) {
                                placeButterCircle(serverWorld, impactTop, circleRadius, fillChance);
                            }
                            return true;
                        }

                        if (isNearlyParallel) {
                            placeButterTrailRow(serverWorld, pos, rightVec, trailWidth, maxGroundHeight);
                        }
                    }

                    return tick >= lifetime;
                }, lifetime)
        );
    }

    private static void placeButterTrailRow(
            ServerWorld world,
            Vec3d centerPos,
            Vec3d rightVec,
            int trailWidth,
            double maxGroundHeight
    ) {
        int halfWidth = trailWidth / 2;
        for (int offset = -halfWidth; offset <= halfWidth; offset++) {
            Vec3d lateralPos = centerPos.add(rightVec.multiply(offset));
            Double groundY = findGroundTopY(world, lateralPos, maxGroundHeight);
            if (groundY != null) {
                BlockPos pathPos = BlockPos.ofFloored(lateralPos.x, groundY, lateralPos.z);
                placeButterOnTopIfValid(world, pathPos);
            }
        }
    }

    private static boolean isSolidGround(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isAir() && !state.isOf(ModBlocks.BUTTER) && state.isSolidBlock(world, pos);
    }

    private static boolean hasSolidFloorBelow(World world, Vec3d pos, double maxDrop) {
        BlockPos below = BlockPos.ofFloored(pos.x, pos.y - maxDrop, pos.z);
        return isSolidGround(world, below);
    }

    private static @Nullable Double findGroundTopY(World world, Vec3d pos, double maxHeight) {
        int startY = BlockPos.ofFloored(pos).getY();
        int maxSteps = Math.max(1, (int) Math.ceil(maxHeight) + 1);

        for (int dy = 0; dy <= maxSteps; dy++) {
            BlockPos checkPos = new BlockPos(BlockPos.ofFloored(pos).getX(), startY - dy, BlockPos.ofFloored(pos).getZ());
            if (pos.y - checkPos.getY() > maxHeight + 1.0) {
                break;
            }
            BlockState belowState = world.getBlockState(checkPos.down());
            if (!belowState.isAir() && !belowState.isOf(ModBlocks.BUTTER) && belowState.isSideSolidFullSquare(world, checkPos.down(), Direction.UP)) {
                double topY = checkPos.down().getY() + 1.0;
                if (pos.y - topY <= maxHeight) {
                    return topY;
                }
            }
        }
        return null;
    }

    private static @Nullable BlockPos findTopSurfacePos(World world, BlockPos hitPos, int searchUp) {
        for (int dy = 0; dy <= searchUp; dy++) {
            BlockPos candidate = hitPos.up(dy);
            BlockState below = world.getBlockState(candidate.down());
            if (!below.isAir() && !below.isOf(ModBlocks.BUTTER) && below.isSideSolidFullSquare(world, candidate.down(), Direction.UP) && canPlaceButterAt(world, candidate)) {
                return candidate;
            }
        }
        return canPlaceButterAt(world, hitPos) ? hitPos : null;
    }

    private static void placeButterCircle(ServerWorld world, BlockPos center, int radius, double fillChance) {
        int rSq = radius * radius;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= rSq && random.nextDouble() < fillChance) {
                    BlockPos column = center.add(dx, 0, dz);
                    for (int dy = 1; dy >= -1; dy--) {
                        BlockPos target = column.add(0, dy, 0);
                        BlockState floor = world.getBlockState(target.down());
                        if (!floor.isAir() && !floor.isOf(ModBlocks.BUTTER) && floor.isSideSolidFullSquare(world, target.down(), Direction.UP) && canPlaceButterAt(world, target)) {
                            world.setBlockState(target, ModBlocks.BUTTER.getDefaultState(), Block.NOTIFY_ALL);
                            break;
                        }
                    }
                }
            }
        }
    }

    private static void placeButterOnTopIfValid(ServerWorld world, BlockPos pos) {
        BlockState floor = world.getBlockState(pos.down());
        if (!floor.isAir() && !floor.isOf(ModBlocks.BUTTER) && floor.isSideSolidFullSquare(world, pos.down(), Direction.UP) && canPlaceButterAt(world, pos)) {
            world.setBlockState(pos, ModBlocks.BUTTER.getDefaultState(), Block.NOTIFY_ALL);
        }
    }

    private static boolean canPlaceButterAt(World world, BlockPos pos) {
        BlockState current = world.getBlockState(pos);
        return current.isAir() || current.isReplaceable() || current.isOf(ModBlocks.BUTTER);
    }

    @Override
    public SpellCooldown getCooldown(final GrabBag args, @Nullable final LivingEntity user) {
        return new SpellCooldown(args.getInt("cooldown", 100), BTC.identifierOf("butter"));
    }

    @Override
    public int getColor(final GrabBag args) {
        return BUTTER_ARGB;
    }
}