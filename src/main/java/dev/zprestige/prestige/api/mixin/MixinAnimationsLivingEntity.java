package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.module.impl.visuals.Animations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class MixinAnimationsLivingEntity {
    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true)
    private void prestige$slowSwing(CallbackInfoReturnable<Integer> ci) {
        Animations animations = Animations.active();
        if (animations != null && animations.slow.getObject() && (Object)this == MinecraftClient.getInstance().player) {
            ci.setReturnValue(10);
        }
    }
}
