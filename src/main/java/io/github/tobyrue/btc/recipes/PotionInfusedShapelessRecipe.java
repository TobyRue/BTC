package io.github.tobyrue.btc.recipes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tobyrue.btc.regestries.ModRecipes;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.ShapelessRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;

public class PotionInfusedShapelessRecipe extends ShapelessRecipe {
    private final String group;
    private final CraftingRecipeCategory category;
    private final ItemStack result;
    private final DefaultedList<Ingredient> ingredients;

    public PotionInfusedShapelessRecipe(
            String group,
            CraftingRecipeCategory category,
            ItemStack result,
            DefaultedList<Ingredient> ingredients
    ) {
        super(group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
    }

    private boolean isPotionStack(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.isOf(Items.POTION)
                || stack.isOf(Items.SPLASH_POTION)
                || stack.isOf(Items.LINGERING_POTION));
    }

    private ItemStack findPotionStack(CraftingRecipeInput input) {
        for (int i = 0; i < input.getSize(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (isPotionStack(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        ItemStack potion = findPotionStack(input);
        if (potion.isEmpty() || !potion.contains(DataComponentTypes.POTION_CONTENTS)) {
            return false;
        }

        java.util.List<ItemStack> nonPotionStacks = new java.util.ArrayList<>();
        for (int i = 0; i < input.getSize(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (!stack.isEmpty() && !isPotionStack(stack)) {
                nonPotionStacks.add(stack);
            }
        }

        if (nonPotionStacks.size() != this.ingredients.size()) {
            return false;
        }

        CraftingRecipeInput nonPotionInput = CraftingRecipeInput.create(
                nonPotionStacks.size(),
                1,
                nonPotionStacks
        );
        return super.matches(nonPotionInput, world);
    }
    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        ItemStack crafted = this.result.copy();
        ItemStack potion = findPotionStack(input);

        if (!potion.isEmpty() && potion.contains(DataComponentTypes.POTION_CONTENTS)) {
            crafted.set(
                    DataComponentTypes.POTION_CONTENTS,
                    potion.get(DataComponentTypes.POTION_CONTENTS)
            );
        }

        return crafted;
    }

    @Override
    public DefaultedList<ItemStack> getRemainder(CraftingRecipeInput input) {
        DefaultedList<ItemStack> remainders = DefaultedList.ofSize(input.getSize(), ItemStack.EMPTY);

        for (int i = 0; i < input.getSize(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (isPotionStack(stack)) {
                remainders.set(i, new ItemStack(Items.GLASS_BOTTLE));
            } else if (stack.getItem().hasRecipeRemainder()) {
                remainders.set(i, new ItemStack(stack.getItem().getRecipeRemainder()));
            }
        }

        return remainders;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.POTION_INFUSED_SHAPELESS_SERIALIZER;
    }

    public static class Serializer implements RecipeSerializer<PotionInfusedShapelessRecipe> {
        private static final MapCodec<DefaultedList<Ingredient>> INGREDIENTS_CODEC =
                Ingredient.DISALLOW_EMPTY_CODEC
                        .listOf()
                        .fieldOf("ingredients")
                        .flatXmap(
                                list -> {
                                    Ingredient[] arr = list.toArray(Ingredient[]::new);
                                    if (arr.length == 0) {
                                        return com.mojang.serialization.DataResult.error(() -> "No ingredients for shapeless recipe");
                                    }
                                    DefaultedList<Ingredient> defaulted = DefaultedList.ofSize(arr.length, Ingredient.EMPTY);
                                    for (int i = 0; i < arr.length; i++) {
                                        defaulted.set(i, arr[i]);
                                    }
                                    return com.mojang.serialization.DataResult.success(defaulted);
                                },
                                list -> com.mojang.serialization.DataResult.success(list)
                        );

        public static final MapCodec<PotionInfusedShapelessRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(r -> r.group),
                CraftingRecipeCategory.CODEC.fieldOf("category").orElse(CraftingRecipeCategory.MISC).forGetter(r -> r.category),
                ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(r -> r.result),
                INGREDIENTS_CODEC.forGetter(r -> r.ingredients)
        ).apply(instance, PotionInfusedShapelessRecipe::new));

        public static final PacketCodec<RegistryByteBuf, PotionInfusedShapelessRecipe> PACKET_CODEC =
                PacketCodec.ofStatic(Serializer::write, Serializer::read);

        private static PotionInfusedShapelessRecipe read(RegistryByteBuf buf) {
            String group = buf.readString();
            CraftingRecipeCategory category = buf.readEnumConstant(CraftingRecipeCategory.class);
            int count = buf.readVarInt();
            DefaultedList<Ingredient> ingredients = DefaultedList.ofSize(count, Ingredient.EMPTY);
            for (int i = 0; i < count; i++) {
                ingredients.set(i, Ingredient.PACKET_CODEC.decode(buf));
            }
            ItemStack result = ItemStack.PACKET_CODEC.decode(buf);
            return new PotionInfusedShapelessRecipe(group, category, result, ingredients);
        }

        private static void write(RegistryByteBuf buf, PotionInfusedShapelessRecipe recipe) {
            buf.writeString(recipe.group);
            buf.writeEnumConstant(recipe.category);
            buf.writeVarInt(recipe.ingredients.size());
            for (Ingredient ingredient : recipe.ingredients) {
                Ingredient.PACKET_CODEC.encode(buf, ingredient);
            }
            ItemStack.PACKET_CODEC.encode(buf, recipe.result);
        }

        @Override
        public MapCodec<PotionInfusedShapelessRecipe> codec() {
            return CODEC;
        }

        @Override
        public PacketCodec<RegistryByteBuf, PotionInfusedShapelessRecipe> packetCodec() {
            return PACKET_CODEC;
        }
    }
}