package io.github.tobyrue.btc;

import io.github.tobyrue.btc.block.*;
import io.github.tobyrue.btc.block.entities.ModBlockEntities;
import io.github.tobyrue.btc.block.fluids.ModFluids;
import io.github.tobyrue.btc.client.HuggerEntityRenderer;
import io.github.tobyrue.btc.config.BTCConfig;
import io.github.tobyrue.btc.entity.ModEntities;
import io.github.tobyrue.btc.entity.custom.*;
import io.github.tobyrue.btc.item.HeroicSwordItem;
import io.github.tobyrue.btc.item.ModItems;
import io.github.tobyrue.btc.packets.ModPackets;
import io.github.tobyrue.btc.processors.ModStructureProcessors;
import io.github.tobyrue.btc.regestries.*;
import io.github.tobyrue.btc.util.BTCSpawnQueue;
import io.github.tobyrue.btc.util.BookshelfProcessor;
import io.github.tobyrue.btc.util.UnlockScrollManager;
import io.github.tobyrue.btc.worldgen.GenMaker;
import io.github.tobyrue.btc.worldgen.biome.ModOverworldRegion;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.block.*;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialRecipeSerializer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.command.RideCommand;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.structure.processor.StructureProcessorType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import terrablender.api.Regions;
import terrablender.api.TerraBlenderApi;

import java.util.Arrays;
import java.util.UUID;

public class BTC implements ModInitializer, TerraBlenderApi {

    public static String MOD_ID = "btc";

