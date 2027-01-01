package io.github.tobyrue.btc.spells;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.Ticker;
import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.entity.ModEntities;
import io.github.tobyrue.btc.entity.custom.GooProjectile;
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

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class ButterSpell extends Spell {

    private static final int BUTTER_ARGB = 0xFFF4DCB0;

    public ButterSpell() {
        super(SpellTypes.GENERIC);
    }

    @Override
    public void use(final SpellContext ctx, final GrabBag args) {
        World world = ctx.world();

        double speed = args.getDouble("speed", 0.7d);
        int lifetime = args.getInt("lifetime", 60);
        double range = args.getDouble("range", 12.0d);
        double maxGroundHeight = args.getDouble("max_ground_height", 1.5d);
        double parallelThreshold = args.getDouble("parallel_threshold", 0.25d);
        int circleRadius = Math.max(1, args.getInt("radius", 2));
        int trailWidth = Math.max(1, args.getInt("trail_width", 3));
        double fillChance = Math.clamp(args.getDouble("fill_chance", 0.5d), 0.0d, 1.0d);

        Vec3d dir = ctx.direction();
        Vec3d start = ctx.pos().offset(Direction.getFacing(dir), 1);

        List<Block> overwritable = List.of(ModBlocks.SLIME_LAYER, ModBlocks.BUTTER);

        GooProjectile projectile = new GooProjectile(
                ModEntities.GOO_PROJECTILE,
                world,
                ModBlocks.BUTTER,
                overwritable
        );
        projectile.setPosition(start);
        projectile.configure(lifetime, range, maxGroundHeight, parallelThreshold, circleRadius, trailWidth, fillChance);
        projectile.setVelocityFromDirection(dir, speed);

        if (!world.isClient) {
            world.spawnEntity(projectile);
        }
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