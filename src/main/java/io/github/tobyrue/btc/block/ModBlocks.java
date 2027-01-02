package io.github.tobyrue.btc.block;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.block.fluids.ModFluids;
import io.github.tobyrue.btc.block.fluids.ToxicSludgeBlock;
import io.github.tobyrue.btc.item.ModItems;
import io.github.tobyrue.btc.regestries.ModStatusEffects;
import io.github.tobyrue.btc.wires.WireBlock;
import io.github.tobyrue.btc.wires.circuit.FPGABlock;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.block.*;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.WaterFluid;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

public class ModBlocks {

    public static final Set<Identifier> BLOCK_IDENTIFIERS = new HashSet<>();

    public static Block register(Block block, String name, boolean shouldRegisterItem) {
        Identifier id = Identifier.of(BTC.MOD_ID, name);
        if (BLOCK_IDENTIFIERS.contains(id)) {
            throw new RuntimeException("Dear Tobin, you royally fucked up. Rename the duplicate block '" + name + "' because the registry does not check these things itself.");
        }
        BLOCK_IDENTIFIERS.add(id);

        Block registeredBlock = Registry.register(Registries.BLOCK, id, block);

        if (shouldRegisterItem) {
            BlockItem blockItem = new BlockItem(registeredBlock, new Item.Settings());
            Registry.register(Registries.ITEM, id, blockItem);
        }
        return registeredBlock;
    }

    public static <B extends Block> Block registerWithCustomBlockItem(B block, String name, Function<B, BlockItem> createItem) {
        Identifier id = Identifier.of(BTC.MOD_ID, name);
        if (BLOCK_IDENTIFIERS.contains(id)) {
            throw new RuntimeException("Dear Tobin, you royally fucked up. Rename the duplicate block '" + name + "' because the registry does not check these things itself.");
        }
        BLOCK_IDENTIFIERS.add(id);

        Block registeredBlock = Registry.register(Registries.BLOCK, id, block);

        Registry.register(Registries.ITEM, id, createItem.apply(block));

        return registeredBlock;
    }

    public static final Block TOXIC_SLUDGE = Registry.register(
            Registries.BLOCK,
            BTC.identifierOf("toxic_sludge"),
            new ToxicSludgeBlock(ModFluids.TOXIC_SLUDGE_SOURCE, Block.Settings.copy(Blocks.WATER))
    );

    public static final Block BUTTER = register(
            new EffectLayerBlock(AbstractBlock.Settings.create(), new StatusEffectInstance(ModStatusEffects.ACCELERATION, 20, 1, true, true), () -> ModItems.BUTTER),
            "butter_layer",
            true
    );

    public static final Block SLIME_LAYER = register(
            new SlimeLayerBlock(AbstractBlock.Settings.create().mapColor(MapColor.PALE_GREEN).slipperiness(0.8F).sounds(BlockSoundGroup.SLIME).notSolid().breakInstantly()),
            "slime_layer",
            true
    );

