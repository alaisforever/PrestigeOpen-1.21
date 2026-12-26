package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.BlockPos;

public class FastBridge extends Module {
   public boolean bridging;

   public FastBridge() {
      super("Fast Bridge", Category.Movement, "Automatically sneaks on block edges");
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.getMc().player.getMainHandStack().getItem() instanceof BlockItem || this.getMc().player.getOffHandStack().getItem() instanceof BlockItem) {
         if (this.getMc().player.getPitch() < 70.0F && this.bridging) {
            this.getMc().options.sneakKey.setPressed(false);
            this.bridging = false;
         }

         BlockPos blockPos = BlockPos.ofFloored(this.getMc().player.getPos()).down();
         ClientWorld clientWorld = this.getMc().world;
         if (clientWorld.getBlockState(blockPos).isReplaceable()
            && clientWorld.getBlockState(blockPos.down()).isReplaceable()
            && clientWorld.getBlockState(blockPos.down().down()).isReplaceable()) {
            this.getMc().options.sneakKey.setPressed(true);
            this.bridging = true;
         } else if (this.bridging) {
            this.getMc().options.sneakKey.setPressed(false);
            this.bridging = false;
         }
      }
   }
}
