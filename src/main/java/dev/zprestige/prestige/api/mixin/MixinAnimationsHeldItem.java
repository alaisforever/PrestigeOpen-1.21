package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.module.impl.visuals.Animations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class MixinAnimationsHeldItem {
    @Shadow private float equipProgressMainHand;
    @Shadow private float prevEquipProgressMainHand;
    @Shadow private float equipProgressOffHand;
    @Shadow private float prevEquipProgressOffHand;
    @Shadow private ItemStack mainHand;
    @Shadow private ItemStack offHand;

    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void prestige$swing(MatrixStack matrices, Arm arm, float progress, CallbackInfo ci) {
        Animations animations = Animations.active();
        if (animations == null) return;
        Animations.transform(matrices, arm, progress, animations.mode.getObject(), animations.swordIn(arm));
        ci.cancel();
    }

    @Inject(method = "updateHeldItems", at = @At("TAIL"))
    private void prestige$keepEquipped(CallbackInfo ci) {
        if (Animations.active() == null || MinecraftClient.getInstance().player == null) return;
        equipProgressMainHand = prevEquipProgressMainHand = 1;
        equipProgressOffHand = prevEquipProgressOffHand = 1;
        mainHand = MinecraftClient.getInstance().player.getMainHandStack();
        offHand = MinecraftClient.getInstance().player.getOffHandStack();
    }
}
