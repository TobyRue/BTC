package io.github.tobyrue.btc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.*;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Shadow
    @Nullable
    private PostEffectProcessor entityOutlinePostProcessor;

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    @Final
    private BufferBuilderStorage bufferBuilders;

    @Unique
    private boolean btc$outlineRenderedThisFrame;

    @Inject(method = "render", at = @At("HEAD"))
    private void btc$resetOutlineFlag(
            RenderTickCounter tickCounter,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightmapTextureManager lightmapTextureManager,
            Matrix4f positionMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        this.btc$outlineRenderedThisFrame = false;
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WorldRenderer;checkEmpty(Lnet/minecraft/client/util/math/MatrixStack;)V",
                    ordinal = 1
            )
    )
    private void btc$renderBlockEntityOutlines(
            RenderTickCounter tickCounter,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightmapTextureManager lightmapTextureManager,
            Matrix4f positionMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        if (this.entityOutlinePostProcessor == null || this.btc$outlineRenderedThisFrame) {
            return;
        }

        this.bufferBuilders.getOutlineVertexConsumers().draw();
        this.entityOutlinePostProcessor.render(tickCounter.getTickDelta(false));
        this.client.getFramebuffer().beginWrite(false);
        this.btc$outlineRenderedThisFrame = true;
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gl/PostEffectProcessor;render(F)V"
            )
    )
    private void btc$renderOutlinePostProcessorOnce(
            PostEffectProcessor instance, float tickDelta, Operation<Void> original
    ) {
        if (instance == this.entityOutlinePostProcessor) {
            if (this.btc$outlineRenderedThisFrame) {
                return;
            }
            this.btc$outlineRenderedThisFrame = true;
        }

        original.call(instance, tickDelta);
    }
}