    public static final TagKey<Block> WRENCH_ROTATION_BLACKLIST = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "wrench_rotation_blacklist"));
    public static final TagKey<Block> WRENCH_CLIPBOARD_BLACKLIST = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "wrench_clipboard_blacklist"));
    public static final TagKey<Item> WRENCHES = TagKey.of(RegistryKeys.ITEM,  Identifier.of(MOD_ID, "wrenches"));
    public static final TagKey<Block> BUTTONS = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "copper_buttons"));
    public static final TagKey<Block> PILASTER = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "pilaster"));
    public static final TagKey<Block> PILLAR = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "pillar"));
    public static final TagKey<Block> PANE = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "pane"));
    public static final TagKey<Block> STOPS_OMINOUS_BEACON = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "stops_ominous_beacon"));
    public static final TagKey<Block> OMINOUS_BEACON_IGNORES = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "ominous_beacon_ignores"));
    public static final TagKey<Block> OMINOUS_BEAM_RENDERS_IN_AND_STOPS = TagKey.of(RegistryKeys.BLOCK, Identifier.of(MOD_ID, "ominous_beam_renders_in_and_stops"));
    public static final TagKey<Block> FAN_IGNORES = TagKey.of(RegistryKeys.BLOCK,  Identifier.of(MOD_ID, "fan_ignores"));
    public static final TagKey<EntityType<?>> PET_CHARM_WHITELIST = TagKey.of(RegistryKeys.ENTITY_TYPE,  Identifier.of(MOD_ID, "pet_charm_whitelist"));
    public static final TagKey<EntityType<?>> UNSTABLE_BLOCK_WHITELIST = TagKey.of(RegistryKeys.ENTITY_TYPE,  Identifier.of(MOD_ID, "unstable_block_whitelist"));
    public static final TagKey<Block> PISTONS_CAN_MOVE_BLOCK_ENTITY = TagKey.of(RegistryKeys.BLOCK, identifierOf("pistons_can_move_block_entity"));
    public static final TagKey<Block> KILL_BALL_DOESNT_SHRINK_ON = TagKey.of(RegistryKeys.BLOCK, identifierOf("kill_ball_doesnt_shrink_on"));

    public static final StructureProcessorType<BookshelfProcessor> BOOKSHELF_PROCESSOR =
            Registry.register(Registries.STRUCTURE_PROCESSOR, Identifier.of("btc", "bookshelf_processor"), () -> BookshelfProcessor.CODEC);


    //To add another map for a structure make a new tag like below and also add a new json file with the path in the tag below under the path: data/btc/tags/worldgen/structure. Look at better_trial_chambers_maps for the format change the structure in it to the name of the structure.
    public static final TagKey<Structure> BETTER_TRIAL_CHAMBERS_TAG = TagKey.of(RegistryKeys.STRUCTURE, Identifier.of(MOD_ID, "better_trial_chambers"));

    public static final TagKey<Structure> SURFACE_INDICATOR_TAG = TagKey.of(RegistryKeys.STRUCTURE, Identifier.of(MOD_ID, "surface_indicator"));


    @Override
    public void onInitialize() {
        TradeOfferHelper.registerWanderingTraderOffers( 1, factories -> {
            factories.add(new BetterTrialChambersMapTrade());
        });

        ModCommands.initialize();
        ModMapDecorationTypes.initialize();
        ModBlocks.initialize();
        ModItems.initialize();
        ModBlockEntities.initialize();
        ModPotions.initialize();
        ModSounds.initialize();
        ModWaxings.initialize();
        ModInventoryItemRegistry.initialize();
        UnlockScrollManager.init();
        ModPackets.initialize();
        ModSpells.initialize();
        ModFluids.initialize();
        ModEvents.init();
        BTCConfig.load();
        ModStructureProcessors.registerProcessors();
        BTCSpawnQueue.init();
        GenMaker.ModWorldGeneration.generateModWorldGen();
        ModScreens.register();
        ModRecipes.registerRecipes();
        ModFeatures.registerFeatures();
        ModCarvers.registerCarvers();

        FabricDefaultAttributeRegistry.register(ModEntities.ELDRITCH_LUMINARY, EldritchLuminaryEntity.createEldritchLuminaryAttributes());
        FabricDefaultAttributeRegistry.register(ModEntities.COPPER_GOLEM, CopperGolemEntity.createCopperGolemAttributes());
        FabricDefaultAttributeRegistry.register(ModEntities.TUFF_GOLEM, TuffGolemEntity.createTuffGolemAttributes());
        FabricDefaultAttributeRegistry.register(ModEntities.KEY_GOLEM, KeyGolemEntity.createKeyGolemAttributes());
        FabricDefaultAttributeRegistry.register(ModEntities.HUGGER_ENTITY, HuggerEntity.createHuggerEntityAttributes());
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            ItemStack stack = player.getStackInHand(hand);
            BlockPos blockPos = hitResult.getBlockPos();
            BlockState state = world.getBlockState(blockPos);
            Block block = state.getBlock();
            if (player.hasStatusEffect(ModStatusEffects.BUILDER_BLUNDER) && !player.isCreative()) {
                boolean b = (block instanceof ChestBlock) || (block instanceof CraftingTableBlock) ||
                        (block instanceof CrafterBlock) || (block instanceof AnvilBlock) || (block instanceof DispenserBlock) ||
                        (block instanceof DropperBlock) || (block instanceof TrappedChestBlock) || (block instanceof BarrelBlock) ||
                        (block instanceof GrindstoneBlock) || (block instanceof StonecutterBlock) || (block instanceof EnchantingTableBlock) ||
                        (block instanceof FurnaceBlock) || (block instanceof BlastFurnaceBlock) || (block instanceof SmokerBlock) ||
                        (block instanceof SmithingTableBlock) || (block instanceof LoomBlock) || (block instanceof ComposterBlock) ||
                        (block instanceof CampfireBlock) || (block instanceof JukeboxBlock) || (block instanceof PedestalBlock) ||
                        (block instanceof VaultBlock) || (block instanceof KeyAcceptorBlock) || (block instanceof ItemPedestalBlock)||
                        (block instanceof DungeonDoorBlock) || (block instanceof LecternBlock) || (block instanceof EndPortalFrameBlock) ||
                        (block instanceof DragonEggBlock) || (block instanceof BedBlock) || (block instanceof BeaconBlock) ||
                        (block instanceof BellBlock) || (block instanceof BrewingStandBlock) || (block instanceof CauldronBlock) ||
                        (block instanceof NoteBlock) || (block instanceof DecoratedPotBlock) || (block instanceof FlowerPotBlock) ||
                        (block instanceof BeehiveBlock) || (block instanceof SignBlock) || (block instanceof HangingSignBlock) ||
                        (block instanceof EnderChestBlock) || (block instanceof ShulkerBoxBlock)  || (block instanceof CartographyTableBlock) ||
                        (block instanceof FletchingTableBlock) || (block instanceof ChiseledBookshelfBlock) || (block instanceof RepeaterBlock) ||
                        (block instanceof ComparatorBlock) || (block instanceof LeverBlock) || (block instanceof ButtonBlock) ||
                        (block instanceof HopperBlock) || (block instanceof TrapdoorBlock) || (block instanceof DoorBlock) ||
                        (block instanceof FenceGateBlock) || (block instanceof CakeBlock) || (block instanceof FarmlandBlock);

                if ((stack.getItem() instanceof BlockItem && !b) || ((b && player.isSneaking()) && stack.getItem() instanceof BlockItem) || stack.getItem() instanceof BoneMealItem || stack.getItem() instanceof BucketItem || stack.getItem() instanceof PowderSnowBucketItem || stack.getItem() instanceof EndCrystalItem || stack.getItem() instanceof BoatItem || stack.getItem() instanceof MinecartItem) {
                    return ActionResult.FAIL;
                } else if (stack.getItem() instanceof BlockItem && !player.isSneaking()) {
                    return ActionResult.PASS;
                }
            }
            return ActionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            var stack = player.getStackInHand(hand);
            if (stack.isOf(ModItems.PET_CHARM)) {
                if (entity instanceof MobEntity mob && mob.getType().isIn(BTC.PET_CHARM_WHITELIST)) {
                    LivingEntity owner = null;
                    boolean ownable = false;

                    if (entity instanceof Tameable tameable) {
                        owner = tameable.getOwner();
                        ownable = true;
                    } else if (entity instanceof TameableEntity ownableEntity) {
                        owner = ownableEntity.getOwner();
                        ownable = true;
                    }

                    if ((owner == player || !ownable) && !stack.contains(ModComponents.STORED_MOB_UUID)) {
                        UUID uuid = mob.getUuid();

                        mob.setInvulnerable(true);
                        mob.setPersistent();
                        var nbt = mob.writeNbt(new NbtCompound());


                        stack.set(ModComponents.STORED_MOB_UUID, uuid);

                        stack.set(ModComponents.STORED_MOB_NBT, nbt);
                        stack.set(ModComponents.STORED_ENTITY_TYPE, mob.getType());

                        String petName = mob.hasCustomName() ? mob.getCustomName().getString() : mob.getType().getName().getString();
                        stack.set(ModComponents.STORED_ENTITY_NAME, petName);

                        String ownerName = owner != null ? owner.getName().getString() : player.getName().getString();
                        stack.set(ModComponents.STORED_OWNER_NAME, ownerName);

                        player.sendMessage(Text.translatable("item.btc.pet_charm.action.bind"), true);

                        for(int i = 0; i < 7; ++i) {
                            double d0 = mob.getRandom().nextGaussian() * 0.02D;
                            double d1 = mob.getRandom().nextGaussian() * 0.02D;
                            double d2 = mob.getRandom().nextGaussian() * 0.02D;
                            mob.getWorld().addParticle(ParticleTypes.HEART, mob.getParticleX(1.0D), mob.getRandomBodyY() + 0.5D, mob.getParticleZ(1.0D), d0, d1, d2);
                        }

                        return ActionResult.SUCCESS;
                    }
                }
            }
            return ActionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
             if (player.isCreativeLevelTwoOp() && player.getStackInHand(hand).isOf(ModItems.KILL_STICK) && !(entity instanceof PlayerEntity) && world instanceof ServerWorld serverWorld) {
                 entity.discard();
                 return ActionResult.SUCCESS;
             }
             return ActionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            ItemStack stack = player.getStackInHand(hand);

            if (stack.isOf(Items.GUNPOWDER) && BTCConfig.placableGunpowder && !(world.getBlockState(hitResult.getBlockPos()).getBlock() instanceof GunpowderBarrelBlock)) {
                BlockPos pos;

                if (world.getBlockState(hitResult.getBlockPos()).isReplaceable()) {
                    pos = hitResult.getBlockPos();
                } else {
                    pos = hitResult.getBlockPos().offset(hitResult.getSide());
                }

                if (world.getBlockState(pos).isReplaceable()) {
                    BlockState state = ModBlocks.GUNPOWDER_DUST.getDefaultState();

                    if (state.canPlaceAt(world, pos)) {
                        if (!world.isClient) {
                            BlockState connectedState = ((GunpowderDustBlock)state.getBlock())
                                    .getConnectionState(world, state, pos);

                            world.setBlockState(pos, connectedState, Block.NOTIFY_ALL);

                            world.playSound(null, pos, SoundEvents.BLOCK_SAND_PLACE, SoundCategory.BLOCKS, 1.0f, 1.0f);
                            if (!player.getAbilities().creativeMode) {
                                stack.decrement(1);
                            }
                        }
                        return ActionResult.success(world.isClient);
                    }
                }
            } else if (stack.isOf(Items.NAUTILUS_SHELL) && BTCConfig.placableNautilusShell) {
                BlockPos pos;

                if (world.getBlockState(hitResult.getBlockPos()).isReplaceable()) {
                    pos = hitResult.getBlockPos();
                } else {
                    pos = hitResult.getBlockPos().offset(hitResult.getSide());
                }

                if (world.getBlockState(pos).isReplaceable()) {
                    BlockState state;

                    if (world.getBlockState(pos).isOf(Blocks.WATER)) {
                        state = ModBlocks.NAUTILUS_SHELL.getDefaultState().with(Properties.WATERLOGGED, true);
                    } else {
                        state = ModBlocks.NAUTILUS_SHELL.getDefaultState();
                    }

                    if (state.getBlock() instanceof VoxelShapedBlock voxelShapedBlock && voxelShapedBlock.canPlace(state, world, pos)) {
                        if (!world.isClient) {

                            world.setBlockState(pos, state, Block.NOTIFY_ALL);

                            world.playSound(null, pos, SoundEvents.BLOCK_BONE_BLOCK_PLACE, SoundCategory.BLOCKS, 1.0f, 1.0f);
                            stack.decrementUnlessCreative(1, player);
                        }
                        return ActionResult.success(world.isClient);
                    }
                }
            } else if (stack.isOf(Items.SLIME_BALL) && BTCConfig.placableSlimeBall) {
                BlockPos pos;

                if (world.getBlockState(hitResult.getBlockPos()).isReplaceable()) {
                    pos = hitResult.getBlockPos();
                } else {
                    pos = hitResult.getBlockPos().offset(hitResult.getSide());
                }

                if (world.getBlockState(pos).isReplaceable()) {
                    BlockState state;

                    if (world.getBlockState(pos).isOf(Blocks.WATER)) {
                        state = ModBlocks.SLIME_LAYER.getDefaultState().with(Properties.WATERLOGGED, true);
                    } else {
                        state = ModBlocks.SLIME_LAYER.getDefaultState();
                    }

                    if (state.getBlock() instanceof SlimeLayerBlock slimeLayerBlock && slimeLayerBlock.canPlace(state, world, pos)) {
                        if (!world.isClient) {

                            world.setBlockState(pos, state, Block.NOTIFY_ALL);

                            world.playSound(null, pos, SoundEvents.BLOCK_SLIME_BLOCK_PLACE, SoundCategory.BLOCKS, 1.0f, 1.0f);
                            stack.decrementUnlessCreative(1, player);
                        }
                        return ActionResult.success(world.isClient);
                    }
                }
            }
            return ActionResult.PASS;
        });

        //TODO GET RID OF WHEN BUILDING MOD FOR ANY RELEASE
