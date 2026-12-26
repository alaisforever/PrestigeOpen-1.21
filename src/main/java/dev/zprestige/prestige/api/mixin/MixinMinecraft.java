package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.impl.ResolutionChangeEvent;
import dev.zprestige.prestige.client.event.impl.RunEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.impl.combat.AutoMace;
import dev.zprestige.prestige.client.shader.ShaderEspRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MixinMinecraft {
   @Shadow
   @Final
   public Window field_1704;
   @Shadow
   @Nullable
   public ClientPlayerEntity field_1724;

   @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
   private void autoMaceManualAttack(CallbackInfoReturnable<Boolean> ci) {
      if (AutoMace.handleManualAttack()) {
         ci.setReturnValue(false);
      }
   }

   @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
   private void shaderEspInvisiblePlayer(Entity entity, CallbackInfoReturnable<Boolean> ci) {
      if (ShaderEspRenderer.isCapturing() && entity instanceof PlayerEntity) {
         ci.setReturnValue(true);
      }
   }

   @Inject(method = "onResolutionChanged", at = @At("TAIL"))
   void captureResize(CallbackInfo callbackInfo) {
      if (!Companion.getSelfDestructed()) {
         new ResolutionChangeEvent(this.field_1704).invoke();
      }
   }

   @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
   void tick(CallbackInfo callbackInfo) {
      if (!Companion.getSelfDestructed()) {
         if (MinecraftClient.getInstance().world != null && MinecraftClient.getInstance().player != null) {
            if (new TickEvent().invoke()) {
               callbackInfo.cancel();
            }
         }
      }
   }

   @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
   void getFramerateLimit(CallbackInfoReturnable callbackInfoReturnable) {
      if (!Companion.getSelfDestructed()) {
         callbackInfoReturnable.setReturnValue(this.field_1704.getFramerateLimit());
      }
   }

   @Inject(method = "tick", at = @At("HEAD"))
   void run(CallbackInfo callbackInfo) {
      if (!Companion.getSelfDestructed()) {
         new RunEvent().invoke();
      }
   }
}