    public static final Block REINFORCED_DUNGEON_TILES = register(
            new Block(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.METAL).instrument(NoteBlockInstrument.BASEDRUM)),
            "reinforced_dungeon_tiles",
            true
    );

    public static final Block REINFORCED_DUNGEON_BLOCK = register(
            new Block(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.METAL).instrument(NoteBlockInstrument.BASEDRUM)),
            "reinforced_dungeon_block",
            true
    );


    public static final Block REINFORCED_DUNGEON_TILE_STAIRS = register(
            new StairsBlock(REINFORCED_DUNGEON_TILES.getDefaultState(), AbstractBlock.Settings.copy(REINFORCED_DUNGEON_TILES)),
            "reinforced_dungeon_tile_stairs",
            true
    );

    public static final Block REINFORCED_DUNGEON_TILE_SLAB = register(
            new SlabBlock(AbstractBlock.Settings.copy(REINFORCED_DUNGEON_TILES)),
            "reinforced_dungeon_tile_slab",
            true
    );

    public static final Block REINFORCED_DUNGEON_GRATE = register(
            new GrateBlock(AbstractBlock.Settings.copy(REINFORCED_DUNGEON_TILES).nonOpaque()),
            "reinforced_dungeon_grate",
            true
    );
    public static final Block REINFORCED_DUNGEON_PLATE = register(
            new BlockPlateBlock(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.METAL).instrument(NoteBlockInstrument.BASEDRUM).nonOpaque()),
            "reinforced_dungeon_plate",
            true
    );

    public static final Block KILL_BALL_RECEPTOR = register(
            new KillBallReceptorBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).instrument(NoteBlockInstrument.SNARE)),
            "kill_ball_receptor",
            true
    );

    public static final Block MOB_DETECTOR = register(
            new MobDetectorBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).nonOpaque()),
            "mob_detector",
            true
    );

    public static final Block DUNGEON_DOOR = register(
            new DungeonDoorBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.NETHERITE)),
            "dungeon_door",
            true
    );

    public static final Block OMINOUS_BEACON = register(
            new OminousBeaconBlock(AbstractBlock.Settings.create().mapColor(MapColor.LAPIS_BLUE).nonOpaque().requiresTool().strength(6.5F, 6.0F).sounds(BlockSoundGroup.VAULT).luminance((state) -> 14)),
            "ominous_beacon",
            true
    );
    public static final Block OMINOUS_REFLECTOR = register(
            new OminousBeamChangerBlock(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).nonOpaque().requiresTool().strength(6.5F, 6.0F).sounds(BlockSoundGroup.COPPER)),
            "ominous_reflector",
            true
    );
    public static final Block OMINOUS_SPLITTER = register(
            new OminousBeamChangerBlock(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).nonOpaque().requiresTool().strength(6.5F, 6.0F).sounds(BlockSoundGroup.COPPER)),
            "ominous_splitter",
            true
    );
    public static final Block GUNPOWDER_BARREL = register(
            new GunpowderBarrelBlock(AbstractBlock.Settings.create().mapColor(MapColor.SPRUCE_BROWN).strength(2.0F, 3.0F).sounds(BlockSoundGroup.WOOD).instrument(NoteBlockInstrument.BASS)),
            "gunpowder_barrel",
            true
    );

    public static final Block BELLOW = register(
            new BellowBlock(AbstractBlock.Settings.create().mapColor(MapColor.SPRUCE_BROWN).requiresTool().strength(2.5F, 3.0F).sounds(BlockSoundGroup.WOOD).instrument(NoteBlockInstrument.BASS)),
            "bellow",
            true
    );


    public static final Block GUNPOWDER_DUST = register(
            new GunpowderDustBlock(AbstractBlock.Settings.create().mapColor(MapColor.CLEAR).breakInstantly().noCollision().pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.SAND)),
            "gunpowder_dust",
            false
    );

    public static final Block NAUTILUS_SHELL = register(
            new WaterloggableVoxelShapeBlock(AbstractBlock.Settings.create().mapColor(MapColor.CLEAR).breakInstantly().noCollision().offset(AbstractBlock.OffsetType.XZ).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.BONE).dynamicBounds(), (state) ->  VoxelShapes.union(
                    VoxelShapes.cuboid(0.25, 0, 0.25, 0.75, 0.0625, 0.75)
            ), true),
            "nautilus_shell",
            true
    );

    public static final Block COPPER_TRIAL_FAN = register(
            new CopperFanBlock(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).requiresTool().strength(3.5F, 6.0F).sounds(BlockSoundGroup.COPPER).instrument(NoteBlockInstrument.IRON_XYLOPHONE), Oxidizable.OxidationLevel.UNAFFECTED),
            "copper_fan",
            true
    );

    public static final Block EXPOSED_COPPER_TRIAL_FAN = register(
            new ExposedFanBlock(AbstractBlock.Settings.create().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).requiresTool().strength(3.5F, 6.0F).sounds(BlockSoundGroup.COPPER).instrument(NoteBlockInstrument.IRON_XYLOPHONE), Oxidizable.OxidationLevel.EXPOSED),
            "exposed_copper_fan",
            true
    );

    public static final Block WEATHERED_COPPER_TRIAL_FAN = register(
            new WeatheredFanBlock(AbstractBlock.Settings.create().mapColor(MapColor.DARK_AQUA).requiresTool().strength(3.5F, 6.0F).sounds(BlockSoundGroup.COPPER).instrument(NoteBlockInstrument.IRON_XYLOPHONE), Oxidizable.OxidationLevel.WEATHERED),
            "weathered_copper_fan",
            true
    );

    public static final Block OXIDIZED_COPPER_TRIAL_FAN = register(
            new OxidizedFanBlock(AbstractBlock.Settings.create().mapColor(MapColor.TEAL).requiresTool().strength(3.5F, 6.0F).sounds(BlockSoundGroup.COPPER).instrument(NoteBlockInstrument.IRON_XYLOPHONE), Oxidizable.OxidationLevel.OXIDIZED),
            "oxidized_copper_fan",
            true
    );

    public static final Block WAXED_COPPER_TRIAL_FAN = register(
            new WaxedCopperFanBlock(AbstractBlock.Settings.copy(ModBlocks.COPPER_TRIAL_FAN)),
            "waxed_copper_fan",
            true
    );

    public static final Block WAXED_EXPOSED_COPPER_TRIAL_FAN = register(
            new WaxedExposedCopperFanBlock(AbstractBlock.Settings.copy(ModBlocks.EXPOSED_COPPER_TRIAL_FAN)),
            "waxed_exposed_copper_fan",
            true
    );

    public static final Block WAXED_WEATHERED_COPPER_TRIAL_FAN = register(
            new WaxedWeatheredCopperFanBlock(AbstractBlock.Settings.copy(ModBlocks.WEATHERED_COPPER_TRIAL_FAN)),
            "waxed_weathered_copper_fan",
            true
    );

    public static final Block WAXED_OXIDIZED_COPPER_TRIAL_FAN = register(
            new WaxedOxidizedCopperFanBlock(AbstractBlock.Settings.copy(ModBlocks.OXIDIZED_COPPER_TRIAL_FAN)),
            "waxed_oxidized_copper_fan",
            true
    );

    public static final Block CHARGED_COPPER = register(
            new EncasedCopperRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 8, Oxidizable.OxidationLevel.UNAFFECTED),
            "charged_copper_block",
            true
    );

    public static final Block EXPOSED_CHARGED_COPPER = register(
            new EncasedCopperRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 4, Oxidizable.OxidationLevel.EXPOSED),
            "exposed_charged_copper",
            true
    );

    public static final Block WEATHERED_CHARGED_COPPER = register(
            new EncasedCopperRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 2, Oxidizable.OxidationLevel.WEATHERED),
            "weathered_charged_copper",
            true
    );

    public static final Block OXIDIZED_CHARGED_COPPER = register(
            new EncasedCopperRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 1, Oxidizable.OxidationLevel.OXIDIZED),
            "oxidized_charged_copper",
            true
    );
    public static final Block WAXED_CHARGED_COPPER = register(
            new EncasedRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 8),
            "waxed_charged_copper_block",
            true
    );

    public static final Block WAXED_EXPOSED_CHARGED_COPPER = register(
            new EncasedRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 4),
            "waxed_exposed_charged_copper",
            true
    );

    public static final Block WAXED_WEATHERED_CHARGED_COPPER = register(
            new EncasedRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 2),
            "waxed_weathered_charged_copper",
            true
    );

    public static final Block WAXED_OXIDIZED_CHARGED_COPPER = register(
            new EncasedRedstoneBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER), 1),
            "waxed_oxidized_charged_copper",
            true
    );

    public static final Block CHARGED_REINFORCED_DUNGEON_BLOCK = register(
            new EncasedRedstoneBlock(AbstractBlock.Settings.copy(ModBlocks.REINFORCED_DUNGEON_BLOCK), 15),
            "charged_reinforced_dungeon_block",
            true
    );

    public static final Block REDSTONE_BRIDGE = register(
            new RedstoneBridgeBlock(AbstractBlock.Settings.copy(Blocks.TUFF_BRICKS).solidBlock(Blocks::never)),
            "redstone_bridge",
            true
    );

    public static final Block TRIAL_CORE = register(
            new TrialCoreBlock(AbstractBlock.Settings.create().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).instrument(NoteBlockInstrument.CHIME)),
            "trial_core",
            true
    );

    public static final Block TRIAL_SHROUD = register(
            new TrialShroudBlock(AbstractBlock.Settings.create().nonOpaque().strength(1000000.0F, 3600000.0F)),
            "trial_shroud",
            true
    );

    public static final Block STRUCTURE_CORE = register(
            new StructureCoreBlock(AbstractBlock.Settings.create().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).instrument(NoteBlockInstrument.CHIME)),
            "structure_core",
            true
    );

    public static final Block BONFIRE = register(
            new BonfireBlock(AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.WOOD).instrument(NoteBlockInstrument.BASS).nonOpaque()),
            "bonfire",
            true
    );

    public static final Block POWER_PILASTER = register(
            new PowerPilasterBlock(AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "power_pilaster",
            true
    );

    public static final Block POWER_PILLAR = register(
            new PowerPillarBlock(AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "power_pillar",
            true
    );
    public static final Block ANCIENT_POWER_PILASTER = register(
            new PowerPilasterBlock(AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.DEEPSLATE_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "ancient_power_pilaster",
            true
    );

    public static final Block ANCIENT_POWER_PILLAR = register(
            new PowerPillarBlock(AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.DEEPSLATE_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "ancient_power_pillar",
            true
    );

    public static final Block DUNGEON_WIRE = registerWithCustomBlockItem(
            new WireBlock(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "dungeon_wire",
            block -> new BlockItem(block, new Item.Settings()) {
                @Override
                public Text getName(ItemStack stack) {
                    return block.getName(stack);
                }
            }
    );

    public static final Block FPGA_BLOCK = register(
            new FPGABlock(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "fpga_wire",
            true
    );

    public static final Block ACCELERATOR = register(
            new AcceleratorBlock(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)),
            "accelerator",
            true
    );

    public static final Block OBSIDIAN_CHEST = register(
            new ObsidianChestBlock(AbstractBlock.Settings.create().mapColor(MapColor.BLACK).strength(-1.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).instrument(NoteBlockInstrument.BASEDRUM)),
            "obsidian_chest",
            true
    );

    public static final Block SPY_GLASS_BLOCK = register(
            new SpyGlassBlock(AbstractBlock.Settings.copy(Blocks.DARK_OAK_FENCE).nonOpaque()),
            "spy_glass_block",
            true
    );

    public static final Block SCROLL_TABLE = register(
            new ScrollTableBlock(AbstractBlock.Settings.copy(Blocks.CRAFTING_TABLE).nonOpaque()),
            "scroll_table",
            true
    );

    public static final Block FANCY_CHISELED_TUFF_BRICKS = register(
            new Block(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS)),
            "fancy_chiseled_tuff_bricks",
            true
    );

    public static final Block FANCIER_CHISELED_TUFF_BRICKS = register(
            new net.minecraft.block.PillarBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS)),
            "fancier_chiseled_tuff_bricks",
            true
    );

    public static final Block CHARCOAL_BLOCK = register(
            new Block(AbstractBlock.Settings.copy(Blocks.COAL_BLOCK)),
            "charcoal_block",
            true
    );

    public static final Block SALT_BLOCK = register(
            new SaltBlock(AbstractBlock.Settings.copy(Blocks.TUFF).nonOpaque()),
            "salt_block",
            true
    );

    public static final Block SALTY_CALCITE = register(
            new Block(AbstractBlock.Settings.copy(Blocks.CALCITE)),
            "salty_calcite",
            true
    );
    public static final Block SALT_BUD = register(
            new SaltCrystalBlock(AbstractBlock.Settings.copy(ModBlocks.SALTY_CALCITE).requiresTool().luminance((state) -> state.get(Properties.LIT) ? 4 : 0), 1),
            "salt_bud",
            true
    );
    public static final Block SALT_CRYSTAL = register(
            new SaltCrystalBlock(AbstractBlock.Settings.copy(ModBlocks.SALTY_CALCITE).requiresTool().luminance((state) -> state.get(Properties.LIT) ? 8 : 0), 2),
            "salt_crystal",
            true
    );
    public static final Block SALT_CLUSTER = register(
            new SaltCrystalBlock(AbstractBlock.Settings.copy(ModBlocks.SALTY_CALCITE).requiresTool().luminance((state) -> state.get(Properties.LIT) ? 12 : 0), 3),
            "salt_cluster",
            true
    );

    public static final Block MELTING_ICE = register(
            new MeltingIceBlock(AbstractBlock.Settings.create().mapColor(MapColor.WATER_BLUE).slipperiness(0.98F).strength(0.5F).sounds(BlockSoundGroup.GLASS).instrument(NoteBlockInstrument.SNARE).nonOpaque()),
            "melting_ice",
            true
    );

    public static final Block BRAZIER = register(
            new BrazierBlock(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).nonOpaque().requiresTool().strength(3.5F, 6.0F).sounds(BlockSoundGroup.POLISHED_DEEPSLATE).luminance((state) -> 15)),
            "brazier",
            true
    );

    public static final Block DUNGEON_PRESSURE_PLATE = register(
            new DungeonPressurePlateBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(2.0F, 6.0F).sounds(BlockSoundGroup.STONE)),
            "dungeon_pressure_plate",
            true
    );

    public static final Block POLISHED_TUFF_PRESSURE_PLATE = register(
            new PressurePlateBlock(BlockSetType.STONE, AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).requiresTool().strength(2.0F, 6.0F).sounds(BlockSoundGroup.POLISHED_TUFF)),
            "polished_tuff_pressure_plate",
            true
    );

    public static final Block DUNGEON_BUTTON = register(
            new DungeonButtonBlock(BlockSetType.STONE, 40, AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).noCollision().strength(0.5F).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.TUFF_BRICKS)),
            "dungeon_button",
            true
    );

    public static final Block UNOXIDIZED_COPPER_BUTTON = register(
            new CopperButtonBlock(BlockSetType.STONE, 10, AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).noCollision().strength(0.5F).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.COPPER), Oxidizable.OxidationLevel.UNAFFECTED),
            "copper_button_unoxidized",
            true
    );

    public static final Block WAXED_UNOXIDIZED_COPPER_BUTTON = register(
            new ButtonBlock(BlockSetType.STONE, 10, AbstractBlock.Settings.copy(UNOXIDIZED_COPPER_BUTTON)),
            "waxed_copper_button_unoxidized",
            true
    );

    public static final Block EXPOSED_COPPER_BUTTON = register(
            new CopperButtonBlock(BlockSetType.STONE, 20, AbstractBlock.Settings.create().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).noCollision().strength(0.5F).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.COPPER), Oxidizable.OxidationLevel.EXPOSED),
            "copper_button_exposed",
            true
    );

    public static final Block WAXED_EXPOSED_COPPER_BUTTON = register(
            new ButtonBlock(BlockSetType.STONE, 20, AbstractBlock.Settings.copy(EXPOSED_COPPER_BUTTON)),
            "waxed_copper_button_exposed",
            true
    );

    public static final Block WEATHERED_COPPER_BUTTON = register(
            new CopperButtonBlock(BlockSetType.STONE, 30, AbstractBlock.Settings.create().mapColor(MapColor.DARK_AQUA).noCollision().strength(0.5F).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.COPPER), Oxidizable.OxidationLevel.WEATHERED),
            "copper_button_weathered",
            true
    );

    public static final Block WAXED_WEATHERED_COPPER_BUTTON = register(
            new ButtonBlock(BlockSetType.STONE, 30, AbstractBlock.Settings.copy(WEATHERED_COPPER_BUTTON)),
            "waxed_copper_button_weathered",
            true
    );

    public static final Block OXIDIZED_COPPER_BUTTON = register(
            new CopperButtonBlock(BlockSetType.STONE, 40, AbstractBlock.Settings.create().mapColor(MapColor.TEAL).noCollision().strength(0.5F).pistonBehavior(PistonBehavior.DESTROY).sounds(BlockSoundGroup.COPPER), Oxidizable.OxidationLevel.OXIDIZED),
            "copper_button_oxidized",
            true
    );

    public static final Block WAXED_OXIDIZED_COPPER_BUTTON = register(
            new ButtonBlock(BlockSetType.STONE, 40, AbstractBlock.Settings.copy(OXIDIZED_COPPER_BUTTON)),
            "waxed_copper_button_oxidized",
            true
    );

    public static final Block POTION_PILLAR = register(
            new PotionPillar(AbstractBlock.Settings.create().mapColor(MapColor.GRAY).nonOpaque().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.TUFF_BRICKS)),
            "potion_pillar",
            true
    );

    public static final Block ANCIENT_POTION_PILLAR = register(
            new PotionPillar.AncientPotionPillar(AbstractBlock.Settings.create().mapColor(MapColor.BLACK).nonOpaque().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.DEEPSLATE_BRICKS)),
            "ancient_potion_pillar",
            true
    );

    public static final Block PEDESTAL = register(
            new PedestalBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).nonOpaque().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).luminance((state) -> 12)),
            "pedestal",
            true
    );

    public static final Block ITEM_PEDESTAL = register(
            new ItemPedestalBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).nonOpaque().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).luminance((state) -> 12)),
            "item_pedestal",
            true
    );

    public static final Block KEY_ACCEPTOR = register(
            new KeyAcceptorBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).nonOpaque().strength(1000000.0F, 3600000.0F).sounds(BlockSoundGroup.STONE).luminance((state) -> 12)),
            "key_acceptor",
            true
    );
    public static final Block FANCY_RED_POT = register(
            new FancyPotBlock.RedFancyPot(AbstractBlock.Settings.create().breakInstantly().sounds(BlockSoundGroup.DECORATED_POT)),
            "fancy_red_pot",
            true
    );
    public static final Block FANCY_GREEN_POT = register(
            new FancyPotBlock.GreenFancyPot(AbstractBlock.Settings.create().breakInstantly().sounds(BlockSoundGroup.DECORATED_POT)),
            "fancy_green_pot",
            true
    );
    public static final Block FANCY_BLUE_POT = register(
            new FancyPotBlock.BlueFancyPot(AbstractBlock.Settings.create().breakInstantly().sounds(BlockSoundGroup.DECORATED_POT)),
            "fancy_blue_pot",
            true
    );

    public static final Block UNSTABLE_TUFF_BRICKS = register(
            new UnstableBlock(AbstractBlock.Settings.copy(Blocks.TUFF_BRICKS), Blocks.GRAVEL),
            "unstable_tuff_bricks",
            true
    );

    public static final Block HUGGER_EGG = register(
            new HuggerEggBlock(AbstractBlock.Settings.copy(Blocks.SNIFFER_EGG)),
            "hugger_egg",
            true
    );
    public static final Block GLOOM = register(
            new Block(AbstractBlock.Settings.copy(Blocks.SCULK).mapColor(MapColor.PINK).sounds(BlockSoundGroup.SLIME)),
            "gloom",
            true
    );
    public static final Block GLOOM_VEIN = register(
            new GloomVeinBlock(AbstractBlock.Settings.copy(Blocks.SCULK_VEIN).mapColor(MapColor.PINK).sounds(BlockSoundGroup.SLIME)),
            "gloom_vein",
            true
    );

    public static final Block GLOOMSHROOM = register(
            new SimpleMushroomBlock(AbstractBlock.Settings.copy(Blocks.BROWN_MUSHROOM).mapColor(MapColor.PINK).sounds(BlockSoundGroup.SLIME)),
            "gloomshroom",
            true
    );
    public static final Block POTTED_GLOOMSHROOM = register(
            createFlowerPotBlock(GLOOMSHROOM),
            "potted_gloomshroom",
            false
    );



    public static final Block DUNGEON_FLAME = register(
            new DungeonFlameBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(4.5F, 6.0F).sounds(BlockSoundGroup.POLISHED_DEEPSLATE).emissiveLighting((state, blockView, pos) -> DungeonFlameBlock.getLuminance(state) > 0).luminance(DungeonFlameBlock::getLuminance), new DungeonFlameBlock.Config() {
                @Override public float getDamage(boolean powered) { return powered ? 1.0f : 0.0f; }
                @Override public ParticleEffect getParticle(boolean powered) { return powered ? ParticleTypes.FLAME : null; }
                @Override public boolean isLit(boolean powered) { return powered; }
            }),
            "dungeon_flame",
            true
    );

    public static final Block DEEP_FLAME = register(
            new DungeonFlameBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(4.5F, 6.0F).sounds(BlockSoundGroup.POLISHED_DEEPSLATE).emissiveLighting((state, blockView, pos) -> DungeonFlameBlock.getLuminance(state) > 0).luminance(DungeonFlameBlock::getLuminance), new DungeonFlameBlock.Config() {
                @Override public float getDamage(boolean powered) { return powered ? 2.0f : 0.0f; }
                @Override public ParticleEffect getParticle(boolean powered) { return powered ? ParticleTypes.SOUL_FIRE_FLAME : null; }
                @Override public boolean isLit(boolean powered) { return powered; }
            }),
            "deep_flame",
            true
    );

    public static final Block FORTRESS_FLAME = register(
            new DungeonFlameBlock(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(4.5F, 6.0F).sounds(BlockSoundGroup.POLISHED_DEEPSLATE).emissiveLighting((state, blockView, pos) -> true).luminance(state -> 15), new DungeonFlameBlock.Config() {
                @Override public float getDamage(boolean powered) { return powered ? 2.0f : 1.0f; }
                @Override public ParticleEffect getParticle(boolean powered) { return powered ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME; }
                @Override public boolean isLit(boolean powered) { return true; }
            }),
            "fortress_flame",
            true
    );




    public static final Block TUFF_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.TUFF)),
            "tuff_pilaster",
            true
    );
    public static final Block TUFF_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.TUFF)),
            "tuff_pillar",
            true
    );



    public static final Block TUFF_BRICK_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.TUFF_BRICKS)),
            "tuff_brick_pilaster",
            true
    );
    public static final Block TUFF_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.TUFF_BRICKS)),
            "tuff_bricks_pillar",
            true
    );



    public static final Block CHISELED_TUFF_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS)),
            "chiseled_tuff_bricks_pilaster",
            true
    );
    public static final Block CHISELED_TUFF_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS)),
            "chiseled_tuff_bricks_pillar",
            true
    );



    public static final Block POLISHED_TUFF_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.POLISHED_TUFF)),
            "polished_tuff_pilaster",
            true
    );
    public static final Block POLISHED_TUFF_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.POLISHED_TUFF)),
            "polished_tuff_pillar",
            true
    );



    public static final Block STONE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "stone_pilaster",
            true
    );
    public static final Block STONE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "stone_pillar",
            true
    );



    public static final Block COBBLESTONE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "cobblestone_pilaster",
            true
    );
    public static final Block COBBLESTONE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "cobblestone_pillar",
            true
    );


    public static final Block MOSSY_COBBLESTONE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "mossy_cobblestone_pilaster",
            true
    );
    public static final Block MOSSY_COBBLESTONE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STONE)),
            "mossy_cobblestone_pillar",
            true
    );


    public static final Block STONE_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS)),
            "stone_bricks_pilaster",
            true
    );
    public static final Block STONE_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS)),
            "stone_bricks_pillar",
            true
    );



    public static final Block MOSSY_STONE_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.MOSSY_STONE_BRICKS)),
            "mossy_stone_bricks_pilaster",
            true
    );
    public static final Block MOSSY_STONE_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.MOSSY_STONE_BRICKS)),
            "mossy_stone_bricks_pillar",
            true
    );



    public static final Block CRACKED_STONE_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_STONE_BRICKS)),
            "cracked_stone_bricks_pilaster",
            true
    );
    public static final Block CRACKED_STONE_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_STONE_BRICKS)),
            "cracked_stone_bricks_pillar",
            true
    );



    public static final Block DEEPSLATE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE)),
            "deepslate_pilaster",
            true
    );
    public static final Block DEEPSLATE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE)),
            "deepslate_pillar",
            true
    );



    public static final Block COBBLED_DEEPSLATE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.COBBLED_DEEPSLATE)),
            "cobbled_deepslate_pilaster",
            true
    );
    public static final Block COBBLED_DEEPSLATE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.COBBLED_DEEPSLATE)),
            "cobbled_deepslate_pillar",
            true
    );



    public static final Block POLISHED_DEEPSLATE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.POLISHED_DEEPSLATE)),
            "polished_deepslate_pilaster",
            true
    );
    public static final Block POLISHED_DEEPSLATE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.POLISHED_DEEPSLATE)),
            "polished_deepslate_pillar",
            true
    );



    public static final Block DEEPSLATE_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE_BRICKS)),
            "deepslate_bricks_pilaster",
            true
    );
    public static final Block DEEPSLATE_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE_BRICKS)),
            "deepslate_bricks_pillar",
            true
    );



    public static final Block CRACKED_DEEPSLATE_BRICKS_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_DEEPSLATE_BRICKS)),
            "cracked_deepslate_bricks_pilaster",
            true
    );
    public static final Block CRACKED_DEEPSLATE_BRICKS_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_DEEPSLATE_BRICKS)),
            "cracked_deepslate_bricks_pillar",
            true
    );



    public static final Block DEEPSLATE_TILES_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE_TILES)),
            "deepslate_tiles_pilaster",
            true
    );
    public static final Block DEEPSLATE_TILES_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.DEEPSLATE_TILES)),
            "deepslate_tiles_pillar",
            true
    );



    public static final Block CRACKED_DEEPSLATE_TILES_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_DEEPSLATE_TILES)),
            "cracked_deepslate_tiles_pilaster",
            true
    );
    public static final Block CRACKED_DEEPSLATE_TILES_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.CRACKED_DEEPSLATE_TILES)),
            "cracked_deepslate_tiles_pillar",
            true
    );



    public static final Block CHISELED_DEEPSLATE_PILASTER = register(
            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_DEEPSLATE)),
            "chiseled_deepslate_pilaster",
            true
    );
    public static final Block CHISELED_DEEPSLATE_PILLAR = register(
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_DEEPSLATE)),
            "chiseled_deepslate_pillar",
            true
    );
    public static final Block CORN_STALK = register(
            new TwoTallCropBlock(RegistryKey.of(RegistryKeys.ITEM, BTC.identifierOf("corn")),
                    AbstractBlock.Settings.create().offset(AbstractBlock.OffsetType.XZ).burnable()
                            .pistonBehavior(PistonBehavior.DESTROY).dynamicBounds().ticksRandomly().noCollision(),
                    new Vec3d(0.7, 0.9, 0.7)
            ),
            "corn_stalk",
            false
    );


