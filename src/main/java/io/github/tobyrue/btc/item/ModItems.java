package io.github.tobyrue.btc.item;

import io.github.tobyrue.btc.*;
import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.block.fluids.ModFluids;
import io.github.tobyrue.btc.entity.ModEntities;
import io.github.tobyrue.btc.enums.WrenchType;
import io.github.tobyrue.btc.regestries.ModComponents;
import io.github.tobyrue.btc.regestries.ModSounds;
import io.github.tobyrue.btc.spells.KillBallSpell;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.impl.transfer.item.ComposterWrapper;
import net.minecraft.block.ComposterBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class ModItems {

    public static Item register(Item item, String id) {
        // Create the identifier for the item.
        Identifier itemID = Identifier.of(BTC.MOD_ID, id);

        // Register the item.
        Item registeredItem = Registry.register(Registries.ITEM, itemID, item);

        // Return the registered item!
        return registeredItem;
    }
    public static final Item TOXIC_SLUDGE_BUCKET = Registry.register(Registries.ITEM, BTC.identifierOf("toxic_sludge_bucket"), new BucketItem(ModFluids.TOXIC_SLUDGE_SOURCE, new Item.Settings().recipeRemainder(Items.BUCKET).maxCount(1)));

    public static final Item BUTTER = register(
            new ButterBucket(new Item.Settings().maxCount(1)),
            "butter"
    );
    public static final Item CORN = register(
            new AliasedTranslatedBlockItem(ModBlocks.CORN_STALK, new Item.Settings(), BTC.identifierOf("corn")),
            "corn"
    );
    public static final Item SALT = register(
            new Item(new Item.Settings()),
            "salt"
    );
    public static final Item RAGE_PEPPER = register(
            new RagePepperItem(new Item.Settings().food(ModComponents.RAGE_PEPPER)),
            "rage_pepper"
    );
    public static final Item COOKED_MEAT_CLUB = register(
            new Item(new Item.Settings().maxCount(1).food(ModComponents.COOKED_MEAT_CLUB).attributeModifiers(AxeItem.createAttributeModifiers(ToolMaterials.STONE, 7.0F, -3.2F))),
            "cooked_meat_club"
    );

    public static final Item RAW_MEAT_CLUB = register(
            new Item(new Item.Settings().maxCount(1).food(ModComponents.RAW_MEAT_CLUB).attributeModifiers(AxeItem.createAttributeModifiers(ToolMaterials.WOOD, 6.0F, -3.2F))),
            "raw_meat_club"
    );

    public static final Item TRIAL_JERKY = register(
            new Item(new Item.Settings().food(ModComponents.TRIAL_JERKY)),
            "trial_jerky"
    );

    public static final Item GREEN_APPLE = register(
            new GreenAppleItem(new Item.Settings().food(FoodComponents.APPLE)),
            "green_apple"
    );

    public static final Item AMETHYST_LENS = register(
            new AmethystLensItem(new Item.Settings().maxCount(1)),
            "amethyst_lens"
    );

    public static final Item ELDRITCH_ARMOR_TRIM = register(
            SmithingTemplateItem.of(BTC.identifierOf("eldritch"), FeatureFlags.VANILLA),
            "eldritch_armor_trim_smithing_template"
    );
    public static final Item SUN_ARMOR_TRIM = register(
            SmithingTemplateItem.of(BTC.identifierOf("sun"), FeatureFlags.VANILLA),
            "sun_armor_trim_smithing_template"
    );
    public static final Item UNBREAKABLE_UPGRADE_TEMPLATE = register(
            new Item(new Item.Settings().maxCount(1)),
            "unbreakable_upgrade_template"
    );
    public static final Item PET_CHARM = register(
            new PetCharmItem(new Item.Settings().maxCount(1)),
            "pet_charm"
    );
    public static final Item BLOCK_KEY = register(
            new BlockKeyItem(new Item.Settings().maxCount(1)),
            "block_key"
    );

    public static final Item SELECTOR = register(
            new SelectorItem(new Item.Settings().maxCount(1)),
            "selector"
    );

    public static final Item UNLOCK_SCROLL = register(
            new UnlockScrollItem(),
            "unlock_scroll"
    );

    public static final Item EMPTY_SCROLL = register(
            new Item(new Item.Settings()),
            "empty_scroll"
    );
    public static final Item TEST = register(
            new TestItem(new Item.Settings()),
            "test_screen"
    );
    public static final Item SCOPED_CROSSBOW = register(
            new ScopedCrossbow(new Item.Settings().maxCount(1)),
            "scoped_crossbow"
    );
    public static final Item HEROIC_SWORD = register(
            new HeroicSwordItem(new Item.Settings().maxCount(1)),
            "heroic_sword"
    );
    public static final Item SPELLSTONE = register(
            new SpellstoneItem(new Item.Settings().maxCount(1 )),
            "spellstone"
    );
    public static final Item RUBY_TRIAL_KEY = register(
            new Item(new Item.Settings()),
            "ruby_trial_key"
    );
    public static final Item BOSS_KEY = register(
            new Item(new Item.Settings()),
            "boss_key"
    );
    public static final Item COPPER_WRENCH = register(new WrenchItem(new Item.Settings().maxCount(1).rarity(Rarity.COMMON).component(ModComponents.WRENCH_TYPE, WrenchType.ROTATE).component(ModComponents.WRENCH_SUBTYPE, WrenchType.WireSubtype.CONNECTION).component(ModComponents.WRENCH_CONNECTION, "null").component(ModComponents.WRENCH_OPERATOR, "null").component(ModComponents.WRENCH_DELAY, -1)),
            "copper_wrench"
    );
    public static final Item KILL_STICK = register(new KillStickItem(new Item.Settings().maxCount(1).rarity(Rarity.COMMON)),
            "kill_stick"
    );
//    public static final Item IRON_WRENCH = register(new IronWrenchItem(new Item.Settings().maxCount(1).rarity(Rarity.COMMON)),
//        "iron_wrench"
//    );
//    public static final Item GOLD_WRENCH = register(new GoldWrenchItem(new Item.Settings().maxCount(1).rarity(Rarity.RARE)),
//            "gold_wrench"
//    );

    public static final Item DRAGON_ROD = register(new Item(new Item.Settings().rarity(Rarity.RARE).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)),
            "dragon_rod"
    );
    public static final Item ENCHANTED_PAPER = register(new Item(new Item.Settings().rarity(Rarity.RARE).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)),
            "enchanted_paper"
    );
    public static final Item STAFF = register(
            new StaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "staff"
    );
    public static final Item WIND_STAFF = register(
        new io.github.tobyrue.btc.item.staffs.WindStaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "wind_staff"
    );
    public static final Item FIRE_STAFF = register(
            new io.github.tobyrue.btc.item.staffs.FireStaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "fire_staff"
    );
    public static final Item DRAGON_STAFF = register(
            new io.github.tobyrue.btc.item.staffs.DragonStaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "dragon_staff"
    );
    public static final Item WATER_STAFF = register(
            new io.github.tobyrue.btc.item.staffs.WaterStaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "water_staff"
    );
    public static final Item EARTH_STAFF = register(
            new io.github.tobyrue.btc.item.staffs.EarthStaffItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "earth_staff"
    );
    public static final Item ELDRITCH_LUMINARY_SPAWN_EGG = register(
            new SpawnEggItem(ModEntities.ELDRITCH_LUMINARY, 0x37BBDD, 0xCC9104, new Item.Settings()),
            "eldritch_luminary_spawn_egg"
    );
    public static final Item COPPER_GOLEM_SPAWN_EGG = register(
            new SpawnEggItem(ModEntities.COPPER_GOLEM, 0xC87456, 0x8A422B, new Item.Settings()),
            "copper_golem_spawn_egg"
    );
    public static final Item TUFF_GOLEM_SPAWN_EGG = register(
            new SpawnEggItem(ModEntities.TUFF_GOLEM, 0x636C6D, 0xC6881B, new Item.Settings()),
            "tuff_golem_spawn_egg"
    );
    public static final Item KEY_GOLEM_SPAWN_EGG = register(
            new SpawnEggItem(ModEntities.KEY_GOLEM, 0xFFAB00, 0xFF9C00, new Item.Settings()),
            "key_golem_spawn_egg"
    );
    public static final Item HUGGER_SPAWN_EGG = register(
            new SpawnEggItem(ModEntities.HUGGER_ENTITY, 0xF48686, 0xF29696, new Item.Settings()),
            "hugger_spawn_egg"
    );
    public static final Item WATER_BLAST = register(
            new WaterBlastItem(new Item.Settings().rarity(Rarity.UNCOMMON)),
            "water_blast"
    );
    public static final Item SPELL_BOOK = register(
            new SpellBookItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),
            "spell_book_item"
    );

    public static final Item CRYSTAL_FOREST_MUSIC_DISC = register(
            new Item(new Item.Settings().maxCount(1).rarity(Rarity.RARE).jukeboxPlayable(ModSounds.CRYSTAL_FOREST_KEY)),
            "crystal_forest_music_disc"
    );
    public static final Item SEA_MINE = register(
            new SeaMineItem(new Item.Settings()),
            "sea_mine"
    );

    public static void initialize() {
        Registries.ITEM.addAlias(BTC.identifierOf("pet_totem"), BTC.identifierOf("pet_charm"));
        CompostingChanceRegistry.INSTANCE.add(ModItems.CORN, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(ModItems.GREEN_APPLE, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(ModItems.RAGE_PEPPER, 1.0F);
    }
}