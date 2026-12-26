package dev.zprestige.prestige.client.integration;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.module.impl.misc.HerosAnchorOptimizer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

/** Client integration adapted from HerobaneNair's MIT-licensed optimizer 1.1.4. */
public final class HeroAnchorOptimizerClient implements ClientModInitializer {
    private static Block ghostAnchor;

    public static Block ghostAnchor() { return ghostAnchor; }

    @Override public void onInitializeClient() {
        ghostAnchor = Registry.register(Registries.BLOCK, Identifier.of("prestige", "hero_ghost_anchor"),
                new Block(AbstractBlock.Settings.create().nonOpaque().strength(-1)
                        .dropsNothing().replaceable().sounds(BlockSoundGroup.POWDER_SNOW)));
        BlockRenderLayerMap.INSTANCE.putBlock(ghostAnchor, RenderLayer.getTranslucent());
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient || Prestige.Companion.getSelfDestructed()) return ActionResult.PASS;
            for (Module module : Prestige.Companion.getModuleManager().getModules()) {
                if (module instanceof HerosAnchorOptimizer optimizer && optimizer.isEnabled()) {
                    return optimizer.onUseBlock(player, world, hand, hit);
                }
            }
            return ActionResult.PASS;
        });
    }
}
