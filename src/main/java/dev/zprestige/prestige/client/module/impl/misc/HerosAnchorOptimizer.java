package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.integration.HeroAnchorOptimizerClient;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.util.impl.HeroAnchorPolicy;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.HashMap;
import java.util.Map;

/** Adapted from Hero's Anchor Optimizer 1.1.4, Copyright (c) 2024 HerobaneNair (MIT). */
public class HerosAnchorOptimizer extends Module {
    private record Ghost(BlockState original, long since) {}
    private final Map<BlockPos, Ghost> ghosts = new HashMap<>();
    private ClientWorld sessionWorld;

    public HerosAnchorOptimizer() {
        super("Anchor Optimizer", Category.Misc,
                "Shows a translucent ghost after anchor detonation; original multiplayer/ping conditions apply");
    }

    @Override public void onEnable() { ghosts.clear(); sessionWorld = getMc().world; }

    @Override public void onDisable() {
        if (!ghosts.isEmpty() && sessionWorld != null && sessionWorld == getMc().world) {
            for (var entry : ghosts.entrySet()) {
                if (sessionWorld.getBlockState(entry.getKey()).isOf(HeroAnchorOptimizerClient.ghostAnchor())) {
                    sessionWorld.setBlockState(entry.getKey(), entry.getValue().original);
                }
            }
        }
        ghosts.clear();
        sessionWorld = null;
    }

    public ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        if (!isEnabled()) return ActionResult.PASS;
        if (!world.isClient || world != getMc().world || player != getMc().player
                || player.isSpectator() || HeroAnchorOptimizerClient.ghostAnchor() == null) return ActionResult.PASS;
        BlockState original = world.getBlockState(hit.getBlockPos());
        if (!original.isOf(Blocks.RESPAWN_ANCHOR)) return ActionResult.PASS;
        int latency = 26;
        if (getMc().getNetworkHandler() != null) {
            var entry = getMc().getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry != null && entry.getLatency() != 0) latency = entry.getLatency();
        }
        if (!HeroAnchorPolicy.shouldOptimize(original.get(RespawnAnchorBlock.CHARGES), latency,
                getMc().isInSingleplayer(), player.isSneaking(), player.getStackInHand(hand).isOf(Items.GLOWSTONE),
                player.getOffHandStack().isOf(Items.GLOWSTONE), world.getDimension().respawnAnchorWorks())) return ActionResult.PASS;
        if (sessionWorld != world) { ghosts.clear(); sessionWorld = getMc().world; }
        BlockPos pos = hit.getBlockPos().toImmutable();
        if (!world.setBlockState(pos, HeroAnchorOptimizerClient.ghostAnchor().getDefaultState())) return ActionResult.PASS;
        ghosts.put(pos, new Ghost(original, System.nanoTime()));
        // Fabric still sends the normal interaction, skipping local anchor interaction.
        return ActionResult.SUCCESS;
    }

    @EventListener public void event(TickEvent event) {
        if (!isEnabled()) return;
        if (getMc().world != sessionWorld) { ghosts.clear(); sessionWorld = getMc().world; return; }
        if (sessionWorld == null || ghosts.isEmpty()) return;
        long now = System.nanoTime();
        ghosts.entrySet().removeIf(entry -> {
            if (!sessionWorld.getBlockState(entry.getKey()).isOf(HeroAnchorOptimizerClient.ghostAnchor())) return true;
            if (now - entry.getValue().since < 2_000_000_000L) return false;
            // Restore unconfirmed predictions rather than leaving a permanent ghost.
            sessionWorld.setBlockState(entry.getKey(), entry.getValue().original);
            return true;
        });
    }
}
