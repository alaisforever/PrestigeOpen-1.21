package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.shader.ShaderEspRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @Redirect(
            method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/feature/FeatureRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/Entity;FFFFFF)V"))
    private void renderFeaturesOutsideEspMask(FeatureRenderer<Entity, ?> feature, MatrixStack matrices,
                                             VertexConsumerProvider consumers, int light, Entity entity,
                                             float limbAngle, float limbDistance, float tickDelta,
                                             float animationProgress, float headYaw, float headPitch) {
        // Only the posed player model belongs in this mask. Item, armor, cape and
        // elytra feature renderers must not add geometry or run item render passes.
        if (!ShaderEspRenderer.isCapturing()) {
            feature.render(matrices, consumers, light, entity, limbAngle, limbDistance,
                    tickDelta, animationProgress, headYaw, headPitch);
        }
    }
}