//    public static final Block _PILASTER = register(
//            new PilasterBlock(AbstractBlock.Settings.copy(Blocks.)),
//            "_pilaster",
//            true
//    );
//    public static final Block _PILLAR = register(
//            new PillarBlock(AbstractBlock.Settings.copy(Blocks.)),
//            "_pillar",
//            true
//    );

    public static void initialize() {
        FuelRegistry.INSTANCE.add(ModBlocks.CHARCOAL_BLOCK, 800 * 20);



        Registries.BLOCK.addAlias(BTC.identifierOf("dungeon_wire_v2"), BTC.identifierOf("dungeon_wire"));
        Registries.ITEM.addAlias(BTC.identifierOf("dungeon_wire_v2"), BTC.identifierOf("dungeon_wire"));
        Registries.BLOCK.addAlias(BTC.identifierOf("test_wire"), BTC.identifierOf("dungeon_wire"));
        Registries.ITEM.addAlias(BTC.identifierOf("test_wire"), BTC.identifierOf("dungeon_wire"));
        Registries.BLOCK.addAlias(BTC.identifierOf("presence_node"), BTC.identifierOf("mob_detector"));
        Registries.ITEM.addAlias(BTC.identifierOf("presence_node"), BTC.identifierOf("mob_detector"));
        Registries.BLOCK.addAlias(BTC.identifierOf("antier"), BTC.identifierOf("potion_pillar"));
        Registries.ITEM.addAlias(BTC.identifierOf("antier"), BTC.identifierOf("potion_pillar"));
        Registries.BLOCK.addAlias(BTC.identifierOf("tuff_column"), BTC.identifierOf("tuff_pillar"));
        Registries.ITEM.addAlias(BTC.identifierOf("tuff_column"), BTC.identifierOf("tuff_pillar"));
        Registries.BLOCK.addAlias(BTC.identifierOf("stone_column"), BTC.identifierOf("stone_pillar"));
        Registries.ITEM.addAlias(BTC.identifierOf("stone_column"), BTC.identifierOf("stone_pillar"));
        Registries.BLOCK.addAlias(BTC.identifierOf("cracked_stone_column"), BTC.identifierOf("cracked_stone_pillar"));
        Registries.ITEM.addAlias(BTC.identifierOf("cracked_stone_column"), BTC.identifierOf("cracked_stone_pillar"));
        Registries.BLOCK.addAlias(BTC.identifierOf("dungeon_fire"), BTC.identifierOf("brazier"));
        Registries.ITEM.addAlias(BTC.identifierOf("dungeon_fire"), BTC.identifierOf("brazier"));
        Registries.BLOCK.addAlias(BTC.identifierOf("fire_dispenser"), BTC.identifierOf("dungeon_flame"));
        Registries.ITEM.addAlias(BTC.identifierOf("fire_dispenser"), BTC.identifierOf("dungeon_flame"));
        Registries.BLOCK.addAlias(BTC.identifierOf("cracked_stone_pillar"), BTC.identifierOf("cracked_stone_bricks_pillar"));
        Registries.ITEM.addAlias(BTC.identifierOf("cracked_stone_pillar"), BTC.identifierOf("cracked_stone_bricks_pillar"));
        Registries.BLOCK.addAlias(BTC.identifierOf("fan"), BTC.identifierOf("waxed_copper_fan"));
        Registries.ITEM.addAlias(BTC.identifierOf("fan"), BTC.identifierOf("waxed_copper_fan"));
        Registries.ITEM.addAlias(BTC.identifierOf("key_dispenser"), BTC.identifierOf("item_pedestal"));
    }


    public static Block createFlowerPotBlock(Block flower) {
        return new FlowerPotBlock(flower, AbstractBlock.Settings.create().breakInstantly().nonOpaque().pistonBehavior(PistonBehavior.DESTROY));
    }
}