package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.util.impl.TotemInventoryLock;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryScreen.class)
public abstract class MixinTotemCreativeInventoryLock {
    // Creative overrides the entire slot action and otherwise bypasses HandledScreen's guard.
    @Inject(method="onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
            at=@At("HEAD"), cancellable=true)
    private void prestige$lockCreativeSlotAction(Slot slot, int slotId, int button, SlotActionType action, CallbackInfo ci) {
        if (TotemInventoryLock.active()) ci.cancel();
    }
}
