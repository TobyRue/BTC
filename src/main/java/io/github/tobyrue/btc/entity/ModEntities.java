package io.github.tobyrue.btc.entity;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.entity.custom.*;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final EntityType<EldritchLuminaryEntity> ELDRITCH_LUMINARY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "eldritch_luminary"),
            EntityType.Builder.create(EldritchLuminaryEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.75f, 1.9f).eyeHeight(1.6f).build());

    public static final EntityType<WaterBlastEntity> WATER_BLAST = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "water_blast"),
            EntityType.Builder.<WaterBlastEntity>create(WaterBlastEntity::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<CopperGolemEntity> COPPER_GOLEM = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "copper_golem"),
            EntityType.Builder.create(CopperGolemEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.8f, 1.4f).eyeHeight(0.75f).build());

    public static final EntityType<TuffGolemEntity> TUFF_GOLEM = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "tuff_golem"),
            EntityType.Builder.create(TuffGolemEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.8f, 1.1f).eyeHeight(0.75f).build());

    public static final EntityType<EarthSpikeEntity> EARTH_SPIKE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "earth_spike"),
            EntityType.Builder.<EarthSpikeEntity>create(EarthSpikeEntity::new, SpawnGroup.MISC)
                    .dimensions(0.8f, 1.18f).eyeHeight(0.75f).build());
    public static final EntityType<CreeperPillarEntity> CREEPER_PILLAR = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "creeper_pillar"),
            EntityType.Builder.<CreeperPillarEntity>create(CreeperPillarEntity::new, SpawnGroup.MISC)
                    .dimensions(0.7f, 2f).eyeHeight(1.75f).makeFireImmune().build());
    public static final EntityType<WindTornadoEntity> WIND_TORNADO = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "wind_tornado"),
            EntityType.Builder.<WindTornadoEntity>create(WindTornadoEntity::new, SpawnGroup.MISC)
                    .dimensions(1f, 1f).eyeHeight(0.75f).makeFireImmune().build());
    public static final EntityType<SuperHappyKillBallEntity> SUPER_HAPPY_KILL_BALL = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "super_happy_kill_ball"),
            EntityType.Builder.<SuperHappyKillBallEntity>create(SuperHappyKillBallEntity::new, SpawnGroup.MISC)
                    .dimensions(1f, 1f).eyeHeight(0.5f).makeFireImmune().build());
    public static final EntityType<KeyGolemEntity> KEY_GOLEM = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "key_golem"),
            EntityType.Builder.<KeyGolemEntity>create(KeyGolemEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.75f, 1.5f).eyeHeight(0.5f).makeFireImmune().build());
    public static final EntityType<MineEntity> MINE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "mine"),
            EntityType.Builder.<MineEntity>create(MineEntity::new, SpawnGroup.MISC)
                    .dimensions(1f, 1f).eyeHeight(0.5f).makeFireImmune().build());
    public static final EntityType<TrialCubeEntity> TRIAL_CUBE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "trial_cube"),
            EntityType.Builder.<TrialCubeEntity>create(TrialCubeEntity::new, SpawnGroup.MISC)
                    .dimensions(1f, 1f).eyeHeight(0.5f).makeFireImmune().build());

    public static final EntityType<HuggerEntity> HUGGER_ENTITY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "hugger"),
            EntityType.Builder.create(HuggerEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.625f, 0.625f).eyeHeight(0.35f).build());

    public static final EntityType<GooProjectile> GOO_PROJECTILE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(BTC.MOD_ID, "goo_pellet"),
            EntityType.Builder.<GooProjectile>create(GooProjectile::new, SpawnGroup.MISC)
                    .dimensions(0.25f, 0.25f).build());

}