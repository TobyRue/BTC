package io.github.tobyrue.btc.spells;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.enums.SpellTypes;
import io.github.tobyrue.btc.mixin.FireballEntityAccessor;
import io.github.tobyrue.btc.spell.GrabBag;
import io.github.tobyrue.btc.spell.Spell;
import io.github.tobyrue.btc.spell.UpgradableSpell;
import io.github.tobyrue.xml.util.Nullable;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Pair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class ArrowSpell extends Spell implements UpgradableSpell {
    public ArrowSpell() {
        super(SpellTypes.GENERIC);
    }

    @Override
    public int getColor(GrabBag args) {
        return 0xFF6B3000;
    }

    @Override
    public void use(final Spell.SpellContext ctx, final GrabBag args) {
        ArrowEntity arrow = ctx.user() == null ? new ArrowEntity(EntityType.ARROW, ctx.world()) : new ArrowEntity(ctx.world(), ctx.user(), Items.ARROW.getDefaultStack(), null);
        arrow.setPos(ctx.pos().getX() + ctx.direction().x * 1.5, ctx.pos().getY() + ctx.direction().y * 1.5, ctx.pos().getZ() + ctx.direction().z * 1.5);
        arrow.setVelocity(ctx.direction().multiply(args.getDouble("velocity", 2d)));
        if (args.getBoolean("flame", false)) {
            arrow.setFireTicks(Integer.MAX_VALUE);
        }
        ctx.world().spawnEntity(arrow);
    }

    @Override
    public List<Pair<Identifier, Text>> getUpgradeDescriptions() {
        final List<Pair<Identifier, Text>> upgrades = new ArrayList<>();
        upgrades.add(new Pair<>(BTC.identifierOf("gold_ingot_upgrade"), Text.translatable("scroll_upgrade.btc.description.cooldown")));
        upgrades.add(new Pair<>(BTC.identifierOf("amethyst_shard_upgrade"), Text.translatable("scroll_upgrade.btc.description.increase_velocity_singular")));
        upgrades.add(new Pair<>(BTC.identifierOf("blaze_upgrade"), Text.translatable("scroll_upgrade.btc.description.enable_flame_singular")));
        upgrades.add(new Pair<>(BTC.identifierOf("copper_upgrade"), Text.translatable("scroll_upgrade.btc.description.disable_flame_singular")));
        return upgrades;
    }

    @Override
    public HashMap<Identifier, Pair<String, ?>> getUpgradeOptions(GrabBag args) {
        final HashMap<Identifier, Pair<String, ?>> upgrades = new HashMap<>();
        UpgradableSpell.withIntegerUpgrade(args, upgrades, "cooldown", 200, 20, 200, -20, BTC.identifierOf("gold_ingot_upgrade"));
        UpgradableSpell.withDoubleUpgrade(args, upgrades, "velocity", 2, 2, 5, 1, BTC.identifierOf("amethyst_shard_upgrade"));
        UpgradableSpell.withBooleanUpgrade(args, upgrades, "flame", false, true, BTC.identifierOf("blaze_upgrade"));
        UpgradableSpell.withBooleanUpgrade(args, upgrades, "flame", false, false, BTC.identifierOf("copper_upgrade"));
        return upgrades;
    }

    @Override
    public Spell.SpellCooldown getCooldown(final GrabBag args, @Nullable final LivingEntity user) {
        return new Spell.SpellCooldown(args.getInt("cooldown", 200), BTC.identifierOf("arrow"));
    }
}
