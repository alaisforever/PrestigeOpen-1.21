package dev.zprestige.prestige.client.util.impl;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

public final class AnchorUtil {
    private AnchorUtil() {}

    public static int findHotbar(Item item) {
        MinecraftClient mc = MinecraftClient.getInstance();
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    public static BlockHitResult getTarget() {
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult hit = mc.player.raycast(mc.player.getBlockInteractionRange(), 1.0f, false);
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block : null;
    }

    public static boolean interact(BlockHitResult hit, Hand hand) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var result = mc.interactionManager.interactBlock(mc.player, hand, hit);
        if (result.shouldSwingHand()) {
            mc.player.swingHand(hand);
        }
        return result.isAccepted();
    }

    public static int explosionSlot(int preferred) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (preferred >= 0 && preferred < 9 && !mc.player.getInventory().getStack(preferred).isOf(Items.GLOWSTONE)) {
            return preferred;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (!mc.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
                return slot;
            }
        }
        return -1;
    }
}
