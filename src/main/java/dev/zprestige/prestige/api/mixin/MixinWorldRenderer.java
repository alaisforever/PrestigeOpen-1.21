package dev.zprestige.prestige.api.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.impl.FrustrumEvent;
import dev.zprestige.prestige.client.event.impl.LightEvent;
import dev.zprestige.prestige.client.event.impl.Render3DEvent;
import dev.zprestige.prestige.client.module.impl.visuals.ShaderESP;
import dev.zprestige.prestige.client.shader.ShaderEspRenderer;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={WorldRenderer.class})
public class MixinWorldRenderer {

    @Shadow
    public Frustum frustum;

    @Inject(method = "render", at = @At("RETURN"))
    private void renderShaderEsp(RenderTickCounter counter, boolean blockOutline, Camera camera,
                                 GameRenderer gameRenderer, LightmapTextureManager lightmap,
                                 Matrix4f positionMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        RenderHelper.getProjectionMatrix().set(projectionMatrix);
        RenderHelper.getPositionMatrix().set(positionMatrix);
        RenderHelper.getModelViewMatrix().set(RenderSystem.getModelViewMatrix());
        MatrixStack matrices = new MatrixStack();
        matrices.multiplyPositionMatrix(positionMatrix);
        new Render3DEvent(matrices, counter.getTickDelta(true)).invoke();
        ShaderESP module = ShaderESP.active();
        if (module != null) {
            module.renderer.render(module, matrices, camera, counter.getTickDelta(true), frustum);
        }
    }

    @Inject(method = "getEntityOutlinesFramebuffer", at = @At("HEAD"), cancellable = true)
    private void shaderEspTarget(CallbackInfoReturnable<Framebuffer> ci) {
        if (ShaderEspRenderer.isCapturing()) ci.setReturnValue(ShaderEspRenderer.getCaptureTarget());
    }

    @Inject(method = {"reload(Lnet/minecraft/resource/ResourceManager;)V", "close"}, at = @At("HEAD"))
    private void releaseShaderEsp(CallbackInfo ci) {
        ShaderESP.releaseResources();
    }

    @ModifyVariable(method={"getLightmapCoordinates(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)I"}, at=@At(value="STORE"), ordinal=0)
    private static int getLightmapCoordinatesModifySkyLight(int n) {
        if (Prestige.Companion.getSelfDestructed()) {
            return n;
        }
        LightEvent lightEvent = new LightEvent();
        if (lightEvent.invoke()) {
            return Math.max(15, n);
        }
        return n;
    }

    @Inject(at={@At(value="RETURN")}, method={"setupFrustum"})
    void onUpdateFrustum(Vec3d vec3d, Matrix4f positionMatrix, Matrix4f projectionMatrix, CallbackInfo callbackInfo) {
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        new FrustrumEvent(frustum).invoke();
    }
}
