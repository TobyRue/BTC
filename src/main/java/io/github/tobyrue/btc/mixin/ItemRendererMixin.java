package io.github.tobyrue.btc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.item.ModItems;
import net.minecraft.client.render.item.ItemModels;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {

    @Shadow
    @Final
    private ItemModels models;

    @Unique
    private boolean btc$isHandheld(ModelTransformationMode mode) {
        return mode.isFirstPerson()
                || mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND
                || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND;
    }

    @Unique
    private BakedModel btc$getModel(String path) {
        return this.models.getModelManager()
                .getModel(ModelIdentifier.ofInventoryVariant(Identifier.of(BTC.MOD_ID, path)));
    }

    @ModifyVariable(
            method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private BakedModel btc$swapModelByMode(
            BakedModel bakedModel,
            @Local(argsOnly = true) ItemStack stack,
            @Local(argsOnly = true) ModelTransformationMode renderMode
    ) {
        if (!stack.isOf(ModItems.SPELL_BOOK)) {
            return bakedModel;
        }

        String targetModel = btc$isHandheld(renderMode) ? "spell_book" : "spell_book_item";
        BakedModel replacement = btc$getModel(targetModel);
        return replacement != null ? replacement : bakedModel;
    }
}