//        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
//            UseBlockCallback.EVENT.register(OxidizeOnClick::onUseBlock);
//        }
//        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
//            if (!world.isClient && hand == Hand.MAIN_HAND) {
//                if (player.getStackInHand(hand).getItem() == ModItems.COPPER_WRENCH) {
//                    // Your custom logic here
//                    System.out.println("Left-clicked block at: " + pos);
//
//                    // Example: change block or print properties
//                    if (world.getBlockState(pos).contains(Properties.FACING)) {
//                        var stateRotate = world.getBlockState(pos);
//                        world.setBlockState(pos, stateRotate.cycle(Properties.FACING));
//                        System.out.println("Block facing: " + world.getBlockState(pos).get(Properties.FACING));
//                    }
//
//                    // Cancel normal attack
//                    return ActionResult.SUCCESS;
//                }
//            }
//            return ActionResult.PASS;
//        });

    }
    public static void println(Object... args) {
        System.out.println(String.join(" ", Arrays.stream(args).map(Object::toString).toArray(String[]::new)));
    }
    public static Identifier identifierOf(String id) {
        return Identifier.of(BTC.MOD_ID, id);
    }





    public static void HandleBlockEntityShenanigans(BlockEntity input, BlockEntity output, World world) {
        if (input != null && output != null && world != null) {
            output.readComponentlessNbt(input.createComponentlessNbt(world.getRegistryManager()), world.getRegistryManager());
            output.setComponents(input.getComponents());
            output.markDirty();
        }
    }



    @Override
    public void onTerraBlenderInitialized() {
        Regions.register(new ModOverworldRegion(BTC.identifierOf("overworld"), 12));
    }
}
