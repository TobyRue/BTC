package io.github.tobyrue.btc.client;

import io.github.tobyrue.btc.BTC;
import io.github.tobyrue.btc.entity.custom.EldritchLuminaryEntity;
import io.github.tobyrue.btc.entity.custom.HuggerEntity;
import io.github.tobyrue.btc.regestries.ModModelLayers;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.SpiderEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

@Environment(EnvType.CLIENT)
public class HuggerEntityRenderer extends MobEntityRenderer<HuggerEntity, HuggerEntityModel<HuggerEntity>> {

    private static final Identifier NORMAL =
            Identifier.of(BTC.MOD_ID, "textures/entity/hugger.png");
    private static final Identifier ANGRY =
            Identifier.of(BTC.MOD_ID, "textures/entity/hugger_angry.png");

    public HuggerEntityRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new HuggerEntityModel<>(ctx.getPart(ModModelLayers.HUGGER)), 0.4f);
    }


    @Override
    public Identifier getTexture(HuggerEntity entity) {
        return (entity.getTarget() != null || entity.isAttacking() || entity.hasVehicle()) ? ANGRY : NORMAL;
    }

    public static Quaternionf getSurfaceAlignment(Vec3d surfaceNormal) {
        Vector3f currentUp = new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f targetUp = new Vector3f((float) surfaceNormal.x, (float) surfaceNormal.y, (float) surfaceNormal.z).normalize();

        return new Quaternionf().rotationTo(currentUp, targetUp);
    }

    @Override
    protected void setupTransforms(HuggerEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        Vec3d normal = entity.getSurfaceNormal();
        boolean isFlatFloor = Math.abs(normal.x) < 1.0e-4
                && Math.abs(normal.y - 1.0) < 1.0e-4
                && Math.abs(normal.z) < 1.0e-4;
        if (!isFlatFloor) {
            matrices.translate(-normal.x * 0.35, 0.3125, -normal.z * 0.35);
        }
        if (Math.abs(normal.y - 1.0) > 1.0e-4 || Math.abs(normal.x) > 1.0e-4 || Math.abs(normal.z) > 1.0e-4) {
            matrices.multiply(getSurfaceAlignment(normal));
        }

        super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);


    }
    @Override
    public void render(HuggerEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
//        matrices.push();
//        Quaternionf align = getSurfaceAlignment(entity.getSurfaceNormal());
//        matrices.multiply(align);
//        matrices.pop();
    }
}