package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

public class TotemHit extends Module {

    public TotemHit() {
        super("Totem Hit", Category.Combat, "More knockback when hitting players with totems");
    }

    /**
     * Runs at MinecraftClient.doAttack HEAD. A manual click while holding a totem
     * is performed as one coherent vanilla 1.9 packet train inside the input phase:
     * HELD_ITEM_CHANGE(sword) -> ATTACK -> ANIMATION -> HELD_ITEM_CHANGE(totem),
     * all before the movement packet of the same tick. The old post-attack packet
     * interception re-sent the attack without an animation and swapped twice, which
     * flagged PacketOrderB (post-attack) and Post (held item change / interact entity).
     */
    public static boolean handleManualAttack() {
        if (Prestige.Companion.getSelfDestructed()) return false;
        for (Module module : Prestige.Companion.getModuleManager().getModules()) {
            if (module instanceof TotemHit totem && totem.isEnabled()) {
                return totem.attackWithSword();
            }
        }
        return false;
    }

    private boolean attackWithSword() {
        if (getMc().player == null || getMc().world == null || getMc().interactionManager == null) return false;
        if (getMc().currentScreen != null || !getMc().isWindowFocused() || getMc().player.isUsingItem()) return false;
        if (!getMc().player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING)) return false;
        if (!(getMc().crosshairTarget instanceof EntityHitResult hit)) return false;
        if (!(hit.getEntity() instanceof PlayerEntity target) || target == getMc().player || !target.isAlive() || !getMc().player.canSee(target)) {
            return false;
        }
        if (getMc().player.getAttackCooldownProgress(0.5f) < 0.9f) return false;
        int swordSlot = findSwordSlot();
        if (swordSlot < 0) return false;

        int original = getMc().player.getInventory().selectedSlot;
        getMc().player.getInventory().selectedSlot = swordSlot;
        // attackEntity() calls syncSelectedSlot() first, so the slot change packet
        // precedes the attack; the swing animation follows the attack, as 1.9+ expects.
        getMc().interactionManager.attackEntity(getMc().player, target);
        getMc().player.swingHand(Hand.MAIN_HAND);
        // Restore the totem before the tick's movement packet goes out.
        getMc().player.getInventory().selectedSlot = original;
        ((IClientPlayerInteractionManager) getMc().interactionManager).prestige$syncSelectedSlot();
        return true;
    }

    private int findSwordSlot() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = getMc().player.getInventory().getStack(i);
            if (stack.getItem() instanceof SwordItem) {
                return i;
            }
        }
        return -1;
    }
}
