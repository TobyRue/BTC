package io.github.tobyrue.btc.client;

import io.github.tobyrue.btc.block.entities.BonfireBlockEntity;
import io.github.tobyrue.btc.item.ModItems;
import io.github.tobyrue.btc.util.BonfirePlayerData;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;

public class BonfireBlockEntityRenderer implements BlockEntityRenderer<BonfireBlockEntity> {
    private static final ItemStack STACK = new ItemStack(ModItems.HEROIC_SWORD, 1);

    public BonfireBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {}

    @Override
    public void render(BonfireBlockEntity entity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
        var localPlayer = MinecraftClient.getInstance().player;
        if (localPlayer == null) return;
        renderItem(entity, STACK, matrices, vertexConsumers, light);


        NbtCompound bonfireData = ((BonfirePlayerData) localPlayer).btc$getBonfireData();
        if (bonfireData != null && bonfireData.contains("pos")) {
            BlockPos savedPos = BlockPos.fromLong(bonfireData.getLong("pos"));
            if (savedPos.equals(entity.getPos())) {

                matrices.push();
                matrices.translate(0.5, 0.1, 0.5);
                matrices.scale(0.5f, 0.5f, 0.5f);
                matrices.translate(-0.5, -0.1, -0.5);

                final int fullBright = LightmapTextureManager.MAX_LIGHT_COORDINATE;
                VertexConsumerProvider fireCutoutEmissiveProvider = layer -> {
                    VertexConsumer base = vertexConsumers.getBuffer(RenderLayer.getCutout());
                    return new VertexConsumer() {
                        @Override
                        public VertexConsumer vertex(float x, float y, float z) {
                            return base.vertex(x, y, z);
                        }

                        @Override
                        public VertexConsumer color(int red, int green, int blue, int alpha) {
                            return base.color(255, 255, 255, 255);
                        }

                        @Override
                        public VertexConsumer texture(float u, float v) {
                            return base.texture(u, v);
                        }

                        @Override
                        public VertexConsumer overlay(int u, int v) {
                            return base.overlay(u, v);
                        }

                        @Override
                        public VertexConsumer light(int u, int v) {
                            return base.light(fullBright);
                        }

                        @Override
                        public VertexConsumer normal(float x, float y, float z) {
                            return base.normal(x, y, z);
                        }
                    };
                };

                MinecraftClient.getInstance().getBlockRenderManager().renderBlockAsEntity(
                        Blocks.FIRE.getDefaultState(),
                        matrices,
                        fireCutoutEmissiveProvider,
                        fullBright,
                        OverlayTexture.DEFAULT_UV
                );

                matrices.pop();

                if (entity.getWorld() != null && entity.getWorld().random.nextFloat() < 0.15f) {
                    entity.getWorld().addParticle(
                            ParticleTypes.FLAME,
                            entity.getPos().getX() + 0.5 + (entity.getWorld().random.nextGaussian() * 0.1),
                            entity.getPos().getY() + 0.3,
                            entity.getPos().getZ() + 0.5 + (entity.getWorld().random.nextGaussian() * 0.1),
                            0, 0.03, 0
                    );
                }
            }
        }
    }

    public void renderItem(BonfireBlockEntity blockEntity, ItemStack stack, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        matrices.translate(0.365, 0.8, 0.5);
        matrices.scale(1.5f, 1.5f, 1.5f);
        matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(135));
        MinecraftClient.getInstance().getItemRenderer().renderItem(stack, ModelTransformationMode.GROUND, light, OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, blockEntity.getWorld(), 0);
        matrices.pop();
    }

    private void spawnPrivateParticles(BonfireBlockEntity entity) {
        if (entity.getWorld() != null && entity.getWorld().random.nextFloat() < 0.2f) {
            double px = entity.getPos().getX() + 0.5 + (entity.getWorld().random.nextDouble() - 0.5) * 0.4;
            double py = entity.getPos().getY() + 0.3;
            double pz = entity.getPos().getZ() + 0.5 + (entity.getWorld().random.nextDouble() - 0.5) * 0.4;

            entity.getWorld().addParticle(ParticleTypes.FLAME, px, py, pz, 0, 0.04, 0);

            if (entity.getWorld().random.nextFloat() < 0.1f) {
                entity.getWorld().addParticle(ParticleTypes.LARGE_SMOKE, px, py + 0.2, pz, 0, 0.02, 0);
            }
        }
    }
}