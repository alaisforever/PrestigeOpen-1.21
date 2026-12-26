package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.util.impl.TotemInventoryLock;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HandledScreen.class)
public abstract class MixinTotemInventoryLock {
    // Let ordinary widgets process their click, then stop before vanilla starts a slot gesture.
    @Inject(method="mouseClicked(DDI)Z", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/gui/screen/Screen;mouseClicked(DDI)Z", shift=At.Shift.AFTER), cancellable=true)
    private void prestige$lockMouseClick(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (TotemInventoryLock.active()) cir.setReturnValue(true);
    }

    @Inject(method="mouseDragged(DDIDD)Z", at=@At("HEAD"), cancellable=true)
    private void prestige$lockDrag(double x, double y, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (TotemInventoryLock.active()) cir.setReturnValue(true);
    }

    @Inject(method="mouseReleased(DDI)Z", at=@At("HEAD"), cancellable=true)
    private void prestige$lockRelease(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (TotemInventoryLock.active()) cir.setReturnValue(true);
    }

    // Number keys, offhand swaps and drop keys also route through this screen-only action.
    @Inject(method="onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
            at=@At("HEAD"), cancellable=true)
    private void prestige$lockSlotAction(Slot slot, int slotId, int button, SlotActionType action, CallbackInfo ci) {
        if (TotemInventoryLock.active()) ci.cancel();
    }
}
