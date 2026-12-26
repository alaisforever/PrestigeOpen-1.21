package dev.zprestige.prestige.api.mixin;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.gl.ShaderStage;
import net.minecraft.util.hit.HitResult;
import dev.zprestige.prestige.client.event.impl.TiltEvent;
import dev.zprestige.prestige.client.event.impl.FovEvent;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import dev.zprestige.prestige.client.shader.GlProgram;
import dev.zprestige.prestige.client.event.impl.FloatingItemEvent;
import dev.zprestige.prestige.client.event.impl.Render3DEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.joml.Matrix4fc;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Overwrite;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.entity.projectile.ProjectileUtil;
import dev.zprestige.prestige.client.event.impl.ReachEvent;
import dev.zprestige.prestige.client.Prestige;
import java.util.function.Function;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.resource.ResourceFactory;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = { GameRenderer.class }, priority = 999)
public class MixinGameRenderer
{
    @Shadow
    public int floatingItemTimeLeft;
    @Shadow
    @Final
    public MinecraftClient client;
    public MinecraftClient mc;

    public MixinGameRenderer() {
        mc = MinecraftClient.getInstance();
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void modifyFov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Double> ci) {
        if (changingFov && client.world != null && !Prestige.Companion.getSelfDestructed()) {
            FovEvent event = new FovEvent(ci.getReturnValue());
            event.invoke();
            ci.setReturnValue(event.getFov());
        }
    }

    @ModifyArgs(method = "updateCrosshairTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;findCrosshairTarget(Lnet/minecraft/entity/Entity;DDF)Lnet/minecraft/util/hit/HitResult;"))
    void modifyReach(Args args) {
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        ReachEvent event = new ReachEvent(0);
        if (event.invoke()) {
            args.set(1, (double) args.get(1) + event.getReach());
            args.set(2, (double) args.get(2) + event.getReach());
        }
    }
    
    @Inject(at = { @At(value = "FIELD", target = "Lnet/minecraft/client/render/GameRenderer;floatingItemTimeLeft:I", ordinal = 1) }, method = { "tick" })
    void adjustFloatingTimeLeft(CallbackInfo callbackInfo) {
        if (!Prestige.Companion.getSelfDestructed()) {
            FloatingItemEvent event = new FloatingItemEvent(0);
            event.invoke();
            floatingItemTimeLeft -= event.getSpeed();
        }
    }

    @Inject(method = "loadPrograms", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 0), locals = LocalCapture.CAPTURE_FAILHARD)
    void loadAllTheShaders(ResourceFactory factory, CallbackInfo ci, List<ShaderStage> stages, List<Pair<ShaderProgram, Consumer<ShaderProgram>>> shadersToLoad) {
        GlProgram.forEachProgram(loader -> shadersToLoad.add(new Pair<>(loader.getLeft().apply(factory), loader.getRight())));
    }

    @Inject(at = { @At("HEAD") }, method = { "tiltViewWhenHurt" }, cancellable = true)
    void tiltViewWhenHurt(MatrixStack matrixStack, float n, CallbackInfo callbackInfo) {
        if (!Prestige.Companion.getSelfDestructed()) {
            if (new TiltEvent().invoke()) {
                callbackInfo.cancel();
            }
        }
    }

    @Unique
    private boolean prestige$floatingScaled;

    @Inject(method = "renderFloatingItem", at = @At("HEAD"))
    void prestige$scaleFloatingItemHead(DrawContext context, float tickDelta, CallbackInfo callbackInfo) {
        prestige$floatingScaled = false;
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        FloatingItemEvent event = new FloatingItemEvent(0);
        event.invoke();
        if (event.getScale() != 1.0f) {
            prestige$floatingScaled = true;
            float cx = context.getScaledWindowWidth() / 2.0f;
            float cy = context.getScaledWindowHeight() / 2.0f;
            context.getMatrices().push();
            context.getMatrices().translate(cx, cy, 0.0f);
            context.getMatrices().scale(event.getScale(), event.getScale(), 1.0f);
            context.getMatrices().translate(-cx, -cy, 0.0f);
        }
    }

    @Inject(method = "renderFloatingItem", at = @At("RETURN"))
    void prestige$scaleFloatingItemReturn(DrawContext context, float tickDelta, CallbackInfo callbackInfo) {
        if (prestige$floatingScaled) {
            context.getMatrices().pop();
            prestige$floatingScaled = false;
        }
    }
}
